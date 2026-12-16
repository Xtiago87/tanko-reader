package dev.tiago.tankoreader.domain.progress

import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.ResumePoint
import dev.tiago.tankoreader.domain.model.SeriesStatus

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
    /** 0..1, readCount / chapterCount. */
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
            fraction = if (chapterCount == 0) 0f else readCount.toFloat() / chapterCount,
            status = status,
            resume = resumeIndex?.let { resumePoint(chapters[it]) },
            lastReadAt = lastIndex?.let { chapters[it].progress!!.updatedAt },
        )
    }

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
