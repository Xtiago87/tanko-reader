package dev.tiago.tankoreader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarMetricsTest {

    @Test
    fun `with the mockup spacing the bubble reaches the page label`() {
        // 20 dp (mockup 06): the bubble's top is 4 dp above the bottom of "Pág. 1 de 8" (visual QA).
        assertEquals(-4, BottomBarMetrics.bubbleClearance(sliderTop = 20))
    }

    @Test
    fun `the bubble keeps clear of the page label`() {
        assertTrue(BottomBarMetrics.bubbleClearance() >= 8)
    }
}
