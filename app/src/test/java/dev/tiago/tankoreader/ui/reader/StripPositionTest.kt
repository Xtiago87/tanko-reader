package dev.tiago.tankoreader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StripPositionTest {

    // 1080 × 2400 phone; the "Próximo" card is as tall as the screen.
    private val height = 2400
    private val center = height / 2f

    @Test
    fun `a short page followed by the card does not open the next chapter when the chapter opens`() {
        // One landscape page (1080 × 600) and the card: the card already crosses the middle.
        val items = listOf(StripSlot(0, top = 0, size = 600), StripSlot(1, top = 600, size = height))
        val atEnd = StripPosition.atEnd(items, totalCount = 2, viewportHeight = height)

        assertFalse(atEnd)
        assertEquals(0, StripPosition.current(items, pageCount = 1, atEnd = atEnd, centerRow = center))
        assertFalse(StripPosition.onCard(items, pageCount = 1, hasNext = true, atEnd = atEnd, userScrolled = false))
        // Even after some scrolling, the card counts only at the end of the list.
        assertFalse(StripPosition.onCard(items, pageCount = 1, hasNext = true, atEnd = atEnd, userScrolled = true))
    }

    @Test
    fun `scrolling to the end reaches the card`() {
        // Scrolled by 600: the card fills the screen.
        val items = listOf(StripSlot(1, top = 0, size = height))
        val atEnd = StripPosition.atEnd(items, totalCount = 2, viewportHeight = height)

        assertTrue(atEnd)
        assertEquals(1, StripPosition.current(items, pageCount = 1, atEnd = atEnd, centerRow = center))
        assertTrue(StripPosition.onCard(items, pageCount = 1, hasNext = true, atEnd = atEnd, userScrolled = true))
        // Not without the user having scrolled (e.g. restored there).
        assertFalse(StripPosition.onCard(items, pageCount = 1, hasNext = true, atEnd = atEnd, userScrolled = false))
    }

    @Test
    fun `a short last page after a tall one counts as read at the end of the list`() {
        // Last chapter (no card): a tall page 3000 px, then a landscape last page of 600 px, scrolled to the end.
        val items = listOf(StripSlot(8, top = -1200, size = 3000), StripSlot(9, top = 1800, size = 600))
        val atEnd = StripPosition.atEnd(items, totalCount = 10, viewportHeight = height)

        assertTrue(atEnd)
        // The middle of the screen is still on page 8, but page 9 is the one reached.
        assertEquals(9, StripPosition.current(items, pageCount = 10, atEnd = atEnd, centerRow = center))
    }

    @Test
    fun `away from the end the page in the middle is the current one`() {
        val items = listOf(StripSlot(3, top = -1000, size = 3000), StripSlot(4, top = 2000, size = 3000))
        val atEnd = StripPosition.atEnd(items, totalCount = 11, viewportHeight = height)

        assertFalse(atEnd)
        assertEquals(3, StripPosition.current(items, pageCount = 10, atEnd = atEnd, centerRow = center))
    }

    @Test
    fun `zoomed, the last page off screen does not finish the chapter until it is revealed`() {
        // The geometry of the short last page above, scrolled to the end of the list, but zoomed 2.5x
        // around the middle: the top of page 9 is at 1200 + (1800 - 1200) * 2.5 = 2700 px, below the screen.
        val items = listOf(StripSlot(8, top = -1200, size = 3000), StripSlot(9, top = 1800, size = 600))
        val scale = 2.5f

        val centered = StripPosition.atEnd(items, totalCount = 10, viewportHeight = height, scale = scale, offsetY = 0f)
        assertFalse(centered)
        assertEquals(8, StripPosition.current(items, pageCount = 10, atEnd = centered, centerRow = center))

        // Dragging up until the bottom of the list is on screen (the layer at its lowest offset).
        val revealed = StripZoom.panY(0f, dy = -10_000f, scale = scale, viewportHeight = height) { 0f }
        val atEnd = StripPosition.atEnd(items, totalCount = 10, viewportHeight = height, scale = scale, offsetY = revealed)
        assertTrue(atEnd)
        assertEquals(9, StripPosition.current(items, pageCount = 10, atEnd = atEnd, centerRow = center - revealed / scale))
    }

    @Test
    fun `zoomed halfway down, the end is not reached yet`() {
        val items = listOf(StripSlot(8, top = -1200, size = 3000), StripSlot(9, top = 1800, size = 600))
        // Page 9 starts to show, but the bottom of the list (2400) is not on screen yet.
        val offsetY = -1000f

        assertTrue(StripPosition.shownRows(height, 2.5f, offsetY).endInclusive < 2400f)
        assertFalse(StripPosition.atEnd(items, totalCount = 10, viewportHeight = height, scale = 2.5f, offsetY = offsetY))
    }

    @Test
    fun `zoomed, the share of the screen the card fills and how far back takes it off`() {
        // 2.5x around the middle: the screen shows list rows 720 to 1680. Last page ends at 1488,
        // the card below it fills rows 1488 to 1680: a fifth of the screen.
        val items = listOf(StripSlot(9, top = -1512, size = 3000), StripSlot(10, top = 1488, size = height))

        assertEquals(0.2f, StripPosition.cardShare(items, pageCount = 10, viewportHeight = height, scale = 2.5f), 0.001f)
        assertEquals(192f, StripPosition.scrollBackOffCard(items, pageCount = 10, viewportHeight = height, scale = 2.5f), 0.01f)
        // At 1x the same list shows rows 0 to 2400: the card fills 38% of the screen.
        assertEquals(0.38f, StripPosition.cardShare(items, pageCount = 10, viewportHeight = height), 0.001f)
    }

    @Test
    fun `zoomed, the card fills the whole screen before the end of the list`() {
        // Card from row 600: at 2.5x (rows 720 to 1680) only the card is on screen, the list is not at its end.
        val items = listOf(StripSlot(9, top = -2400, size = 3000), StripSlot(10, top = 600, size = height))

        assertEquals(1f, StripPosition.cardShare(items, pageCount = 10, viewportHeight = height, scale = 2.5f), 0.001f)
        assertFalse(StripPosition.atEnd(items, totalCount = 11, viewportHeight = height))
    }

    @Test
    fun `no card on screen, nothing to take back`() {
        val items = listOf(StripSlot(8, top = 0, size = 3000))

        assertEquals(0f, StripPosition.cardShare(items, pageCount = 10, viewportHeight = height, scale = 2.5f), 0f)
        assertEquals(0f, StripPosition.scrollBackOffCard(items, pageCount = 10, viewportHeight = height, scale = 2.5f), 0f)
    }
}
