package dev.tiago.tankoreader.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Reading progress of one file. Keyed by URI and intentionally without a foreign key, so removing a
 * root from the library keeps progress and it comes back if the folder is added again.
 */
@Entity(
    tableName = "reading_progress",
    indices = [Index(value = ["series_uri"])],
)
data class ReadingProgress(
    @PrimaryKey @ColumnInfo(name = "document_uri") val documentUri: String,
    @ColumnInfo(name = "series_uri") val seriesUri: String,
    /** Zero-based index of the current page. */
    val page: Int,
    @ColumnInfo(name = "page_count") val pageCount: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    /** Fraction read in 0..1, counting the current page as read. */
    val fraction: Float
        get() = if (pageCount <= 0) 0f else ((page + 1).toFloat() / pageCount).coerceIn(0f, 1f)

    val isCompleted: Boolean
        get() = pageCount > 0 && page >= pageCount - 1
}
