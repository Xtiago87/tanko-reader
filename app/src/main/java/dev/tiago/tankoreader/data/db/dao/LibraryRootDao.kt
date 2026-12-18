package dev.tiago.tankoreader.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.SeriesSort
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

    // Phase 4 / #12 (scanner, roots)

    @Query("SELECT * FROM library_root ORDER BY position")
    suspend fun getAll(): List<LibraryRoot>

    @Query("SELECT * FROM library_root WHERE id = :id")
    suspend fun getById(id: Long): LibraryRoot?

    @Query("SELECT * FROM library_root WHERE id = :id")
    fun observeById(id: Long): Flow<LibraryRoot?>

    @Query("SELECT * FROM library_root WHERE tree_uri = :treeUri")
    suspend fun getByTreeUri(treeUri: String): LibraryRoot?

    @Query("SELECT MAX(position) FROM library_root")
    suspend fun maxPosition(): Int?

    @Query("UPDATE library_root SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: Long, position: Int)

    /** Targeted update, so a scan never overwrites direction/sort changed meanwhile. */
    @Query("UPDATE library_root SET display_name = :displayName, last_scan_at = :scannedAt WHERE id = :id")
    suspend fun markScanned(id: Long, displayName: String, scannedAt: Long)

    @Query("UPDATE library_root SET series_sort = :sort WHERE id = :id")
    suspend fun updateSeriesSort(id: Long, sort: SeriesSort)

    // #15 (reading settings): section default direction.
    @Query("UPDATE library_root SET default_direction = :direction WHERE id = :id")
    suspend fun updateDefaultDirection(id: Long, direction: ReadingDirection)
}
