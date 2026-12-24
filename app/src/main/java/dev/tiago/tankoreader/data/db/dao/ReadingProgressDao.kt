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

    // Phase 4 / #12 (library)

    /** Progress of the documents currently in [rootId] (joined by document URI, not by series URI). */
    @Query(
        "SELECT p.* FROM reading_progress p JOIN document d ON d.document_uri = p.document_uri " +
            "JOIN folder f ON f.id = d.folder_id WHERE f.root_id = :rootId",
    )
    fun observeByRoot(rootId: Long): Flow<List<ReadingProgress>>

    /** Progress of files deleted from disk is discarded (AGENTS.md §4). */
    @Query("DELETE FROM reading_progress WHERE document_uri IN (:documentUris)")
    suspend fun deleteByDocumentUris(documentUris: List<String>)

    // Renamed files (#66)

    @Query("SELECT * FROM reading_progress WHERE document_uri IN (:documentUris)")
    suspend fun getByDocumentUris(documentUris: List<String>): List<ReadingProgress>
}
