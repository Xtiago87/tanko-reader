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

    @Test
    fun `the slider touch row is at least 48 dp and centered on the drawn row`() {
        assertTrue(BottomBarMetrics.SLIDER_TOUCH_DP >= 48)
        assertEquals(
            BottomBarMetrics.SLIDER_TOUCH_DP,
            BottomBarMetrics.SLIDER_ROW_DP + 2 * BottomBarMetrics.SLIDER_TOUCH_OVERHANG_DP,
        )
        // The touch row reaches above the drawn one, never above the label row.
        assertTrue(BottomBarMetrics.SLIDER_TOP_DP - BottomBarMetrics.SLIDER_TOUCH_OVERHANG_DP >= 0)
    }

    @Test
    fun `slider touches in the margins count as the track ends`() {
        val geometry = SliderGeometry(widthPx = 1000f, insetPx = 100f, pageCount = 5, rtl = false)
        assertEquals(0, geometry.pageAt(20f))
        assertEquals(4, geometry.pageAt(990f))
        assertEquals(2, geometry.pageAt(500f))
        assertEquals(400f, geometry.activeWidth(geometry.thumbX(2)), 0.01f)
    }

    @Test
    fun `a one page slider always seeks page 1`() {
        val geometry = SliderGeometry(widthPx = 1000f, insetPx = 0f, pageCount = 1, rtl = true)
        assertEquals(0, geometry.pageAt(900f))
    }

    @Test
    fun `large fonts add room above the slider and the default font adds none`() {
        assertEquals(0f, BottomBarMetrics.largeFontExtraDp(16f), 0.001f)
        assertEquals(0f, BottomBarMetrics.largeFontExtraDp(14f), 0.001f)
        // Font at 2.0: the bubble and the label line are 16 dp taller; the gap stays as at 1.0.
        val extra = BottomBarMetrics.largeFontExtraDp(32f)
        val labelBottom = (BottomBarMetrics.LABEL_ROW_DP + 32) / 2f
        val bubbleTop = BottomBarMetrics.LABEL_ROW_DP + BottomBarMetrics.SLIDER_TOP_DP + extra -
            BottomBarMetrics.BUBBLE_GAP_DP - (BottomBarMetrics.BUBBLE_HEIGHT_DP + 16)
        assertEquals(BottomBarMetrics.bubbleClearance().toFloat(), bubbleTop - labelBottom, 0.001f)
    }
}
