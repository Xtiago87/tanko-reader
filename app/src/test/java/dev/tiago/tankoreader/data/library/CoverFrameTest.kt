package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageSize
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverFrameTest {

    @Test
    fun `an ordinary page is shown whole`() {
        assertEquals(CoverFrame(pageHeight = 1080, visible = PageRegion(0, 0, 720, 1080)), CoverFrame.of(PageSize(800, 1200), width = 720))
    }

    @Test
    fun `a webtoon strip shows its top in the proportion of the cards, without being squeezed`() {
        val frame = CoverFrame.of(PageSize(800, 8000), width = 720)
        assertEquals(7200, frame.pageHeight)
        assertEquals(PageRegion(0, 0, 720, 1080), frame.visible)
    }

    @Test
    fun `a tall page up to three times its width is still shown whole`() {
        assertEquals(2160, CoverFrame.of(PageSize(100, 300), width = 720).visible.height)
    }

    @Test
    fun `degenerate sizes do not overflow`() {
        assertEquals(1, CoverFrame.of(PageSize(100_000, 1), width = 720).pageHeight)
        assertEquals(1080, CoverFrame.of(PageSize(1, 100_000_000), width = 720).visible.height)
        assertEquals(1080, CoverFrame.of(PageSize(0, 100), width = 720).visible.height)
    }
}
