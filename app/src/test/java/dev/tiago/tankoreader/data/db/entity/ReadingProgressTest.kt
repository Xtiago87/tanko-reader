package dev.tiago.tankoreader.data.db.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingProgressTest {

    private fun progress(page: Int, pageCount: Int) = ReadingProgress(
        documentUri = "content://doc/1",
        seriesUri = "content://series/1",
        page = page,
        pageCount = pageCount,
        updatedAt = 0L,
    )

    @Test
    fun `first page of ten counts as ten percent`() {
        assertEquals(0.1f, progress(page = 0, pageCount = 10).fraction, 0.0001f)
    }

    @Test
    fun `last page is complete`() {
        val last = progress(page = 9, pageCount = 10)
        assertEquals(1f, last.fraction, 0.0001f)
        assertTrue(last.isCompleted)
    }

    @Test
    fun `unknown page count is zero and not complete`() {
        val unknown = progress(page = 3, pageCount = 0)
        assertEquals(0f, unknown.fraction, 0.0001f)
        assertFalse(unknown.isCompleted)
    }

    @Test
    fun `page beyond count is clamped`() {
        assertEquals(1f, progress(page = 20, pageCount = 10).fraction, 0.0001f)
    }
}
