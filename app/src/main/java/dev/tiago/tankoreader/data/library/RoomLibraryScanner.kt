package dev.tiago.tankoreader.data.library

import android.content.Context
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.ReadingProgressDao
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.di.ApplicationScope
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Background scanner (AGENTS.md §4). Scans run one at a time on [Dispatchers.IO] in the
 * application scope, so leaving a screen never cancels them and the UI never waits: the library
 * reads Room, and Room re-emits when a scan writes.
 *
 * Incremental: the whole tree is listed (one query per folder), then only the rows whose name,
 * kind, size or last modified changed are written. A root whose tree cannot be read is marked
 * inaccessible and nothing of it is deleted, so an unmounted SD card does not wipe the library.
 */
@Singleton
class RoomLibraryScanner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val scope: CoroutineScope,
    private val db: TankoDatabase,
    private val rootDao: LibraryRootDao,
    private val folderDao: FolderDao,
    private val documentDao: DocumentDao,
    private val progressDao: ReadingProgressDao,
    private val source: DocumentTreeSource,
    private val access: RootAccess,
) : LibraryScanner {

    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    override val state: StateFlow<ScanState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val lock = Any()

    /** Targets queued or running; null = every root. */
    private val inFlight = mutableSetOf<Long?>()
    private val startupScanDone = AtomicBoolean(false)

    override fun observeLastScanAt(): Flow<Long?> = rootDao.observeLastScanAt()

    override fun requestScan(rootId: Long?) {
        synchronized(lock) {
            if (null in inFlight || rootId in inFlight) return
            inFlight += rootId
        }
        scope.launch(Dispatchers.IO) {
            try {
                mutex.withLock {
                    _state.value = ScanState.Scanning(rootId)
                    val roots = if (rootId == null) rootDao.getAll() else listOfNotNull(rootDao.getById(rootId))
                    roots.forEach { scanRoot(it) }
                }
            } finally {
                synchronized(lock) {
                    inFlight -= rootId
                    if (inFlight.isEmpty()) _state.value = ScanState.Idle
                }
            }
        }
    }

    /** Rescan of every root when the app opens (AGENTS.md §4), once per process. */
    fun requestStartupScan() {
        if (startupScanDone.compareAndSet(false, true)) requestScan(null)
    }

    private suspend fun scanRoot(root: LibraryRoot) {
        try {
            val tree = TreeWalker(source).walk(root.treeUri)
            access.markReadable(root.id)
            val found = FolderClassifier(context.getString(R.string.scanner_loose_series)).classifyRoot(tree)
            val treeUri = root.treeUri.toUri()
            val planner = IndexPlanner(
                folderUri = { key ->
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, key.documentId).toString()
                    if (key.loose) LooseSeries.uri(uri) else uri
                },
                documentUri = { id -> DocumentsContract.buildDocumentUriUsingTree(treeUri, id).toString() },
            )
            val now = System.currentTimeMillis()
            db.withTransaction {
                // The root may have been removed while its tree was being listed.
                if (rootDao.getById(root.id) == null) return@withTransaction
                val plan = planner.plan(
                    rootId = root.id,
                    found = found,
                    existingFolders = folderDao.getByRoot(root.id),
                    existingDocuments = documentDao.getByRoot(root.id),
                    firstScan = root.lastScanAt == null,
                    now = now,
                )
                apply(plan)
                rootDao.markScanned(root.id, displayName = tree.name, scannedAt = now)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TreeUnreadableException) {
            Log.w(TAG, "Root ${root.id} is not readable, keeping its library as is", e)
            access.markUnreadable(root.id)
        } catch (e: Exception) {
            // A provider or database failure must never crash the app; the next scan retries.
            Log.e(TAG, "Scan of root ${root.id} failed", e)
        }
    }

    /** Parents before children; deletions last so moved files are never cascaded away. */
    private suspend fun apply(plan: IndexPlan) {
        val ids = HashMap<String, Long>()
        for (write in plan.folderWrites) {
            // A parent written in this pass has a new id; otherwise the planner already set it.
            val parentId = write.parentUri?.let { ids[it] ?: write.row.parentId }
            val row = write.row.copy(parentId = parentId)
            val inserted = folderDao.upsert(row)
            ids[row.documentUri] = if (row.id != 0L) row.id else inserted
        }
        for (write in plan.documentWrites) {
            // Folders not rewritten keep the id the planner already put in the row.
            val folderId = ids[write.folderUri] ?: write.row.folderId
            check(folderId != 0L) { "Folder of ${write.row.documentUri} was not written" }
            documentDao.upsert(write.row.copy(folderId = folderId))
        }
        plan.removedDocumentUris.chunked(SQL_CHUNK).forEach { progressDao.deleteByDocumentUris(it) }
        plan.documentIdsToDelete.chunked(SQL_CHUNK).forEach { documentDao.deleteByIds(it) }
        plan.folderIdsToDelete.chunked(SQL_CHUNK).forEach { folderDao.deleteByIds(it) }
    }

    private companion object {
        const val TAG = "LibraryScanner"

        /** Below SQLite's 999 bound variables on old Android versions. */
        const val SQL_CHUNK = 500
    }
}
