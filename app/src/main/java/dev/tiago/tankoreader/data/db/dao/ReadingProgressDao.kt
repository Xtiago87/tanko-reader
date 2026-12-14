package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingProgressDao {
    @Query("SELECT * FROM reading_progress WHERE document_uri = :documentUri")
    suspend fun get(documentUri: String): ReadingProgress?

    @Query("SELECT * FROM reading_progress WHERE series_uri = :seriesUri")
    fun observeBySeries(seriesUri: String): Flow<List<ReadingProgress>>

    @Upsert
    suspend fun upsert(progress: ReadingProgress)
}
