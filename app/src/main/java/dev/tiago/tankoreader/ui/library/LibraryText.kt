package dev.tiago.tankoreader.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.GroupSummary
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ResumePoint
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.domain.model.SeriesSummary
import java.text.NumberFormat
import java.util.Locale

/*
 * Labels shared by the library screens. "Cap" × "Vol" (decision 4) only changes these texts.
 * Pages are zero-based in the models and one-based on screen.
 */

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/** "1.986" (pt-BR grouping). */
fun formatCount(value: Int): String = NumberFormat.getIntegerInstance(PT_BR).format(value)

/** "52 capítulos" / "8 volumes". */
@Composable
fun unitCountText(unit: ChapterUnit, count: Int): String = when (unit) {
    ChapterUnit.CHAPTER -> pluralStringResource(R.plurals.library_chapters, count, count)
    ChapterUnit.VOLUME -> pluralStringResource(R.plurals.library_volumes, count, count)
}

/** "47 de 52 capítulos" / "3 de 8 volumes" (resume card, mockups 01 and 02a). */
@Composable
fun readOfTotalText(unit: ChapterUnit, read: Int, total: Int): String = when (unit) {
    ChapterUnit.CHAPTER -> pluralStringResource(R.plurals.library_read_of_chapters, total, read, total)
    ChapterUnit.VOLUME -> pluralStringResource(R.plurals.library_read_of_volumes, total, read, total)
}

/** Grid tile: "47/52", "3/8 vol" or "Concluído" (mockup 01). */
@Composable
fun tileSubtitle(summary: SeriesSummary): String = when {
    summary.status == SeriesStatus.COMPLETED -> stringResource(R.string.library_completed)
    summary.unit == ChapterUnit.VOLUME ->
        stringResource(R.string.library_fraction_volumes, summary.readCount, summary.chapterCount)
    else -> stringResource(R.string.library_fraction, summary.readCount, summary.chapterCount)
}

/** Grid tile of a group: "4 arcos" (or "Concluído"). */
@Composable
fun groupTileSubtitle(summary: GroupSummary): String =
    if (summary.status == SeriesStatus.COMPLETED) {
        stringResource(R.string.library_completed)
    } else {
        pluralStringResource(R.plurals.library_arcs, summary.childCount, summary.childCount)
    }

/** "Cap 47 · pág. 12 de 38"; "Cap 47 · pág. 12" when the page count is unknown or [short]. */
@Composable
fun resumePositionText(resume: ResumePoint, short: Boolean = false): String {
    val page = resume.page + 1
    val count = resume.pageCount
    return if (short || count == null || count <= 0) {
        stringResource(R.string.library_resume_position_short, resume.chapterTitle, page)
    } else {
        stringResource(R.string.library_resume_position, resume.chapterTitle, page, count)
    }
}

@Composable
fun sortLabel(sort: SeriesSort): String = stringResource(
    when (sort) {
        SeriesSort.NAME -> R.string.library_sort_name
        SeriesSort.RECENTLY_READ -> R.string.library_sort_recently_read
        SeriesSort.RECENTLY_ADDED -> R.string.library_sort_recently_added
    },
)

/** "Esquerda → direita" / "Direita → esquerda". */
@Composable
fun directionLabel(direction: ReadingDirection): String = stringResource(
    when (direction) {
        ReadingDirection.LTR -> R.string.direction_ltr
        ReadingDirection.RTL -> R.string.direction_rtl
    },
)

/** Fraction of an item for its progress line. */
val LibraryItem.fraction: Float
    get() = when (this) {
        is LibraryItem.Series -> summary.fraction
        is LibraryItem.Group -> summary.fraction
    }

val LibraryItem.isCompleted: Boolean
    get() = when (this) {
        is LibraryItem.Series -> summary.status == SeriesStatus.COMPLETED
        is LibraryItem.Group -> summary.status == SeriesStatus.COMPLETED
    }

/** Series whose cover represents the item: the series itself, or the first series of a group. */
val LibraryItem.coverSeriesId: Long?
    get() = when (this) {
        is LibraryItem.Series -> summary.folderId
        is LibraryItem.Group -> summary.coverSeriesIds.firstOrNull()
    }
