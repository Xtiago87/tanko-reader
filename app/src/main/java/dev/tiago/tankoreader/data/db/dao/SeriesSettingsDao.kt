package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.tiago.tankoreader.data.db.entity.SeriesSettings
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesSettingsDao {
    @Query("SELECT * FROM series_settings WHERE series_uri = :seriesUri")
    fun observe(seriesUri: String): Flow<SeriesSettings?>

    @Upsert
    suspend fun upsert(settings: SeriesSettings)

    // #15 (reading settings): one column at a time, so two quick taps on different groups of the
    // "Leitura" sheet never overwrite each other (no read-modify-write).
    @Query("INSERT OR IGNORE INTO series_settings (series_uri) VALUES (:seriesUri)")
    suspend fun insertEmpty(seriesUri: String)

    @Query("UPDATE series_settings SET direction = :direction WHERE series_uri = :seriesUri")
    suspend fun updateDirection(seriesUri: String, direction: ReadingDirection?)

    @Query("UPDATE series_settings SET reading_mode = :mode WHERE series_uri = :seriesUri")
    suspend fun updateMode(seriesUri: String, mode: ReadingMode?)

    @Query("UPDATE series_settings SET fit_mode = :fit WHERE series_uri = :seriesUri")
    suspend fun updateFit(seriesUri: String, fit: FitMode?)

    @Transaction
    suspend fun setDirection(seriesUri: String, direction: ReadingDirection?) {
        insertEmpty(seriesUri)
        updateDirection(seriesUri, direction)
    }

    @Transaction
    suspend fun setMode(seriesUri: String, mode: ReadingMode?) {
        insertEmpty(seriesUri)
        updateMode(seriesUri, mode)
    }

    @Transaction
    suspend fun setFit(seriesUri: String, fit: FitMode?) {
        insertEmpty(seriesUri)
        updateFit(seriesUri, fit)
    }

    @Query("DELETE FROM series_settings WHERE series_uri = :seriesUri")
    suspend fun delete(seriesUri: String)

    // Moved series (#83)

    @Query("SELECT * FROM series_settings WHERE series_uri IN (:seriesUris)")
    suspend fun getBySeriesUris(seriesUris: List<String>): List<SeriesSettings>

    @Query("DELETE FROM series_settings WHERE series_uri IN (:seriesUris)")
    suspend fun deleteBySeriesUris(seriesUris: List<String>)
}
