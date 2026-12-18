package dev.tiago.tankoreader.domain.progress

import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.SeriesStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesProgressTest {

    private fun chapter(id: Long, progress: ProgressRecord? = null, pageCount: Int? = null) =
        ChapterProgressInput(documentId = id, title = "Cap $id", pageCount = pageCount, progress = progress)

    private fun read(at: Long) = ProgressRecord(page = 9, pageCount = 10, updatedAt = at)
    private fun reading(page: Int, at: Long) = ProgressRecord(page = page, pageCount = 10, updatedAt = at)

    @Test
    fun `never opened starts at the first chapter`() {
        val result = SeriesProgress.compute(listOf(chapter(1, pageCount = 30), chapter(2)))

        assertEquals(SeriesStatus.NOT_STARTED, result.status)
        assertEquals(0, result.readCount)
        assertEquals(0f, result.fraction)
        assertEquals(1L, result.resume?.documentId)
        assertEquals(0, result.resume?.page)
        assertEquals(30, result.resume?.pageCount)
        assertNull(result.lastReadAt)
    }

    @Test
    fun `chapter being read counts as read and is the resume point`() {
        val result = SeriesProgress.compute(
            listOf(chapter(1, read(1)), chapter(2, read(2)), chapter(3, reading(page = 4, at = 3)), chapter(4)),
        )

        assertEquals(SeriesStatus.READING, result.status)
        assertEquals(3, result.readCount)
        // Decision 10: the bar counts what was really read, the chapter in progress only up to its page (5 of 10).
        assertEquals(0.625f, result.fraction)
        assertEquals(3L, result.resume?.documentId)
        assertEquals(4, result.resume?.page)
        assertEquals(0.5f, result.resume!!.chapterFraction)
        assertEquals(3L, result.lastReadAt)
    }

    @Test
    fun `every chapter started but the last one in progress is not 100 percent nor completed`() {
        // Issue #43: "3 de 3 lidos" with Cap 03 on page 2 of 5 showed 100%.
        val result = SeriesProgress.compute(
            listOf(
                chapter(1, read(1)),
                chapter(2, read(2)),
                chapter(3, ProgressRecord(page = 1, pageCount = 5, updatedAt = 3)),
            ),
        )

        assertEquals(3, result.readCount)
        assertEquals(0.8f, result.fraction, 0.0001f)
        assertEquals(SeriesStatus.READING, result.status)
        assertEquals(3L, result.resume?.documentId)
    }

    @Test
    fun `a chapter with an unknown page count adds nothing to the bar`() {
        val result = SeriesProgress.compute(listOf(chapter(1, ProgressRecord(page = 0, pageCount = 0, updatedAt = 1)), chapter(2)))

        assertEquals(1, result.readCount)
        assertEquals(0f, result.fraction)
    }

    @Test
    fun `finished chapter resumes at the next unread one`() {
        val result = SeriesProgress.compute(listOf(chapter(1, read(5)), chapter(2), chapter(3)))

        assertEquals(2L, result.resume?.documentId)
        assertEquals(0, result.resume?.page)
    }

    @Test
    fun `most recent save wins over the furthest chapter`() {
        // Re-reading chapter 1 after reaching chapter 3.
        val result = SeriesProgress.compute(
            listOf(chapter(1, reading(page = 2, at = 10)), chapter(2, read(5)), chapter(3, reading(page = 1, at = 6))),
        )

        assertEquals(1L, result.resume?.documentId)
        assertEquals(2, result.resume?.page)
    }

    @Test
    fun `finishing the last chapter wraps to the first not read one`() {
        val result = SeriesProgress.compute(listOf(chapter(1, read(1)), chapter(2), chapter(3, read(9))))

        assertEquals(SeriesStatus.READING, result.status)
        assertEquals(2L, result.resume?.documentId)
    }

    @Test
    fun `everything read is completed with no resume point`() {
        val result = SeriesProgress.compute(listOf(chapter(1, read(1)), chapter(2, read(2))))

        assertEquals(SeriesStatus.COMPLETED, result.status)
        assertEquals(1f, result.fraction)
        assertNull(result.resume)
    }

    @Test
    fun `chapter state follows the last page`() {
        assertEquals(ChapterState.Unread, SeriesProgress.chapterState(null))
        assertEquals(ChapterState.Read, SeriesProgress.chapterState(read(1)))
        assertEquals(ChapterState.Reading(3, 10), SeriesProgress.chapterState(reading(page = 3, at = 1)))
        // Page count unknown (0) is never "read".
        assertEquals(ChapterState.Reading(0, 0), SeriesProgress.chapterState(ProgressRecord(0, 0, 1)))
    }

    @Test
    fun `the percent shown stays at 99 until every chapter is finished`() {
        // PR #44 review: 9 chapters read and the 10th on page 24 of 25 is 99.6%, shown as 100% by rounding.
        val nine = (1L..9L).map { chapter(it, ProgressRecord(page = 24, pageCount = 25, updatedAt = it)) }
        val almost = SeriesProgress.compute(nine + chapter(10, ProgressRecord(page = 23, pageCount = 25, updatedAt = 10)))
        val done = SeriesProgress.compute(nine + chapter(10, ProgressRecord(page = 24, pageCount = 25, updatedAt = 10)))

        assertEquals(SeriesStatus.READING, almost.status)
        assertEquals(99, SeriesProgress.percent(almost.fraction, almost.status))
        assertEquals(SeriesStatus.COMPLETED, done.status)
        assertEquals(100, SeriesProgress.percent(done.fraction, done.status))
    }

    @Test
    fun `the percent shown rounds down while reading`() {
        // "3 de 3 lidos": Cap 03 on page 2 of 5 is 80%, never 79 from a float a hair below.
        val result = SeriesProgress.compute(
            listOf(chapter(1, read(1)), chapter(2, read(2)), chapter(3, ProgressRecord(page = 1, pageCount = 5, updatedAt = 3))),
        )

        assertEquals(80, SeriesProgress.percent(result.fraction, result.status))
        assertEquals(66, SeriesProgress.percent(2f / 3f, SeriesStatus.READING))
        assertEquals(0, SeriesProgress.percent(0f, SeriesStatus.NOT_STARTED))
        assertEquals(99, SeriesProgress.percent(1f, SeriesStatus.READING))
    }
}

