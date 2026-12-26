package dev.tiago.tankoreader.data.db.dao

import androidx.room.ColumnInfo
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

    /**
     * The settings of the series [folderId] with the defaults of its section. One query, because a
     * scan may move the folder and its settings to another URI: read apart, there would be a moment
     * with the old URI and no settings. Null when the series is gone.
     */
    @Query(
        "SELECT r.display_name AS section_name, r.default_direction, s.direction, s.reading_mode, s.fit_mode " +
            "FROM folder f JOIN library_root r ON r.id = f.root_id " +
            "LEFT JOIN series_settings s ON s.series_uri = f.document_uri WHERE f.id = :folderId",
    )
    fun observeByFolder(folderId: Long): Flow<SettingsInSection?>

    // Moved series (#83)

    @Query("SELECT * FROM series_settings WHERE series_uri IN (:seriesUris)")
    suspend fun getBySeriesUris(seriesUris: List<String>): List<SeriesSettings>

    @Query("DELETE FROM series_settings WHERE series_uri IN (:seriesUris)")
    suspend fun deleteBySeriesUris(seriesUris: List<String>)
}

/** The overrides of a series (null = follow the section) and the section it is in. */
data class SettingsInSection(
    @ColumnInfo(name = "section_name") val sectionName: String,
    @ColumnInfo(name = "default_direction") val defaultDirection: ReadingDirection,
    val direction: ReadingDirection?,
    @ColumnInfo(name = "reading_mode") val readingMode: ReadingMode?,
    @ColumnInfo(name = "fit_mode") val fitMode: FitMode?,
)
