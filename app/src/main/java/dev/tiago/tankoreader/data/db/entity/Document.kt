package dev.tiago.tankoreader.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A PDF file (chapter/volume) inside a series folder. */
@Entity(
    tableName = "document",
    foreignKeys = [
        ForeignKey(
            entity = Folder::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["document_uri"], unique = true),
        Index(value = ["folder_id"]),
    ],
)
data class Document(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "folder_id") val folderId: Long,
    @ColumnInfo(name = "document_uri") val documentUri: String,
    val name: String,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "sort_key") val sortKey: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "last_modified") val lastModified: Long,
    /** Filled after the first open; null while unknown. */
    @ColumnInfo(name = "page_count") val pageCount: Int? = null,
    /**
     * When a rescan first found this file (epoch millis). 0 for files found by the first scan of
     * their root, so a freshly added folder never shows everything as "NOVO". Feeds
     * [dev.tiago.tankoreader.domain.model.SeriesSummary.isNew].
     */
    @ColumnInfo(name = "added_at", defaultValue = "0") val addedAt: Long = 0,
    /**
     * Hash of the file's first and last bytes (DocumentFingerprinter), which recognizes it after a
     * rename. Null until the background pass after a scan reads the file, or when it cannot be read ([fingerprintFailed]).
     */
    val fingerprint: String? = null,
    /**
     * The file could not be read at its current [sizeBytes] and [lastModified]: it is not tried
     * again until one of them changes, which clears this.
     */
    @ColumnInfo(name = "fingerprint_failed", defaultValue = "0") val fingerprintFailed: Boolean = false,
)
