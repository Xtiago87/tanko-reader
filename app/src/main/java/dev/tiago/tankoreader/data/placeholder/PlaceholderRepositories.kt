package dev.tiago.tankoreader.data.placeholder

import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/*
 * Temporary, side-effect-free implementations of the Phase 4 contracts, so each task compiles and
 * runs on its own branch while the others are in progress: an empty library, no-op writes.
 * Each owner deletes its placeholder and binds the real class in its own DI module
 * (#12: di/LibraryModule.kt, #14: di/ReaderModule.kt, #15: di/ReadingSettingsModule.kt).
 * The last task to merge deletes this file.
 */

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
