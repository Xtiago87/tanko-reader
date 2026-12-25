package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTransformTest {

    private val phone = PixelSize(1080, 2400)

    @Test
    fun `fit sizes for the three modes`() {
        val page = PageSize(600, 900)

        assertEquals(PixelSize(1080, 1620), PageLayout.fitSize(page, phone, FitMode.PAGE))
        assertEquals(PixelSize(1080, 1620), PageLayout.fitSize(page, phone, FitMode.WIDTH))
        assertEquals(PixelSize(1600, 2400), PageLayout.fitSize(page, phone, FitMode.HEIGHT))
        // Landscape: "Página inteira" fits the height, "Largura" overflows vertically.
        val landscape = PixelSize(2400, 1080)
        assertEquals(PixelSize(720, 1080), PageLayout.fitSize(page, landscape, FitMode.PAGE))
        assertEquals(PixelSize(2400, 3600), PageLayout.fitSize(page, landscape, FitMode.WIDTH))
    }

    @Test
    fun `huge layouts render smaller with the same aspect`() {
        val strip = PixelSize(1080, 20_000)

        val size = PageLayout.renderSize(strip, maxPixels = 5_184_000)

        assertTrue(size.width.toLong() * size.height <= 5_184_000)
        assertEquals(1080f / 20_000f, size.width.toFloat() / size.height, 0.001f)
        assertEquals(phone, PageLayout.renderSize(phone, maxPixels = 5_184_000))
    }

    @Test
    fun `a page that fits stays centered and cannot pan`() {
        val base = PixelSize(1080, 1620)
        val t = PageTransform.initial(base, phone, rtl = false)

        assertEquals(PageTransform(1f, 0.5f, 0.5f), t)
        assertFalse(t.canPanX(-50f, base, phone))
        assertFalse(t.canPanY(-50f, base, phone))
        assertEquals(t, t.panBy(-300f, 200f, base, phone))
    }

    @Test
    fun `width mode opens at the top of a tall page and scrolls to the bottom edge`() {
        val base = PixelSize(1080, 4800)
        var t = PageTransform.initial(base, phone, rtl = false)

        assertEquals(1200f, t.offsetY(base), 0.5f) // top edge at the top of the screen
        assertFalse(t.canPanY(100f, base, phone)) // already at the top
        assertTrue(t.canPanY(-100f, base, phone))

        t = t.panBy(0f, -5000f, base, phone) // drag far up: clamped at the bottom edge
        assertEquals(-1200f, t.offsetY(base), 0.5f)
        assertFalse(t.canPanY(-100f, base, phone)) // at the edge: the next swipe turns the page
        assertTrue(t.canPanY(100f, base, phone))
    }

    @Test
    fun `height mode starts on the side where reading starts`() {
        val base = PixelSize(1600, 2400)

        val ltr = PageTransform.initial(base, phone, rtl = false)
        val rtl = PageTransform.initial(base, phone, rtl = true)

        assertEquals(260f, ltr.offsetX(base), 0.5f) // left edge visible
        assertEquals(-260f, rtl.offsetX(base), 0.5f) // right edge visible
        assertFalse(ltr.canPanX(50f, base, phone))
        assertTrue(ltr.canPanX(-50f, base, phone))
        assertFalse(rtl.canPanX(-50f, base, phone))
        assertTrue(rtl.canPanX(50f, base, phone))
    }

    @Test
    fun `double tap keeps the tapped point under the finger`() {
        val base = PixelSize(1080, 1620)
        val tapX = 300f
        val tapY = 900f
        val before = PageTransform.initial(base, phone, rtl = false)

        val after = before.zoomAround(PageTransform.DOUBLE_TAP_SCALE, tapX, tapY, base, phone)

        assertEquals(2.5f, after.scale)
        // Page point under the tap, before and after: screen = c + (point - 0.5) * B * s + offset.
        fun screenX(t: PageTransform, fx: Float) = phone.width / 2f + (fx - 0.5f) * base.width * t.scale + t.offsetX(base)
        val fx = 0.5f + (tapX - phone.width / 2f) / base.width
        assertEquals(tapX, screenX(after, fx), 0.5f)
        assertTrue(after.isZoomed)
    }

    @Test
    fun `zoom is clamped and zooming out recenters`() {
        val base = PixelSize(1080, 1620)
        val zoomed = PageTransform().zoomAround(50f, 0f, 0f, base, phone)
        assertEquals(PageTransform.MAX_SCALE, zoomed.scale)

        val out = zoomed.zoomAround(0.1f, 0f, 0f, base, phone)
        assertEquals(PageTransform(1f, 0.5f, 0.5f), out)
    }

    @Test
    fun `zoom survives rotation as the same page point at the center`() {
        val portraitBase = PixelSize(1080, 1620)
        val zoomed = PageTransform(scale = 5f, centerX = 0.45f, centerY = 0.6f).clamped(portraitBase, phone)

        // After rotating, the page is laid out again; the transform is page-relative, so it maps
        // to the same page point at the center of the new screen.
        val landscape = PixelSize(2400, 1080)
        val landscapeBase = PageLayout.fitSize(PageSize(600, 900), landscape, FitMode.PAGE)
        val restored = zoomed.clamped(landscapeBase, landscape)

        assertEquals(5f, restored.scale)
        assertEquals(0.45f, restored.centerX, 0.0001f)
        assertEquals(0.6f, restored.centerY, 0.0001f)
    }

    @Test
    fun `after rotation a point that would leave an empty band is clamped to the page edge`() {
        val landscape = PixelSize(2400, 1080)
        val landscapeBase = PixelSize(720, 1080)
        // At 3x the page is still narrower than the landscape screen: it is centered horizontally.
        val restored = PageTransform(scale = 3f, centerX = 0.3f, centerY = 0.7f).clamped(landscapeBase, landscape)

        assertEquals(0.5f, restored.centerX, 0.0001f)
        assertEquals(0.7f, restored.centerY, 0.0001f)
    }

    @Test
    fun `engine errors map to the reader error screen`() {
        assertEquals(ReaderError.PASSWORD_PROTECTED, PageRendererException.PasswordProtected().toReaderError())
        assertEquals(ReaderError.CORRUPTED, PageRendererException.Corrupted().toReaderError())
        assertEquals(ReaderError.CORRUPTED, PageRendererException.PageFailed().toReaderError())
        assertEquals(ReaderError.UNREADABLE, PageRendererException.Unreadable().toReaderError())
        assertEquals(ReaderError.UNREADABLE, PageRendererException.OutOfMemory().toReaderError())
        assertEquals(ReaderError.UNREADABLE, PageRendererException.NoSpace().toReaderError())
    }

    @Test
    fun `double-tap after a fit change zooms on the current page size`() {
        val viewport = PixelSize(1000, 2000)
        // "Altura": the page is wider than the screen and opens at its left edge (LTR).
        val height = PixelSize(1429, 2000)
        val opened = PageTransform.initial(height, viewport, rtl = false)

        val zoomed = opened.doubleTap(500f, 1000f, height, viewport, rtl = false)

        assertEquals(PageTransform.DOUBLE_TAP_SCALE, zoomed.scale, 0.001f)
        // The tapped point (left part of the page) stays under the finger, not the page center.
        assertEquals(opened.centerX, zoomed.centerX, 0.001f)
        assertTrue(zoomed.centerX < 0.4f)
    }

    @Test
    fun `double-tap while zoomed goes back to where the current layout opens`() {
        val viewport = PixelSize(1000, 2000)
        val page = PixelSize(1000, 1400)
        val width = PixelSize(1000, 2800)
        val zoomed = PageTransform().doubleTap(500f, 1000f, page, viewport, rtl = false)

        // Fit changed to "Largura" while zoomed: the reset uses the new layout (top edge).
        val reset = zoomed.doubleTap(500f, 1000f, width, viewport, rtl = false)

        assertEquals(PageTransform.initial(width, viewport, rtl = false), reset)
        assertTrue(reset.centerY < 0.5f)
    }
}
