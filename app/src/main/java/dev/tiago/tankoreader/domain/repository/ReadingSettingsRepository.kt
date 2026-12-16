package dev.tiago.tankoreader.domain.repository

import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import kotlinx.coroutines.flow.Flow

/**
 * Phase 4 contract. Owner: #15 (settings), bound in di/ReadingSettingsModule.kt.
 * Consumers: #13 (series chips, "Pastas da biblioteca" direction chip), #14 (reader + sheet 07).
 *
 * Per-series overrides live in Room (SeriesSettings, keyed by series URI so they survive removing
 * and re-adding a root); the section default is LibraryRoot.defaultDirection. Global preferences
 * (theme, dynamic accent, lock orientation) stay in UserPreferencesRepository (DataStore).
 */
interface ReadingSettingsRepository {
    /** Null if the series no longer exists. */
    fun observeSeriesSettings(seriesFolderId: Long): Flow<SeriesReadingSettings?>

    /** Null value clears the override (back to the section default). Same for the two below. */
    suspend fun setDirection(seriesFolderId: Long, direction: ReadingDirection?)

    suspend fun setMode(seriesFolderId: Long, mode: ReadingMode?)

    /** Fit mode is remembered per series (AGENTS.md §5). */
    suspend fun setFit(seriesFolderId: Long, fit: FitMode?)

    /** "Restaurar" in mockup 07: clears every override of the series. */
    suspend fun resetSeries(seriesFolderId: Long)

    /** Section default direction (chip in "Pastas da biblioteca", AGENTS.md §4.8). */
    suspend fun setSectionDirection(rootId: Long, direction: ReadingDirection)
}
