package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StripZoomTest {

    private val viewport = PixelSize(1000, 2000)

    @Test
    fun `a page centered on screen gives the same region as the paged reader`() {
        val item = StripItem(page = 3, top = 300, height = 1400)

        val tile = StripZoom.tile(viewport, item, scale = 2f, offsetX = 0f)

        assertEquals(RenderMath.zoomTile(viewport, PixelSize(1000, 1400), 2f, 0f, 0f), tile)
    }

    @Test
    fun `only the part of a page that is on screen is rendered`() {
        // The page spans -500..900 in the list; zoomed 2x the screen shows list rows 500..1500.
        val item = StripItem(page = 0, top = -500, height = 1400)

        val tile = StripZoom.tile(viewport, item, scale = 2f, offsetX = 0f)!!

        assertEquals(PixelSize(2000, 2800), tile.pageSize)
        assertEquals(PageRegion(500, 2000, 1000, 800), tile.region)
        assertEquals(0f, tile.screenTop, 0.5f)
        assertEquals(0f, tile.screenLeft, 0.5f)
    }

    @Test
    fun `a page outside the zoomed view has no region`() {
        // Visible in the list (0..2000) but not in the zoomed view (500..1500).
        val item = StripItem(page = 5, top = 1600, height = 1400)

        assertNull(StripZoom.tile(viewport, item, scale = 2f, offsetX = 0f))
    }

    @Test
    fun `zoomed at the top of the list, dragging down reaches the first row`() {
        val scale = 2.5f
        // The list is at its top: it takes nothing more.
        val offsetY = StripZoom.panY(0f, dy = 10_000f, scale = scale, viewportHeight = viewport.height) { 0f }

        assertEquals(StripZoom.maxOffset(viewport.height, scale), offsetY, 0.01f)
        // First list row on screen: center + (0 - center) * scale + offsetY = 0.
        val center = viewport.height / 2f
        assertEquals(0f, center + (0f - center) * scale + offsetY, 0.01f)
        // And the sharp region of the first page starts at its top edge, at the top of the screen.
        val tile = StripZoom.tile(viewport, StripItem(page = 0, top = 0, height = 1400), scale, 0f, offsetY)!!
        assertEquals(0, tile.region.top)
        assertEquals(0f, tile.screenTop, 0.5f)
    }

    @Test
    fun `zoomed at the end of the list, dragging up reaches the last row`() {
        val scale = 2.5f
        val offsetY = StripZoom.panY(0f, dy = -10_000f, scale = scale, viewportHeight = viewport.height) { 0f }

        assertEquals(-StripZoom.maxOffset(viewport.height, scale), offsetY, 0.01f)
        // Last list row (the bottom of the screen-sized list window) is at the bottom of the screen.
        val center = viewport.height / 2f
        assertEquals(viewport.height.toFloat(), center + (viewport.height - center) * scale + offsetY, 0.01f)
    }

    @Test
    fun `in the middle of the list the list scrolls and the layer stays centered`() {
        var scrolled = 0f
        val offsetY = StripZoom.panY(0f, dy = -300f, scale = 2f, viewportHeight = viewport.height) { scrolled += it; it }

        assertEquals(0f, offsetY, 0.01f)
        assertEquals(150f, scrolled, 0.01f)
    }

    @Test
    fun `moving away from an end first brings the layer back to centered`() {
        var scrolled = 0f
        // Shown down to the last row (offset -100), then the finger goes down by 150.
        val offsetY = StripZoom.panY(-100f, dy = 150f, scale = 2f, viewportHeight = viewport.height) { scrolled += it; it }

        assertEquals(0f, offsetY, 0.01f)
        assertEquals(-25f, scrolled, 0.01f)
    }

    @Test
    fun `zoomed, a list taller than the screen keeps the whole offset range`() {
        // 2400 px screen at 2.5x: the layer moves up to 1800 px each way; the list end stops the bottom.
        assertEquals(-1800f..1800f, StripZoom.offsetRange(2400, 2.5f, contentBottom = null))
        assertEquals(-1800f..1800f, StripZoom.offsetRange(2400, 2.5f, contentBottom = 2400f))
    }

    @Test
    fun `zoomed, a short chapter never shows past the bottom of its page`() {
        // One page of 1440 px (Codex review of PR #44): the lowest offset puts its bottom at the bottom of the screen.
        val range = StripZoom.offsetRange(2400, 2.5f, contentBottom = 1440f)

        assertEquals(600f, range.start, 0.01f)
        assertEquals(1800f, range.endInclusive, 0.01f)
        assertEquals(1440f, StripPosition.shownRows(2400, 2.5f, range.start).endInclusive, 0.01f)
    }

    @Test
    fun `zoomed, a page shorter than the zoomed screen shows from its top`() {
        // 600 px of page, 960 rows on screen at 2.5x: it cannot fill the screen (accepted limit).
        assertEquals(1800f..1800f, StripZoom.offsetRange(2400, 2.5f, contentBottom = 600f))
    }
}

