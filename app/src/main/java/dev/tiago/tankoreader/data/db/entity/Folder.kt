package dev.tiago.tankoreader.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A folder inside a root: either a group (has subfolders) or a series (has PDFs).
 * [parentId] is null for folders directly under the root.
 */
@Entity(
    tableName = "folder",
    foreignKeys = [
        ForeignKey(
            entity = LibraryRoot::class,
            parentColumns = ["id"],
            childColumns = ["root_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Folder::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["document_uri"], unique = true),
        Index(value = ["root_id"]),
        Index(value = ["parent_id"]),
    ],
)
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "root_id") val rootId: Long,
    @ColumnInfo(name = "parent_id") val parentId: Long?,
    /** SAF document URI; stable across rescans and used to key progress/settings. */
    @ColumnInfo(name = "document_uri") val documentUri: String,
    val name: String,
    val kind: FolderKind,
    /** Precomputed natural-sort key (case and accent insensitive). */
    @ColumnInfo(name = "sort_key") val sortKey: String,
    @ColumnInfo(name = "last_modified") val lastModified: Long,
    /**
     * When a scan first found this folder (epoch millis, real time also on the root's first scan).
     * Feeds the "Adicionados recentemente" sort ([dev.tiago.tankoreader.domain.model.SeriesSort]).
     */
    @ColumnInfo(name = "added_at", defaultValue = "0") val addedAt: Long = 0,
)
