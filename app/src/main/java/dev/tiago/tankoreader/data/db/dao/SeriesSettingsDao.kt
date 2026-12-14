package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.tiago.tankoreader.data.db.entity.SeriesSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesSettingsDao {
    @Query("SELECT * FROM series_settings WHERE series_uri = :seriesUri")
    fun observe(seriesUri: String): Flow<SeriesSettings?>

    @Upsert
    suspend fun upsert(settings: SeriesSettings)
}
