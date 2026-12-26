package dev.tiago.tankoreader.data.library

import android.content.Context
import android.os.SystemClock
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Background scanner (AGENTS.md §4). Scans run one at a time ([ScanQueue]) on [Dispatchers.IO] in the
 * application scope, so leaving a screen never cancels them and the UI never waits: the library
 * reads Room, and Room re-emits when a scan writes.
 *
 * Incremental: the whole tree is listed (one query per folder), then only the rows whose name,
 * kind, size or last modified changed are written. A root whose tree cannot be read is marked
 * inaccessible and nothing of it is deleted, so an unmounted SD card does not wipe the library.
 *
 * Renamed files (issue #66) are recognized by a fingerprint of their content. Each file is read
 * once, in small parts, by a background pass that starts after the scan has shown the library; a
 * scan itself only reads the files that may be a renamed one ([IndexPlanner.filesToRead]). The same
 * pass first deletes the covers left without a series (issue #57).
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
    private val fingerprinter: DocumentFingerprinter,
    private val covers: DiskCoverRepository,
) : LibraryScanner {

    /** The background pass after a scan. Only touched inside [queue], which runs one scan at a time. */
    private var backgroundPass: Job? = null

    private val queue = ScanQueue(scope) { rootId -> scan(rootId) }
    override val state: StateFlow<ScanState> = queue.state

    private val returnScan = ReturnScan(scope, state, SystemClock::elapsedRealtime) { stillDue ->
        queue.request(null, automatic = true, stillDue)
    }

    private val startupScanDone = AtomicBoolean(false)

    override fun observeLastScanAt(): Flow<Long?> = rootDao.observeLastScanAt()

    /** See [ScanQueue]: repeated requests still waiting are dropped; one made during a running scan is queued. */
    override fun requestScan(rootId: Long?) = queue.request(rootId)

    override fun onAppBackground() = returnScan.onBackground()

    override fun onAppForeground() = returnScan.onForeground()

    /** Rescan of every root when the app opens (AGENTS.md §4), once per process. */
    fun requestStartupScan() {
        if (startupScanDone.compareAndSet(false, true)) requestScan(null)
    }

    private suspend fun scan(rootId: Long?) {
        // A new scan never waits for the background pass: it stops here and resumes afterwards.
        backgroundPass?.cancelAndJoin()
        val finished = withContext(Dispatchers.IO) {
            try {
                if (rootId == null) {
                    returnScan.trackFullScan { rootDao.getAll().forEach { scanRoot(it) } }
                } else {
                    rootDao.getById(rootId)?.let { scanRoot(it) }
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // scanRoot handles its own failures: here the database did not even say which roots to scan.
                Log.e(TAG, "Scan failed before reading any root", e)
                false
            }
        }
        backgroundPass = scope.launch(Dispatchers.IO) {
            if (finished) deleteUnusedCovers()
            fingerprintNewFiles()
        }
    }

    /**
     * Part of the background pass, so no scan changes the files meanwhile. A root that could not be
     * read keeps its rows, and so its covers. If any row cannot be read, nothing is deleted.
     */
    private suspend fun deleteUnusedCovers() {
        try {
            covers.deleteUnused(rootDao.getAll().flatMap { documentDao.getByRoot(it.id) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unused covers not deleted, the next scan retries", e)
        }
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
            // Read before the transaction, which must stay short. Nobody else changes these rows
            // meanwhile: scans run one at a time and the fingerprint pass is stopped.
            val fingerprints = planner
                .filesToRead(found, folderDao.getByRoot(root.id), documentDao.getByRoot(root.id))
                .associate { file ->
                    currentCoroutineContext().ensureActive()
                    file.documentUri to fingerprinter.fingerprint(file.documentUri, file.sizeBytes)
                }
            // Throws when the whole tree is gone (card removed): then nothing of it may be deleted.
            if (null in fingerprints.values) source.treeRoot(root.treeUri)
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
                    fingerprints = fingerprints,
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

    /**
     * Reads the files that have no fingerprint yet: all of them on a root's first scan (and on the
     * first one after updating from v0.1.0), then only new or changed ones. A file that fails is
     * marked and not tried again until it changes. Interrupted at any point, the next scan continues. Writes in batches so the library is not rebuilt per file.
     */
    private suspend fun fingerprintNewFiles() {
        try {
            for (root in rootDao.getAll()) {
                if (root.id in access.unreadable.value) continue
                documentDao.getWithoutFingerprint(root.id).chunked(FINGERPRINT_BATCH).forEach { batch ->
                    val read = batch.associate { document ->
                        currentCoroutineContext().ensureActive()
                        document.id to fingerprinter.fingerprint(document.documentUri, document.sizeBytes)
                    }
                    // When the whole tree is gone (card removed), the files themselves did not fail.
                    val treeReadable = null !in read.values || isTreeReadable(root)
                    db.withTransaction {
                        for ((id, fingerprint) in read) {
                            if (fingerprint != null) {
                                documentDao.setFingerprint(id, fingerprint)
                            } else if (treeReadable) {
                                documentDao.setFingerprintFailed(id)
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fingerprinting failed, the next scan retries", e)
        }
    }

    private fun isTreeReadable(root: LibraryRoot): Boolean = try {
        source.treeRoot(root.treeUri)
        true
    } catch (e: Exception) {
        Log.w(TAG, "Root ${root.id} became unreadable while its files were being read", e)
        false
    }

    /**
     * Parents before children; folder deletions last so moved files are never cascaded away. Removed
     * and renamed files leave their URIs first, because another file may be taking them.
     */
    private suspend fun apply(plan: IndexPlan) {
        val ids = HashMap<String, Long>()
        for (write in plan.folderWrites) {
            // A parent written in this pass has a new id; otherwise the planner already set it.
            val parentId = write.parentUri?.let { ids[it] ?: write.row.parentId }
            val row = write.row.copy(parentId = parentId)
            val inserted = folderDao.upsert(row)
            ids[row.documentUri] = if (row.id != 0L) row.id else inserted
        }
        val renames = plan.renames.associateBy { it.fromUri }
        val movedProgress = renames.keys.chunked(SQL_CHUNK).flatMap { progressDao.getByDocumentUris(it) }
        (plan.removedDocumentUris + renames.keys).chunked(SQL_CHUNK).forEach { progressDao.deleteByDocumentUris(it) }
        plan.documentIdsToDelete.chunked(SQL_CHUNK).forEach { documentDao.deleteByIds(it) }
        plan.renames.map { it.documentId }.chunked(SQL_CHUNK).forEach { documentDao.releaseUris(it) }
        for (write in plan.documentWrites) {
            // Folders not rewritten keep the id the planner already put in the row.
            val folderId = ids[write.folderUri] ?: write.row.folderId
            check(folderId != 0L) { "Folder of ${write.row.documentUri} was not written" }
            documentDao.upsert(write.row.copy(folderId = folderId))
        }
        for (progress in movedProgress) {
            val rename = renames.getValue(progress.documentUri)
            progressDao.upsert(progress.copy(documentUri = rename.toUri, seriesUri = rename.seriesUri))
        }
        plan.folderIdsToDelete.chunked(SQL_CHUNK).forEach { folderDao.deleteByIds(it) }
    }

    private companion object {
        const val TAG = "LibraryScanner"

        /** Below SQLite's 999 bound variables on old Android versions. */
        const val SQL_CHUNK = 500

        const val FINGERPRINT_BATCH = 50
    }
}
