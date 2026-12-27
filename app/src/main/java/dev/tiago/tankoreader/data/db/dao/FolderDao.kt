package dev.tiago.tankoreader.data.db.dao

import androidx.room.ColumnInfo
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

    // Phase 4 / #12 (scanner, library)

    @Query("SELECT * FROM folder WHERE root_id = :rootId")
    suspend fun getByRoot(rootId: Long): List<Folder>

    @Query("SELECT * FROM folder WHERE root_id = :rootId")
    fun observeByRoot(rootId: Long): Flow<List<Folder>>

    @Query("SELECT * FROM folder WHERE id = :id")
    fun observeById(id: Long): Flow<Folder?>

    @Query("SELECT root_id, COUNT(*) AS series_count FROM folder WHERE kind = 'SERIES' GROUP BY root_id")
    fun observeSeriesCountByRoot(): Flow<List<RootSeriesCount>>

    @Query("DELETE FROM folder WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Frees the unique URIs of rows about to get another one or to be deleted (#83), so folders can swap names. */
    @Query("UPDATE folder SET document_uri = 'moving:' || id WHERE id IN (:ids)")
    suspend fun releaseUris(ids: List<Long>)
}

/** Series per root ("Mangá 10" tab badge, "Pastas da biblioteca"). */
data class RootSeriesCount(
    @ColumnInfo(name = "root_id") val rootId: Long,
    @ColumnInfo(name = "series_count") val seriesCount: Int,
)
