package dev.tiago.tankoreader.domain.progress

import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.ResumePoint
import dev.tiago.tankoreader.domain.model.SeriesStatus
import kotlin.math.floor

/** Saved progress of one file, independent of Room (maps 1:1 from ReadingProgress). */
data class ProgressRecord(
    /** Zero-based. */
    val page: Int,
    val pageCount: Int,
    /** Epoch millis. */
    val updatedAt: Long,
) {
    val isCompleted: Boolean get() = pageCount > 0 && page >= pageCount - 1

    /** 0..1, counting the current page as read (same rule as ReadingProgress.fraction). */
    val fraction: Float
        get() = if (pageCount <= 0) 0f else ((page + 1).toFloat() / pageCount).coerceIn(0f, 1f)
}

/** One chapter of a series, in natural order, with its saved progress if any. */
data class ChapterProgressInput(
    val documentId: Long,
    val title: String,
    /** Known page count of the file (Document.pageCount), used when there is no progress yet. */
    val pageCount: Int?,
    val progress: ProgressRecord?,
)

/** Aggregate progress of a series. */
data class SeriesProgressResult(
    val chapterCount: Int,
    /** Chapters completed or started: "47 de 52 lidos". */
    val readCount: Int,
    /**
     * 0..1, for the bar and the percent: finished chapters count whole, the chapter in progress only
     * up to its page. It reaches 1 only when every chapter is finished (decision 10).
     */
    val fraction: Float,
    val status: SeriesStatus,
    /** Where "Continuar" goes; null when every chapter is read. */
    val resume: ResumePoint?,
    /** Most recent progress save in the series; null if never opened. */
    val lastReadAt: Long?,
)

/**
 * Series progress rules shared by the library (#12/#13) and the reader (#14).
 *
 * - A chapter is **Read** when its last page was reached, **Reading** when it has progress, else **Unread**.
 * - `readCount` counts Read + Reading chapters, so the chapter being read counts ("47 de 52 lidos"
 *   while Cap 47 is open, mockups 02b and 03).
 * - `fraction` (bar and percent) counts each Read chapter as 1 and each Reading chapter as its
 *   [ProgressRecord.fraction]: "3 de 3 lidos" with the last chapter in progress is not 100%
 *   (decision 10, issue #43). It is 1 only when every chapter is Read, like [SeriesStatus.COMPLETED].
 * - **Resume:** the most recently saved chapter, at its page. If that chapter is finished, the
 *   first not-read chapter after it; if there is none after it, the first not-read chapter from the
 *   start. Never opened: first chapter, page 0. Everything read: null.
 */
object SeriesProgress {

    fun chapterState(progress: ProgressRecord?): ChapterState = when {
        progress == null -> ChapterState.Unread
        progress.isCompleted -> ChapterState.Read
        else -> ChapterState.Reading(page = progress.page, pageCount = progress.pageCount)
    }

    fun compute(chapters: List<ChapterProgressInput>): SeriesProgressResult {
        val states = chapters.map { chapterState(it.progress) }
        val chapterCount = chapters.size
        val readCount = states.count { it !is ChapterState.Unread }
        val allRead = chapterCount > 0 && states.all { it is ChapterState.Read }
        val lastIndex = chapters.indices
            .filter { chapters[it].progress != null }
            .maxByOrNull { chapters[it].progress!!.updatedAt }

        val status = when {
            allRead -> SeriesStatus.COMPLETED
            lastIndex != null -> SeriesStatus.READING
            else -> SeriesStatus.NOT_STARTED
        }
        val resumeIndex = when {
            allRead || chapterCount == 0 -> null
            lastIndex == null -> 0
            states[lastIndex] !is ChapterState.Read -> lastIndex
            else -> firstNotRead(states, from = lastIndex + 1) ?: firstNotRead(states, from = 0)
        }
        return SeriesProgressResult(
            chapterCount = chapterCount,
            readCount = readCount,
            fraction = if (chapterCount == 0) 0f else readUnits(chapters, states) / chapterCount,
            status = status,
            resume = resumeIndex?.let { resumePoint(chapters[it]) },
            lastReadAt = lastIndex?.let { chapters[it].progress!!.updatedAt },
        )
    }

    /** Read chapters count whole; a chapter in progress counts up to its page (never 1, it is not finished). */
    private fun readUnits(chapters: List<ChapterProgressInput>, states: List<ChapterState>): Float =
        states.indices.sumOf { index ->
            when (states[index]) {
                ChapterState.Read -> 1.0
                is ChapterState.Reading -> {
                    val progress = chapters[index].progress
                    if (progress == null || progress.pageCount <= 0) 0.0 else progress.fraction.toDouble()
                }
                ChapterState.Unread -> 0.0
            }
        }.toFloat()

    /**
     * The percent shown for a series, group or library item (decision 10): 100 only when [status] is
     * COMPLETED; otherwise rounded down and at most 99, so 99.6% in progress never reads "100%".
     * A float a hair below a whole percent (0.8 as 79.99998) still counts as that percent.
     */
    fun percent(fraction: Float, status: SeriesStatus): Int {
        if (status == SeriesStatus.COMPLETED) return 100
        return floor(fraction * 100.0 + PERCENT_EPSILON).toInt().coerceIn(0, 99)
    }

    private const val PERCENT_EPSILON = 1e-4

    private fun firstNotRead(states: List<ChapterState>, from: Int): Int? =
        (from until states.size).firstOrNull { states[it] !is ChapterState.Read }

    private fun resumePoint(chapter: ChapterProgressInput): ResumePoint {
        val progress = chapter.progress
        return ResumePoint(
            documentId = chapter.documentId,
            chapterTitle = chapter.title,
            page = progress?.page ?: 0,
            pageCount = progress?.pageCount ?: chapter.pageCount,
            chapterFraction = progress?.fraction ?: 0f,
        )
    }
}
