package dev.tiago.tankoreader.domain.model

/** Effective reading settings for a series. */
data class ReadingSettings(
    val direction: ReadingDirection = ReadingDirection.LTR,
    val mode: ReadingMode = ReadingMode.PAGED,
    val fit: FitMode = FitMode.PAGE,
)

/**
 * Per-series overrides on top of the section default (mockup 07: "vale só para esta série",
 * "Padrão da seção Mangá: RTL · Página inteira", "Restaurar"). Null fields use the section default.
 * Only the direction has a per-section default; mode and fit default to PAGED / PAGE.
 */
data class SeriesReadingSettings(
    val seriesFolderId: Long,
    val sectionName: String,
    val sectionDefault: ReadingSettings,
    val directionOverride: ReadingDirection? = null,
    val modeOverride: ReadingMode? = null,
    val fitOverride: FitMode? = null,
) {
    val effective: ReadingSettings
        get() = ReadingSettings(
            direction = directionOverride ?: sectionDefault.direction,
            mode = modeOverride ?: sectionDefault.mode,
            fit = fitOverride ?: sectionDefault.fit,
        )

    val hasOverrides: Boolean
        get() = directionOverride != null || modeOverride != null || fitOverride != null
}
