package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.tiago.tankoreader.data.db.entity.Document
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM document WHERE folder_id = :folderId ORDER BY sort_key")
    fun observeByFolder(folderId: Long): Flow<List<Document>>

    @Query("SELECT * FROM document WHERE id = :id")
    suspend fun getById(id: Long): Document?

    @Upsert
    suspend fun upsert(document: Document): Long
}
