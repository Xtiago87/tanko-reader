package dev.tiago.tankoreader.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode

/**
 * Per-series overrides. Null means "use the section default". Keyed by the series folder URI so it
 * survives removing and re-adding the root.
 */
@Entity(tableName = "series_settings")
data class SeriesSettings(
    @PrimaryKey @ColumnInfo(name = "series_uri") val seriesUri: String,
    val direction: ReadingDirection? = null,
    @ColumnInfo(name = "reading_mode") val readingMode: ReadingMode? = null,
    @ColumnInfo(name = "fit_mode") val fitMode: FitMode? = null,
)
