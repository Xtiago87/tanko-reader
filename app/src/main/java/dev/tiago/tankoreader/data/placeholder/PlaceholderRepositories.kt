package dev.tiago.tankoreader.data.placeholder

import android.graphics.Bitmap
import android.net.Uri
import dev.tiago.tankoreader.domain.model.AddRootResult
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.repository.CoverRepository
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/*
 * Temporary, side-effect-free implementations of the Phase 4 contracts, so each task compiles and
 * runs on its own branch while the others are in progress: an empty library, no-op writes.
 * Each owner deletes its placeholder and binds the real class in its own DI module
 * (#12: di/LibraryModule.kt, #14: di/ReaderModule.kt, #15: di/ReadingSettingsModule.kt).
 * The last task to merge deletes this file.
 */

/** Replaced by #12. */
class PlaceholderLibraryRepository @Inject constructor() : LibraryRepository {
    override fun observeSections(): Flow<List<LibrarySection>> = flowOf(emptyList())
    override fun observeSection(rootId: Long): Flow<SectionContent?> = flowOf(null)
    override fun observeGroup(folderId: Long): Flow<GroupDetail?> = flowOf(null)
    override fun observeSeries(folderId: Long): Flow<SeriesDetail?> = flowOf(null)
    override suspend fun setSeriesSort(rootId: Long, sort: SeriesSort) = Unit
}

/** Replaced by #12. */
class PlaceholderLibraryRootsRepository @Inject constructor() : LibraryRootsRepository {
    override fun observeRoots(): Flow<List<LibraryRootFolder>> = flowOf(emptyList())
    override suspend fun addRoot(treeUri: Uri): AddRootResult = AddRootResult.Failed
    override suspend fun removeRoot(rootId: Long) = Unit
    override suspend fun reorderRoots(orderedRootIds: List<Long>) = Unit
}

/** Replaced by #12. */
class PlaceholderLibraryScanner @Inject constructor() : LibraryScanner {
    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    override val state: StateFlow<ScanState> = _state.asStateFlow()
    override fun observeLastScanAt(): Flow<Long?> = flowOf(null)
    override fun requestScan(rootId: Long?) = Unit
}

/** Replaced by #12. */
class PlaceholderCoverRepository @Inject constructor() : CoverRepository {
    override suspend fun cover(seriesFolderId: Long, maxWidthPx: Int): Bitmap? = null
}

/** Replaced by #14. */
class PlaceholderReaderRepository @Inject constructor() : ReaderRepository {
    override suspend fun loadDocument(documentId: Long): ReaderDocument? = null
    override suspend fun saveProgress(documentId: Long, page: Int, pageCount: Int) = Unit
}

/** Replaced by #15. */
class PlaceholderReadingSettingsRepository @Inject constructor() : ReadingSettingsRepository {
    override fun observeSeriesSettings(seriesFolderId: Long): Flow<SeriesReadingSettings?> = flowOf(null)
    override suspend fun setDirection(seriesFolderId: Long, direction: ReadingDirection?) = Unit
    override suspend fun setMode(seriesFolderId: Long, mode: ReadingMode?) = Unit
    override suspend fun setFit(seriesFolderId: Long, fit: FitMode?) = Unit
    override suspend fun resetSeries(seriesFolderId: Long) = Unit
    override suspend fun setSectionDirection(rootId: Long, direction: ReadingDirection) = Unit
}
