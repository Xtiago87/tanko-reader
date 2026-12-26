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

    /** Reader (#56): turns false when a scan finds out that the open file was deleted. */
    @Query("SELECT EXISTS(SELECT 1 FROM document WHERE id = :id)")
    fun observeExists(id: Long): Flow<Boolean>

    /** Reader (#59): the documents of the series [id] is in now, itself included; empty once it is gone. */
    @Query("SELECT * FROM document WHERE folder_id = (SELECT folder_id FROM document WHERE id = :id)")
    fun observeSeriesOf(id: Long): Flow<List<Document>>

    @Upsert
    suspend fun upsert(document: Document): Long

    // Phase 4 / #12 (scanner, library, covers)

    @Query("SELECT d.* FROM document d JOIN folder f ON f.id = d.folder_id WHERE f.root_id = :rootId")
    suspend fun getByRoot(rootId: Long): List<Document>

    @Query("SELECT d.* FROM document d JOIN folder f ON f.id = d.folder_id WHERE f.root_id = :rootId")
    fun observeByRoot(rootId: Long): Flow<List<Document>>

    @Query("SELECT * FROM document WHERE folder_id = :folderId")
    suspend fun getByFolder(folderId: Long): List<Document>

    @Query("DELETE FROM document WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    // Reader (#14): records the page count learned when the file is opened, without rewriting the
    // rest of the row (the scanner may be updating it at the same time).
    @Query("UPDATE document SET page_count = :pageCount WHERE id = :id")
    suspend fun setPageCount(id: Long, pageCount: Int)

    // Renamed files (#66)

    /** Files of a root whose fingerprint was not tried yet, the ones being read first. */
    @Query(
        "SELECT d.* FROM document d JOIN folder f ON f.id = d.folder_id " +
            "LEFT JOIN reading_progress p ON p.document_uri = d.document_uri " +
            "WHERE f.root_id = :rootId AND d.fingerprint IS NULL AND d.fingerprint_failed = 0 AND d.size_bytes > 0 ORDER BY p.updated_at DESC",
    )
    suspend fun getWithoutFingerprint(rootId: Long): List<Document>

    @Query("UPDATE document SET fingerprint = :fingerprint WHERE id = :id")
    suspend fun setFingerprint(id: Long, fingerprint: String)

    @Query("UPDATE document SET fingerprint_failed = 1 WHERE id = :id")
    suspend fun setFingerprintFailed(id: Long)

    /** Frees the unique URIs of rows about to get another one, so files can swap names. */
    @Query("UPDATE document SET document_uri = 'renaming:' || id WHERE id IN (:ids)")
    suspend fun releaseUris(ids: List<Long>)
}
