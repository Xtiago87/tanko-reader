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
    fun `the card text is in the middle of the rows of the card on screen`() {
        // Issue #60: the strip stopped with the card on the bottom 60% of the screen (1440 rows).
        val items = listOf(StripSlot(4, top = -567, size = 1527), StripSlot(5, top = 960, size = height))
        val shown = StripPosition.cardRowsShown(items, pageCount = 5, viewportHeight = height)

        assertEquals(1440, shown)
        assertEquals(620, StripPosition.cardTextTop(shown, textHeight = 200, minTop = 40))
        // Filling the screen, it is in the middle of the card.
        val full = StripPosition.cardRowsShown(listOf(StripSlot(5, top = 0, size = height)), pageCount = 5, viewportHeight = height)
        assertEquals(1100, StripPosition.cardTextTop(full, textHeight = 200, minTop = 40))
    }

    @Test
    fun `with too few rows of the card on screen its text comes in from the top of the card`() {
        assertEquals(40, StripPosition.cardTextTop(shown = 100, textHeight = 200, minTop = 40))
    }

    @Test
    fun `with only pages on screen no row of the card is shown`() {
        val items = listOf(StripSlot(3, top = -1000, size = 3000), StripSlot(4, top = 2000, size = 3000))

        assertEquals(0, StripPosition.cardRowsShown(items, pageCount = 5, viewportHeight = height))
    }
}
