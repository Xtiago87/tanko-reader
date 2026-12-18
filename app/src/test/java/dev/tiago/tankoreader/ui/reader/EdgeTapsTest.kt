package dev.tiago.tankoreader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeTapsTest {

    @Test
    fun `the sides turn the page and the middle does not`() {
        assertTrue(EdgeTaps.isEdge(0.1f))
        assertTrue(EdgeTaps.isEdge(0.9f))
        assertFalse(EdgeTaps.isEdge(0.5f))
        assertFalse(EdgeTaps.isEdge(0.3f))
        assertFalse(EdgeTaps.isEdge(0.7f))
    }

    @Test
    fun `quick taps during the animation each turn one page`() {
        val taps = PageTapQueue()

        // Four taps on page 3 before the first animation ends: the page on screen is still 3.
        assertEquals(4, taps.target(current = 3, delta = 1, count = 20))
        assertEquals(5, taps.target(current = 3, delta = 1, count = 20))
        assertEquals(6, taps.target(current = 4, delta = 1, count = 20))
        assertEquals(7, taps.target(current = 4, delta = 1, count = 20))
        // The cancelled animations end; the last one arrives.
        taps.finished(4)
        taps.finished(5)
        taps.finished(6)
        taps.finished(7)

        assertEquals(8, taps.target(current = 7, delta = 1, count = 20))
    }

    @Test
    fun `going back during the animation counts from where it goes`() {
        val taps = PageTapQueue()

        taps.target(current = 3, delta = 1, count = 20)
        taps.target(current = 3, delta = 1, count = 20)

        assertEquals(4, taps.target(current = 3, delta = -1, count = 20))
    }

    @Test
    fun `a swipe that stops the animation lets taps count from the page on screen`() {
        val taps = PageTapQueue()
        taps.target(current = 3, delta = 1, count = 20)

        // The user swiped back to page 2 mid-animation: the animation to 4 ended without arriving.
        taps.finished(4)

        assertEquals(3, taps.target(current = 2, delta = 1, count = 20))
    }

    @Test
    fun `taps stop at the ends and do not queue past them`() {
        val taps = PageTapQueue()

        assertEquals(9, taps.target(current = 8, delta = 1, count = 10))
        assertNull(taps.target(current = 8, delta = 1, count = 10))
        assertEquals(8, taps.target(current = 8, delta = -1, count = 10))
    }

    @Test
    fun `a slider jump replaces pending taps`() {
        val taps = PageTapQueue()
        taps.target(current = 3, delta = 1, count = 20)

        taps.reset()

        assertEquals(11, taps.target(current = 10, delta = 1, count = 20))
    }

    @Test
    fun `screen edges map to previous, controls and next`() {
        assertEquals(TapAction.PREVIOUS, EdgeTaps.action(0.1f, rtl = false))
        assertEquals(TapAction.CONTROLS, EdgeTaps.action(0.5f, rtl = false))
        assertEquals(TapAction.NEXT, EdgeTaps.action(0.9f, rtl = false))
    }

    @Test
    fun `in RTL the left edge goes forward`() {
        assertEquals(TapAction.NEXT, EdgeTaps.action(0.1f, rtl = true))
        assertEquals(TapAction.PREVIOUS, EdgeTaps.action(0.9f, rtl = true))
    }

    @Test
    fun `a swipe during the animation goes the way the pager would`() {
        // Finger to the left: forward in LTR, back in RTL (pages come from the left there).
        assertEquals(1, EdgeTaps.swipeStep(-200f, rtl = false))
        assertEquals(-1, EdgeTaps.swipeStep(200f, rtl = false))
        assertEquals(-1, EdgeTaps.swipeStep(-200f, rtl = true))
        assertEquals(1, EdgeTaps.swipeStep(200f, rtl = true))
    }
}
