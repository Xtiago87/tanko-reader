package dev.tiago.tankoreader.domain.model

/** One crumb of the path from the section to a folder: "HQ › Capitã Aurora" (mockup 04). */
data class Breadcrumb(
    /** Null for the section (root) crumb. */
    val folderId: Long?,
    val name: String,
)

/** Reading state of one chapter (rows in mockups 02b and 03). */
sealed interface ChapterState {
    data object Unread : ChapterState

    /** [page] is zero-based. */
    data class Reading(val page: Int, val pageCount: Int) : ChapterState

    data object Read : ChapterState
}

/** A PDF (chapter/volume) in a series, natural order. */
data class Chapter(
    val documentId: Long,
    /** File name without extension: "Cap 47". */
    val title: String,
    val fileName: String,
    /** Null until the file has been opened once ("38 pág." is hidden while unknown). */
    val pageCount: Int?,
    val sizeBytes: Long,
    val state: ChapterState,
)

/**
 * Library data of the series screen / detail pane (mockups 03 and 02b), from LibraryRepository
 * (#12). The reading settings (chips, sheet) come separately from ReadingSettingsRepository (#15);
 * the screen (#13) combines both in its UiState.
 */
data class SeriesDetail(
    val summary: SeriesSummary,
    /** Section (root) the series is in. Two sections may have the same name. */
    val rootId: Long,
    val sectionName: String,
    /** Section first, the series itself last. */
    val breadcrumbs: List<Breadcrumb>,
    /** Sum of known page counts; null while any chapter's page count is unknown ("1.986 páginas"). */
    val totalPages: Int?,
    val chapters: List<Chapter>,
)

/** Group screen (mockup 04). */
data class GroupDetail(
    val summary: GroupSummary,
    /** Section (root) the group is in. Two sections may have the same name. */
    val rootId: Long,
    /** Section first, the group itself last. */
    val breadcrumbs: List<Breadcrumb>,
    /** Natural order. */
    val children: List<LibraryItem>,
    /** Section default direction (chip "LTR"); series can override it. */
    val direction: ReadingDirection,
)
