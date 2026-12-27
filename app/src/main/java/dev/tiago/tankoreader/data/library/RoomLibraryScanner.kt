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
 * Renamed and moved files and series (issues #66 and #83) are recognized by a fingerprint of their content. Each file is read
 * once, in small parts, by a background pass that starts after the scan has shown the library; a
 * scan itself only reads the files that may be a renamed or moved one ([RenameMatcher.filesToRead]). The same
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

    override suspend fun awaitPendingScan(): Boolean {
        // Not left for its time: the reader is waiting. It takes the place of the one due on return.
        if (returnScan.isDue) requestScan(null)
        // A reader restored after the process was killed gets here before any library screen.
        requestStartupScan()
        if (!queue.isBusy) return false
        queue.awaitIdle()
        return true
    }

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
                // Always every root: a series that left another root is only recognized in rootId if both
                // are read together. rootId is the one the screens show as being read.
                if (rootId == null || rootDao.getById(rootId) != null) {
                    returnScan.trackFullScan { scanRoots(rootDao.getAll()) }
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // scanRoots handles its own failures: here the database did not even say which roots to scan.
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

    /** A root whose tree was listed. */
    private class ListedRoot(
        val root: LibraryRoot,
        val name: String,
        /** See [TreeWalker.isComplete]. */
        val isComplete: Boolean,
        val found: List<ClassifiedFolder>,
        val planner: IndexPlanner,
    ) {
        val series = planner.series(root.id, found)
    }

    /**
     * Lists every root before writing any of them, and writes them together: a series moved from one
     * root to another is missing in the first and new in the second. A root that cannot be listed is
     * left out, as it is, so nothing in it counts as gone. While any root is not listed whole, nothing
     * goes from one folder to another ([RenameMatcher.match]).
     */
    private suspend fun scanRoots(roots: List<LibraryRoot>) {
        try {
            val all = roots.associateWith { list(it) }
            // One that cannot be opened at all (card removed) does not stop the others for as long as it is out.
            val sameFolderOnly = all.any { (root, listed) -> if (listed == null) isTreeReadable(root) else !listed.isComplete }
            val listed = all.values.filterNotNull().filter { it.isComplete || hasEveryIndexedFile(it) }
            // Read before the transaction, which must stay short. Nobody else changes these rows
            // meanwhile: scans run one at a time and the fingerprint pass is stopped.
            val fingerprints = matcher(listed).filesToRead().associate { file ->
                currentCoroutineContext().ensureActive()
                file.documentUri to fingerprinter.fingerprint(file.documentUri, file.sizeBytes)
            }
            // When a whole tree is gone meanwhile (card removed), nothing changes in this scan: what
            // left another root may have gone there.
            val gone = listed.filter { root ->
                root.series.any { series -> series.files.any { it.uri in fingerprints && fingerprints[it.uri] == null } } && !isTreeReadable(root.root)
            }
            gone.forEach { access.markUnreadable(it.root.id) }
            if (gone.isNotEmpty()) return
            val now = System.currentTimeMillis()
            db.withTransaction {
                // A root may have been removed while the trees were being listed.
                val current = listed.filter { rootDao.getById(it.root.id) != null }
                val kept = matcher(current).match(fingerprints, sameFolderOnly)
                val plans = current.map {
                    it.planner.plan(
                        rootId = it.root.id,
                        found = it.found,
                        existingFolders = folderDao.getByRoot(it.root.id),
                        existingDocuments = documentDao.getByRoot(it.root.id),
                        firstScan = it.root.lastScanAt == null,
                        now = now,
                        fingerprints = fingerprints,
                        kept = kept,
                    )
                }
                apply(IndexPlan.merge(plans))
                for (it in current) {
                    // What a new root is still loading belongs to its first scan: it will not be "NOVO".
                    if (it.isComplete || it.root.lastScanAt != null) rootDao.markScanned(it.root.id, displayName = it.name, scannedAt = now)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A provider or database failure must never crash the app; the next scan retries.
            Log.e(TAG, "Scan of roots ${roots.map { it.id }} failed", e)
        }
    }

    /**
     * An incomplete listing can only add files. When something of the library is missing in it, nobody
     * can tell if it is gone, and the root waits for another scan, as it is.
     */
    private suspend fun hasEveryIndexedFile(listed: ListedRoot): Boolean {
        val found = listed.series.flatMapTo(HashSet()) { series -> series.files.map { it.uri } }
        return documentDao.getByRoot(listed.root.id).all { it.documentUri in found }
            .also { if (!it) Log.w(TAG, "Root ${listed.root.id} was not listed whole, keeping its library as is") }
    }

    /** Null when the root could not be read. */
    private suspend fun list(root: LibraryRoot): ListedRoot? = try {
        val walker = TreeWalker(source)
        val tree = walker.walk(root.treeUri)
        access.markReadable(root.id)
        val treeUri = root.treeUri.toUri()
        ListedRoot(
            root = root,
            name = tree.name,
            isComplete = walker.isComplete,
            found = FolderClassifier(context.getString(R.string.scanner_loose_series)).classifyRoot(tree),
            planner = IndexPlanner(
                folderUri = { key ->
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, key.documentId).toString()
                    if (key.loose) LooseSeries.uri(uri) else uri
                },
                documentUri = { id -> DocumentsContract.buildDocumentUriUsingTree(treeUri, id).toString() },
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: TreeUnreadableException) {
        Log.w(TAG, "Root ${root.id} is not readable, keeping its library as is", e)
        access.markUnreadable(root.id)
        null
    } catch (e: Exception) {
        Log.e(TAG, "Root ${root.id} could not be listed", e)
        null
    }

    private suspend fun matcher(roots: List<ListedRoot>) = RenameMatcher(
        found = roots.flatMap { it.series },
        existingFolders = roots.flatMap { folderDao.getByRoot(it.root.id) },
        existing = roots.flatMap { documentDao.getByRoot(it.root.id) },
    )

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
     * and moved files and folders leave their URIs first, because another one may be taking them.
     */
    private suspend fun apply(plan: IndexPlan) {
        (plan.seriesMoves.map { it.folderId } + plan.folderIdsToDelete).chunked(SQL_CHUNK).forEach { folderDao.releaseUris(it) }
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
        moveSettings(plan.seriesMoves.associate { it.fromUri to it.toUri }, plan.replacedSeriesUris)
        plan.folderIdsToDelete.chunked(SQL_CHUNK).forEach { folderDao.deleteByIds(it) }
    }

    /** What an older series may have left under a new URI goes away: the one that arrived keeps its own settings, or none. */
    private suspend fun moveSettings(uris: Map<String, String>, replaced: List<String>) {
        val settingsDao = db.seriesSettingsDao()
        val moved = uris.keys.chunked(SQL_CHUNK).flatMap { settingsDao.getBySeriesUris(it) }
        (uris.keys + uris.values + replaced).chunked(SQL_CHUNK).forEach { settingsDao.deleteBySeriesUris(it) }
        for (settings in moved) settingsDao.upsert(settings.copy(seriesUri = uris.getValue(settings.seriesUri)))
    }

    private companion object {
        const val TAG = "LibraryScanner"

        /** Below SQLite's 999 bound variables on old Android versions. */
        const val SQL_CHUNK = 500

        const val FINGERPRINT_BATCH = 50
    }
}
