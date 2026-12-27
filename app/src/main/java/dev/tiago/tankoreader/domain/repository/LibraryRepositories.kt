package dev.tiago.tankoreader.domain.repository

import android.graphics.Bitmap
import android.net.Uri
import dev.tiago.tankoreader.domain.model.AddRootResult
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/*
 * Phase 4 contracts. Owner of every interface in this file: #12 (scanner/library), bound in
 * di/LibraryModule.kt. Consumers: #13 (library screens, onboarding, "Pastas da biblioteca") and
 * #15 (settings). All flows read from Room only, so the library opens instantly from the cache
 * (AGENTS.md §4); a scan updates Room and the flows re-emit.
 */

/** Read side of the library. */
interface LibraryRepository {
    /** Sections in the user's order (tabs / rail). Empty when no root was added. */
    fun observeSections(): Flow<List<LibrarySection>>

    /** "Continuar lendo" + top-level items of one section. Null if the root no longer exists. */
    fun observeSection(rootId: Long): Flow<SectionContent?>

    /** Null if the folder is gone (removed by a rescan or its root was removed). */
    fun observeGroup(folderId: Long): Flow<GroupDetail?>

    /** Null if the folder is gone. Chapters and progress only; reading settings come from
     * [ReadingSettingsRepository.observeSeriesSettings] (#15).
     */
    fun observeSeries(folderId: Long): Flow<SeriesDetail?>

    /** Saves the series order of a section; [observeSection] re-emits its items in that order. */
    suspend fun setSeriesSort(rootId: Long, sort: SeriesSort)
}

/** Root folders: AGENTS.md §4.1 and §4.1b ("Pastas da biblioteca", onboarding). */
interface LibraryRootsRepository {
    /** Roots in section order. */
    fun observeRoots(): Flow<List<LibraryRootFolder>>

    /**
     * Takes the persistable permission for [treeUri] (from ACTION_OPEN_DOCUMENT_TREE), adds it at
     * the end with direction LTR, and starts its first scan in the background. Progress saved for
     * this tree before (root removed and added again) comes back, because it is keyed by URI.
     */
    suspend fun addRoot(treeUri: Uri): AddRootResult

    /**
     * Removes the root from the library and releases its permission. No file is touched.
     * Reading progress and per-series settings are kept (AGENTS.md §4.1b).
     */
    suspend fun removeRoot(rootId: Long)

    /** New section order; [orderedRootIds] holds every root id once. */
    suspend fun reorderRoots(orderedRootIds: List<Long>)
}

/** Folder scan. AGENTS.md §4: DocumentsContract + ContentResolver.query, incremental, off the main thread. */
interface LibraryScanner {
    val state: StateFlow<ScanState>

    /** Epoch millis of the most recent finished scan of any root; null if none yet. */
    fun observeLastScanAt(): Flow<Long?>

    /**
     * Starts an incremental rescan in an application-wide scope and returns immediately. Called on
     * app start, by the sync icon and by "Procurar arquivos novos". Always reads every root, so a
     * series moved between them is recognized; [rootId] is the one shown as being read, null = all.
     * Scans run one at a time. A request equal to one still waiting (or covered by a waiting
     * full scan) is ignored; a request made while the same scan is already running is queued, so a
     * folder added during a full scan is still scanned.
     */
    fun requestScan(rootId: Long? = null)

    /**
     * Returns when no scan is running or waiting its turn. One that is only due (the app has just been
     * opened or come back) starts right away. False when there was none: nothing was waited for. The
     * scans may have failed; only the library tells what they saw.
     */
    suspend fun awaitPendingScan(): Boolean

    /** The app left the screen (not a rotation). */
    fun onAppBackground()

    /**
     * The app is on screen again: same scan as [requestScan] for every root, not shown by the
     * interface, never beside a running scan and at most once per minimum interval (#56). Does
     * nothing when the app is just being opened, which has its own scan.
     */
    fun onAppForeground()
}

/** Series covers: first page of the first file, generated once and cached on disk (AGENTS.md §4.7). */
interface CoverRepository {
    /**
     * Cover of the series [seriesFolderId], decoded to at most [maxWidthPx] wide. Generates and
     * caches it on first use. Null when the series has no readable file. Runs off the main thread.
     */
    suspend fun cover(seriesFolderId: Long, maxWidthPx: Int): Bitmap?
}
