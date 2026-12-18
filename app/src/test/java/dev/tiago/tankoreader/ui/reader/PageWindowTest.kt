package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.render.RenderMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageWindowTest {

    @Test
    fun `three short pages on screen at the end of the list all stay rendered`() {
        // 1080 × 2400 screen, three 1080 × 720 pages at tops 0, 720 and 1440: the list is at its end,
        // so the current page is the last one (StripPosition), and the pre-load window alone misses page 0.
        val items = listOf(StripSlot(0, 0, 720), StripSlot(1, 720, 720), StripSlot(2, 1440, 720))
        val current = StripPosition.current(items, pageCount = 3, atEnd = StripPosition.atEnd(items, 3, 2400), centerRow = 1200f)!!
        assertEquals(2, current)
        assertFalse(0 in RenderMath.preloadWindow(current, 3, ahead = 2, behind = 1))

        val keep = PageWindow.keep(current, pageCount = 3, ahead = 2, behind = 1, visible = 0..2)
        val order = PageWindow.loadOrder(current, pageCount = 3, ahead = 2, behind = 1, visible = 0..2)

        assertEquals(setOf(0, 1, 2), keep)
        assertEquals(listOf(2, 1, 0), order)
    }

    @Test
    fun `pages on screen are rendered before the pre-load window`() {
        val order = PageWindow.loadOrder(current = 5, pageCount = 20, ahead = 2, behind = 1, visible = 4..6)

        assertEquals(listOf(5, 4, 6, 7), order)
    }

    @Test
    fun `without pages on screen the window is the usual 2 ahead and 1 behind`() {
        val keep = PageWindow.keep(current = 5, pageCount = 20, ahead = 2, behind = 1, visible = IntRange.EMPTY)

        assertEquals(setOf(4, 5, 6, 7), keep)
    }

    @Test
    fun `pages on screen are clamped to the document`() {
        val keep = PageWindow.keep(current = 0, pageCount = 2, ahead = 2, behind = 1, visible = 0..3)

        assertTrue(keep == setOf(0, 1))
    }

    @Test
    fun `quick taps move the window to the page the animation goes to`() {
        // Settled on 3, ten taps: the animation heads to 13. Pages 3 to 11 are passed over, not rendered.
        val order = PageWindow.loadOrder(current = 13, pageCount = 40, ahead = 2, behind = 1, visible = IntRange.EMPTY)

        assertEquals(listOf(13, 14, 15, 12), order)
    }

    @Test
    fun `pages the pager is drawing keep their bitmap but are not rendered for that`() {
        val keep = PageWindow.keep(current = 13, pageCount = 40, ahead = 2, behind = 1, visible = IntRange.EMPTY, shown = 3..4)
        val order = PageWindow.loadOrder(current = 13, pageCount = 40, ahead = 2, behind = 1, visible = IntRange.EMPTY)

        assertEquals(setOf(3, 4, 12, 13, 14, 15), keep)
        assertFalse(3 in order || 4 in order)
    }
}
