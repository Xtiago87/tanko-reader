package dev.tiago.tankoreader.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.SeriesSort

/** A root folder picked by the user (ACTION_OPEN_DOCUMENT_TREE). Each root is a library section. */
@Entity(
    tableName = "library_root",
    indices = [Index(value = ["tree_uri"], unique = true)],
)
data class LibraryRoot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "tree_uri") val treeUri: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    /** Section order in the library (tabs / rail). */
    val position: Int,
    @ColumnInfo(name = "default_direction") val defaultDirection: ReadingDirection = ReadingDirection.LTR,
    @ColumnInfo(name = "last_scan_at") val lastScanAt: Long? = null,
    /** Series order of this section's sort menu ([SeriesSort] name). */
    @ColumnInfo(name = "series_sort", defaultValue = "NAME") val seriesSort: SeriesSort = SeriesSort.NAME,
)
