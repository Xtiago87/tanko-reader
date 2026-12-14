package dev.tiago.tankoreader.ui.debug

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageMathTest {

    @Test
    fun prefetchOrder_currentFirstThenTwoAheadThenOneBehind() {
        assertEquals(listOf(5, 6, 7, 4), prefetchOrder(current = 5, pageCount = 20))
    }

    @Test
    fun prefetchOrder_clipsAtDocumentEdges() {
        assertEquals(listOf(0, 1, 2), prefetchOrder(current = 0, pageCount = 20))
        assertEquals(listOf(19, 18), prefetchOrder(current = 19, pageCount = 20))
        assertEquals(listOf(0), prefetchOrder(current = 0, pageCount = 1))
        assertEquals(emptyList<Int>(), prefetchOrder(current = 0, pageCount = 0))
    }

    @Test
    fun fitInside_tallPageOnPhoneFillsWidth() {
        // Manga page 5:7.5 on a 1080x2400 screen: width limits.
        assertEquals(PixelSize(1080, 1620), fitInside(500f, 750f, 1080, 2400))
    }

    @Test
    fun fitInside_widePageOnPortraitTabletFillsWidthKeepsAspect() {
        assertEquals(PixelSize(1600, 800), fitInside(1000f, 500f, 1600, 2560))
    }

    @Test
    fun fitInside_heightLimited() {
        assertEquals(PixelSize(400, 800), fitInside(500f, 1000f, 1000, 800))
    }

    private val viewport = PixelSize(1000, 2000)
    private val fitted = PixelSize(1000, 1500)

    @Test
    fun pinch_keepsFocusPointFixed() {
        val zoomed = PageTransform().transformed(2f, 0f, 0f, focusX = 500f, focusY = 1000f, viewport, fitted)
        // Focus at the centre: no offset needed.
        assertEquals(PageTransform(2f, 0f, 0f), zoomed)

        val corner = PageTransform().transformed(2f, 0f, 0f, focusX = 250f, focusY = 1000f, viewport, fitted)
        // Point 250 px left of centre stays put: the page moves right by 250 px.
        assertEquals(250f, corner.offsetX, 0.01f)
    }

    @Test
    fun scaleIsClamped() {
        assertEquals(MIN_SCALE, PageTransform().transformed(0.2f, 0f, 0f, 0f, 0f, viewport, fitted).scale)
        assertEquals(MAX_SCALE, PageTransform().transformed(50f, 0f, 0f, 0f, 0f, viewport, fitted).scale)
    }

    @Test
    fun panIsClampedToPageEdges() {
        val panned = PageTransform(2f).transformed(1f, panX = 5000f, panY = -5000f, 0f, 0f, viewport, fitted)
        // Width 2000 in a 1000 viewport: at most 500 each way. Height 3000 in 2000: 500 each way.
        assertEquals(500f, panned.offsetX, 0.01f)
        assertEquals(-500f, panned.offsetY, 0.01f)
    }

    @Test
    fun noPanWithoutZoom() {
        val panned = PageTransform().transformed(1f, panX = 300f, panY = 300f, 0f, 0f, viewport, fitted)
        assertFalse(panned.isZoomed)
        assertEquals(0f, panned.offsetX)
        assertEquals(0f, panned.offsetY)
    }

    @Test
    fun doubleTap_togglesZoom() {
        val zoomed = PageTransform().doubleTapped(500f, 1000f, viewport, fitted)
        assertTrue(zoomed.isZoomed)
        assertEquals(DOUBLE_TAP_SCALE, zoomed.scale)
        assertEquals(PageTransform(), zoomed.doubleTapped(500f, 1000f, viewport, fitted))
    }

    @Test
    fun visibleRegion_unzoomedIsWholePage() {
        assertEquals(PixelRect(0, 0, 1000, 1500), visiblePageRegion(PageTransform(), viewport, fitted))
    }

    @Test
    fun visibleRegion_zoomedIsViewportSizedWindowIntoScaledPage() {
        // 2x: page is 2000x3000, centred. The viewport shows its middle 1000x2000.
        assertEquals(PixelRect(500, 500, 1500, 2500), visiblePageRegion(PageTransform(2f), viewport, fitted))
        // Panned fully right (+500): the left edge of the page is visible.
        assertEquals(PixelRect(0, 500, 1000, 2500), visiblePageRegion(PageTransform(2f, 500f, 0f), viewport, fitted))
    }

    @Test
    fun visibleRegion_nullWhenOffscreen() {
        assertNull(visiblePageRegion(PageTransform(1f, 5000f, 0f), viewport, fitted))
    }
}
