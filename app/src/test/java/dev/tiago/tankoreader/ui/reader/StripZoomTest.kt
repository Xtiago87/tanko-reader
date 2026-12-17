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
}
