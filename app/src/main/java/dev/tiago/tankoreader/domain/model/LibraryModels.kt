package dev.tiago.tankoreader.domain.model

/*
 * Library domain models (Phase 4 contracts). Produced by the scanner/library repositories (#12),
 * shown by the library screens (#13) and settings (#15). Plain Kotlin: no Room, no Compose.
 *
 * IDs are Room row ids (Folder.id / Document.id / LibraryRoot.id) and are what navigation carries.
 * They are stable while a root stays in the library. Progress and per-series settings are keyed by
 * SAF URI instead, so they survive removing and re-adding a root (AGENTS.md §4.1b).
 */

/** A library section: one root folder picked by the user (tab on the phone, rail item on wide windows). */
data class LibrarySection(
    val rootId: Long,
    /** Folder display name, e.g. "Mangá". */
    val name: String,
    /** Number of series in this root, at any depth (tab badge "Mangá 10"). */
    val seriesCount: Int,
    val defaultDirection: ReadingDirection,
    /** False when the persisted SAF permission is gone; the section shows an error state. */
    val accessible: Boolean,
    /** Series order chosen in this section's sort menu; saved per section. */
    val seriesSort: SeriesSort = SeriesSort.NAME,
)

/**
 * Sort menu of the series grid/list ("A–Z" in mockups 01, 02a, 02b). Saved per section.
 * Applies to the section's top-level items (series and groups alike).
 */
enum class SeriesSort {
    /** "A–Z" (default): natural order, case and accent insensitive (AGENTS.md §4.6). */
    NAME,

    /** "Lidos recentemente": most recent progress save first; never read go last, in A–Z. A group counts its most recent series. */
    RECENTLY_READ,

    /** "Adicionados recentemente": folder first found by a scan, newest first; ties in A–Z. */
    RECENTLY_ADDED,
}

/** What a chapter file is called in labels: "Cap 47 · pág. 12", "3/8 vol". See [SeriesSummary.unit]. */
enum class ChapterUnit { CHAPTER, VOLUME }

/** Where the user is in a series. Computed by [dev.tiago.tankoreader.domain.progress.SeriesProgress]. */
enum class SeriesStatus { NOT_STARTED, READING, COMPLETED }

/** An entry in a section grid or inside a group: a series (folder with PDFs) or a group (folder with subfolders). */
sealed interface LibraryItem {
    val folderId: Long
    val name: String

    data class Series(val summary: SeriesSummary) : LibraryItem {
        override val folderId: Long get() = summary.folderId
        override val name: String get() = summary.name
    }

    data class Group(val summary: GroupSummary) : LibraryItem {
        override val folderId: Long get() = summary.folderId
        override val name: String get() = summary.name
    }
}

/** A series card / row (mockups 01, 02a, 02b, arcs in 04). */
data class SeriesSummary(
    val folderId: Long,
    val name: String,
    val chapterCount: Int,
    /** Chapters completed or started; "47/52", "47 de 52 lidos". */
    val readCount: Int,
    /** 0..1, for the bar and the percent: 1 only when every chapter is finished (SeriesProgress, decision 10). */
    val fraction: Float,
    val status: SeriesStatus,
    val unit: ChapterUnit,
    /**
     * "NOVO" badge: the series has a file found by a rescan (Document.addedAt > 0) after its last
     * progress update; a series never read (no progress at all) gets it from any such file
     * ("Lâmina Azul", 0/24, mockup 01). A root's first scan never marks anything as new.
     */
    val isNew: Boolean,
    /** Where "Continuar" goes; null when the series is completed. */
    val resume: ResumePoint?,
    /**
     * The "Avulsos" series the app makes of loose files, always last (decision 7). A real folder the
     * user called "Avulsos" is a series like any other: never tell them apart by [name].
     */
    val isLoose: Boolean = false,
)

/**
 * A group card / header (mockup 04: "4 arcos · 23 volumes", stacked covers).
 *
 * The numbers cover two different sets of files, both at any depth:
 * - [childCount] and [documentCount]: the subfolders and what is in them, without "Avulsos";
 * - [readCount], [fraction] and [status]: every file, "Avulsos" included.
 *
 * With three volumes and one loose file, all opened, [documentCount] is 3 and [readCount] is 4: never
 * show them together ("4 de 3"). The progress of a group is shown with [fraction].
 */
data class GroupSummary(
    val folderId: Long,
    val name: String,
    /** Direct children (series or nested groups) except "Avulsos": "4 arcos". */
    val childCount: Int,
    /** Files under this group at any depth, except those in "Avulsos": "23 volumes". Not the total of [readCount]. */
    val documentCount: Int,
    /** Series whose covers are stacked on the card, first child first (up to 3). */
    val coverSeriesIds: List<Long>,
    /** Files completed or started, those in "Avulsos" included: may be more than [documentCount]. */
    val readCount: Int,
    /** 0..1 over every file, those in "Avulsos" included. */
    val fraction: Float,
    val status: SeriesStatus,
    val unit: ChapterUnit,
)

/** Where reading resumes: document + zero-based page. */
data class ResumePoint(
    val documentId: Long,
    /** File name without extension, e.g. "Cap 47". */
    val chapterTitle: String,
    /** Zero-based. */
    val page: Int,
    /** Null while the file has never been opened. */
    val pageCount: Int?,
    /** Chapter progress 0..1 (resume card bar in mockup 01). */
    val chapterFraction: Float,
)

/** "Continuar lendo" entry (mockups 01, 02a, 02b), most recently read first. */
data class ContinueReading(
    val series: SeriesSummary,
    val resume: ResumePoint,
    /** Epoch millis of the last progress save, for ordering. */
    val lastReadAt: Long,
)

/** Everything a section shows: "Continuar lendo" on top, then its top-level items. */
data class SectionContent(
    val section: LibrarySection,
    val continueReading: List<ContinueReading>,
    /** Top-level folders of the root, in [LibrarySection.seriesSort] order. */
    val items: List<LibraryItem>,
)

/** A root folder in "Pastas da biblioteca" and onboarding (mockups 08, 12a–12c, 13a, 13b). */
data class LibraryRootFolder(
    val rootId: Long,
    val name: String,
    /** Human path built from the tree URI: "Armazenamento interno › Livros › Mangá". */
    val pathLabel: String,
    val seriesCount: Int,
    val defaultDirection: ReadingDirection,
    /** False when the persisted SAF permission is gone (folder moved/deleted, SD card removed). */
    val accessible: Boolean,
)

/** Result of adding a root through ACTION_OPEN_DOCUMENT_TREE. */
sealed interface AddRootResult {
    data class Added(val rootId: Long) : AddRootResult
    /** The tree is already a root; nothing changed. */
    data class AlreadyAdded(val rootId: Long) : AddRootResult
    /** Permission could not be persisted or the tree could not be read. */
    data object Failed : AddRootResult
}

/** Background scan state, for the sync icon and "Procurar arquivos novos". */
sealed interface ScanState {
    data object Idle : ScanState
    /**
     * [rootId]: the root shown as being read, null = all of them. [automatic]: started by coming back to the app (#56), not by the
     * user; screens do not show it, so returning never makes the interface blink.
     */
    data class Scanning(val rootId: Long?, val automatic: Boolean = false) : ScanState

    /** A scan the interface shows (sync icon, "Lendo pastas…", "Procurando arquivos…"). */
    val isVisible: Boolean get() = this is Scanning && !automatic
}
