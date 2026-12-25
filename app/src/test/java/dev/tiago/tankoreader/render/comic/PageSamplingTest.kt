package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageSamplingTest {

    @Test
    fun `an image is decoded at the smallest power of two that still covers the target`() {
        assertEquals(1, PageSampling.sampleSize(1000, 2000, 1000, 2000))
        assertEquals(1, PageSampling.sampleSize(1999, 3999, 1000, 2000))
        assertEquals(2, PageSampling.sampleSize(2000, 4000, 1000, 2000))
        assertEquals(4, PageSampling.sampleSize(8000, 16000, 1700, 3400))
    }

    @Test
    fun `a small image is never enlarged by the decoder`() {
        assertEquals(1, PageSampling.sampleSize(300, 400, 1080, 2400))
    }

    @Test
    fun `a huge image is sampled more, to fit the memory`() {
        // 10 000 x 10 000 asked at full size: 100 MP, over the 16 MP of a bitmap.
        val sample = PageSampling.sampleSize(10_000, 10_000, 10_000, 10_000)
        assertEquals(4, sample)
        assertTrue(10_000L / sample * (10_000L / sample) <= PageSampling.MAX_DECODED_PIXELS)
    }

    @Test
    fun `absurd dimensions are refused`() {
        assertTrue(PageSampling.isAllowed(800, 60_000))
        assertTrue(PageSampling.isAllowed(10_000, 14_000))
        assertFalse(PageSampling.isAllowed(40_000, 40_000))
        assertFalse(PageSampling.isAllowed(1, 1_000_000))
        assertFalse(PageSampling.isAllowed(0, 100))
        assertFalse(PageSampling.isAllowed(-1, -1))
    }

    @Test
    fun `a region of the scaled page is mapped to the pixels of the image`() {
        // Page of 1000 x 2000 shown at 2000 x 4000.
        val source = PageSampling.sourceRegion(PageSize(1000, 2000), 2000, 4000, PageRegion(500, 1000, 400, 600))
        // One extra pixel on each side, for the filter at the edges.
        assertEquals(PageRegion(249, 499, 202, 302), source)
    }

    @Test
    fun `the source region stays inside the image`() {
        val source = PageSampling.sourceRegion(PageSize(1000, 2000), 2000, 4000, PageRegion(0, 3900, 2000, 100))
        assertEquals(PageRegion(0, 1949, 1000, 51), source)
    }

    @Test
    fun `a region outside the page still maps to one pixel`() {
        val source = PageSampling.sourceRegion(PageSize(100, 100), 100, 100, PageRegion(500, 500, 10, 10))
        assertTrue(source.width >= 1 && source.height >= 1 && source.left + source.width <= 100 && source.top + source.height <= 100)
    }
}
