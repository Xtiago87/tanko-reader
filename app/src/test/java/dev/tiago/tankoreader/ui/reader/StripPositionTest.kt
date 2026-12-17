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
}
