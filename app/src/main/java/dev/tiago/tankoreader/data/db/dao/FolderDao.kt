package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.tiago.tankoreader.data.db.entity.Folder
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folder WHERE root_id = :rootId AND parent_id IS NULL ORDER BY sort_key")
    fun observeTopLevel(rootId: Long): Flow<List<Folder>>

    @Query("SELECT * FROM folder WHERE parent_id = :parentId ORDER BY sort_key")
    fun observeChildren(parentId: Long): Flow<List<Folder>>

    @Query("SELECT * FROM folder WHERE id = :id")
    suspend fun getById(id: Long): Folder?

    @Query("SELECT COUNT(*) FROM folder WHERE kind = 'SERIES'")
    fun observeSeriesCount(): Flow<Int>

    @Upsert
    suspend fun upsert(folder: Folder): Long
}
