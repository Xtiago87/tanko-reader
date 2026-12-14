package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryRootDao {
    @Query("SELECT * FROM library_root ORDER BY position")
    fun observeAll(): Flow<List<LibraryRoot>>

    /** Most recent scan of any root, or null if no scan has run yet. */
    @Query("SELECT MAX(last_scan_at) FROM library_root")
    fun observeLastScanAt(): Flow<Long?>

    @Insert
    suspend fun insert(root: LibraryRoot): Long

    @Update
    suspend fun update(root: LibraryRoot)

    @Delete
    suspend fun delete(root: LibraryRoot)
}
