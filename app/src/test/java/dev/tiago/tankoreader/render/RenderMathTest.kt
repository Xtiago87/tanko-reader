package dev.tiago.tankoreader.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderMathTest {

    @Test
    fun `preload window keeps 1 behind and 2 ahead`() {
        assertEquals(4..7, RenderMath.preloadWindow(current = 5, pageCount = 100))
    }

    @Test
    fun `preload window is clamped at the document edges`() {
        assertEquals(0..2, RenderMath.preloadWindow(current = 0, pageCount = 100))
        assertEquals(98..99, RenderMath.preloadWindow(current = 99, pageCount = 100))
        assertEquals(0..0, RenderMath.preloadWindow(current = 0, pageCount = 1))
        assertTrue(RenderMath.preloadWindow(current = 0, pageCount = 0).isEmpty())
    }

    @Test
    fun `load order renders current page first, then forward, then behind`() {
        assertEquals(listOf(5, 6, 7, 4), RenderMath.loadOrder(current = 5, pageCount = 100))
        assertEquals(listOf(0, 1, 2), RenderMath.loadOrder(current = 0, pageCount = 100))
        assertEquals(listOf(99, 98), RenderMath.loadOrder(current = 99, pageCount = 100))
        assertEquals(emptyList<Int>(), RenderMath.loadOrder(current = 0, pageCount = 0))
    }

    @Test
    fun `fit inside keeps aspect ratio and fills the limiting side`() {
        // Manga page 2:3 on a 1080 x 2000 phone viewport: width is the limit.
        assertEquals(PixelSize(1080, 1620), RenderMath.fitInside(PageSize(400, 600), 1080, 2000))
        // Same page on a wide viewport: height is the limit.
        assertEquals(PixelSize(1000, 1500), RenderMath.fitInside(PageSize(400, 600), 2560, 1500))
    }

    @Test
    fun `fit inside survives degenerate sizes`() {
        assertEquals(PixelSize(1, 1), RenderMath.fitInside(PageSize(0, 600), 1080, 2000))
        assertEquals(PixelSize(1, 1), RenderMath.fitInside(PageSize(400, 600), 0, 0))
    }

    @Test
    fun `zoom tile at 1x covers the whole displayed page`() {
        val tile = RenderMath.zoomTile(PixelSize(1000, 2000), PixelSize(1000, 1500), 1f, 0f, 0f)
        assertNotNull(tile)
        tile!!
        assertEquals(PixelSize(1000, 1500), tile.pageSize)
        assertEquals(PageRegion(0, 0, 1000, 1500), tile.region)
        assertEquals(0f, tile.screenLeft, 0.01f)
        assertEquals(250f, tile.screenTop, 0.01f)
    }

    @Test
    fun `zoom tile at 2x centered shows the middle quarter at screen size`() {
        val tile = RenderMath.zoomTile(PixelSize(1000, 1000), PixelSize(1000, 1000), 2f, 0f, 0f)!!
        assertEquals(PixelSize(2000, 2000), tile.pageSize)
        assertEquals(PageRegion(500, 500, 1000, 1000), tile.region)
        assertEquals(0f, tile.screenLeft, 0.01f)
        assertEquals(0f, tile.screenTop, 0.01f)
    }

    @Test
    fun `zoom tile follows the pan offset`() {
        // Panned right by 500 px at 2x: the left half of the scaled page is visible.
        val tile = RenderMath.zoomTile(PixelSize(1000, 1000), PixelSize(1000, 1000), 2f, 500f, 0f)!!
        assertEquals(PageRegion(0, 500, 1000, 1000), tile.region)
        assertEquals(0f, tile.screenLeft, 0.01f)
    }

    @Test
    fun `zoom tile never exceeds the viewport`() {
        val tile = RenderMath.zoomTile(PixelSize(1600, 2400), PixelSize(1600, 2400), 5f, 123f, -456f)!!
        assertTrue(tile.region.width <= 1601)
        assertTrue(tile.region.height <= 2401)
    }

    @Test
    fun `zoom tile is null when the page is off screen`() {
        assertNull(RenderMath.zoomTile(PixelSize(1000, 1000), PixelSize(1000, 1000), 2f, 5000f, 0f))
    }

    @Test
    fun `max offset stops the page edge at the viewport edge`() {
        assertEquals(500f, RenderMath.maxOffset(contentLength = 1000, viewportLength = 1000, scale = 2f), 0.01f)
        // Content narrower than the viewport even when zoomed: no panning on that axis.
        assertEquals(0f, RenderMath.maxOffset(contentLength = 400, viewportLength = 1000, scale = 2f), 0.01f)
    }
}
