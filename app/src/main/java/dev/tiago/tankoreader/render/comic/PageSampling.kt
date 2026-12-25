package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageSize
import kotlin.math.ceil
import kotlin.math.floor

/** Which pixels of an image are decoded for a page of the screen, so a huge image never has to fit in memory. */
internal object PageSampling {

    /** 64 MB at ARGB_8888. */
    const val MAX_DECODED_PIXELS = 16L * 1024 * 1024

    /** A webtoon strip reaches the 65 535 px of a JPEG. */
    private const val MAX_SIDE = 100_000

    /** Decoding takes time in proportion to the pixels, even when sampled. A 600 dpi A3 scan has 70 MP. */
    private const val MAX_IMAGE_PIXELS = 200_000_000L

    fun isAllowed(width: Int, height: Int): Boolean =
        width in 1..MAX_SIDE && height in 1..MAX_SIDE && width.toLong() * height <= MAX_IMAGE_PIXELS

    /**
     * Power of two for BitmapFactory: the largest that still gives at least [targetWidth] x
     * [targetHeight] (the rest of the reduction is done by the canvas filter), or more when even
     * that would not fit in [MAX_DECODED_PIXELS].
     */
    fun sampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) sample *= 2
        while ((width / sample).toLong() * (height / sample) > MAX_DECODED_PIXELS) sample *= 2
        return sample
    }

    /**
     * Pixels of the [image] under [region] of the page scaled to [pageWidth] x [pageHeight], with one
     * more on each side so the filter has neighbors at the edges.
     */
    fun sourceRegion(image: PageSize, pageWidth: Int, pageHeight: Int, region: PageRegion): PageRegion {
        val scaleX = image.width / pageWidth.toDouble()
        val scaleY = image.height / pageHeight.toDouble()
        val left = (floor(region.left * scaleX).toInt() - 1).coerceIn(0, image.width - 1)
        val top = (floor(region.top * scaleY).toInt() - 1).coerceIn(0, image.height - 1)
        val right = (ceil((region.left + region.width) * scaleX).toInt() + 1).coerceIn(left + 1, image.width)
        val bottom = (ceil((region.top + region.height) * scaleY).toInt() + 1).coerceIn(top + 1, image.height)
        return PageRegion(left, top, right - left, bottom - top)
    }
}
