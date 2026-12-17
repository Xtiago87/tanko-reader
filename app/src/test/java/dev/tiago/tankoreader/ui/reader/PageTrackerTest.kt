package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PageTrackerTest {

    private val saved = mutableListOf<Int>()

    private fun TestScope.tracker(pageCount: Int, start: Int = 0) =
        PageTracker(pageCount, start, ProgressSaver(backgroundScope, lastPage = pageCount - 1) { saved += it })

    @Test
    fun `opening a chapter saves nothing`() = runTest {
        val pages = tracker(pageCount = 10, start = 3)

        assertFalse(pages.onItem(3))
        pages.onShown(3)
        runCurrent()

        assertEquals(emptyList<Int>(), saved)
    }

    @Test
    fun `every page change is saved`() = runTest {
        val pages = tracker(pageCount = 10)

        assertTrue(pages.onItem(1))
        runCurrent()
        assertTrue(pages.onItem(2))
        runCurrent()

        assertEquals(listOf(1, 2), saved)
    }

    @Test
    fun `a one-page PDF without a next chapter is finished when its page is shown`() = runTest {
        val pages = tracker(pageCount = 1)

        pages.onItem(0)
        pages.onShown(0)
        runCurrent()

        assertEquals(listOf(0), saved)
    }

    @Test
    fun `a one-page PDF is finished when the reader moves on to the next chapter card`() = runTest {
        val pages = tracker(pageCount = 1)

        // The page could not be rendered (never shown); the user swipes to "Próximo".
        assertFalse(pages.onItem(1))
        runCurrent()

        assertEquals(listOf(0), saved)
    }

    @Test
    fun `a one-page PDF shown and then left for the next chapter is saved once`() = runTest {
        val pages = tracker(pageCount = 1)

        pages.onShown(0)
        runCurrent()
        pages.onItem(1)
        runCurrent()

        assertEquals(listOf(0), saved)
    }

    @Test
    fun `the next chapter card counts as the last page`() = runTest {
        val pages = tracker(pageCount = 3, start = 1)

        pages.onItem(2)
        runCurrent()
        pages.onItem(3)
        runCurrent()

        assertEquals(listOf(2), saved)
    }
}
