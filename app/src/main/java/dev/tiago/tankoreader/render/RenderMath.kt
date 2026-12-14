package dev.tiago.tankoreader.render

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pixel size of a bitmap or viewport. */
data class PixelSize(val width: Int, val height: Int)

/** A zoomed page's visible part: the [region] to render and where its top-left lands on screen. */
data class ZoomTile(
    val pageSize: PixelSize,
    val region: PageRegion,
    val screenLeft: Float,
    val screenTop: Float,
)

object RenderMath {

    /** Pages to keep in memory around [current]: [behind] before and [ahead] after, clamped to the document. */
    fun preloadWindow(current: Int, pageCount: Int, ahead: Int = 2, behind: Int = 1): IntRange {
        if (pageCount <= 0) return IntRange.EMPTY
        val page = current.coerceIn(0, pageCount - 1)
        return max(0, page - behind)..min(pageCount - 1, page + ahead)
    }

    /** Render order inside the window: the current page first, then forward pages, then the ones behind. */
    fun loadOrder(current: Int, pageCount: Int, ahead: Int = 2, behind: Int = 1): List<Int> {
        val window = preloadWindow(current, pageCount, ahead, behind)
        if (window.isEmpty()) return emptyList()
        val page = current.coerceIn(window)
        val forward = (page..window.last).toList()
        val backward = (page - 1 downTo window.first).toList()
        return forward + backward
    }

    /** Largest size with the page's aspect ratio that fits inside [maxWidth] x [maxHeight] ("Página inteira"). */
    fun fitInside(page: PageSize, maxWidth: Int, maxHeight: Int): PixelSize {
        if (page.width <= 0 || page.height <= 0 || maxWidth <= 0 || maxHeight <= 0) return PixelSize(1, 1)
        val scale = min(maxWidth / page.width.toFloat(), maxHeight / page.height.toFloat())
        return PixelSize(
            width = (page.width * scale).roundToInt().coerceIn(1, maxWidth),
            height = (page.height * scale).roundToInt().coerceIn(1, maxHeight),
        )
    }

    /**
     * Visible part of a page drawn centered in [viewport] at [displayed] size and then transformed
     * by a scale around the viewport center plus a translation ([offsetX], [offsetY]).
     * Returns null when nothing of the page is on screen.
     */
    fun zoomTile(
        viewport: PixelSize,
        displayed: PixelSize,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
    ): ZoomTile? {
        if (scale <= 0f) return null
        val cx = viewport.width / 2f
        val cy = viewport.height / 2f
        val imgLeft = (viewport.width - displayed.width) / 2f
        val imgTop = (viewport.height - displayed.height) / 2f

        // Screen -> content coordinates (inverse of the layer transform).
        fun contentX(screenX: Float) = cx + (screenX - cx - offsetX) / scale
        fun contentY(screenY: Float) = cy + (screenY - cy - offsetY) / scale

        val x0 = max(imgLeft, contentX(0f))
        val x1 = min(imgLeft + displayed.width, contentX(viewport.width.toFloat()))
        val y0 = max(imgTop, contentY(0f))
        val y1 = min(imgTop + displayed.height, contentY(viewport.height.toFloat()))
        if (x1 <= x0 || y1 <= y0) return null

        val scaledW = (displayed.width * scale).roundToInt()
        val scaledH = (displayed.height * scale).roundToInt()
        val left = floor((x0 - imgLeft) * scale).toInt().coerceIn(0, scaledW - 1)
        val top = floor((y0 - imgTop) * scale).toInt().coerceIn(0, scaledH - 1)
        val right = ceil((x1 - imgLeft) * scale).toInt().coerceIn(left + 1, scaledW)
        val bottom = ceil((y1 - imgTop) * scale).toInt().coerceIn(top + 1, scaledH)

        val pageOriginX = cx + (imgLeft - cx) * scale + offsetX
        val pageOriginY = cy + (imgTop - cy) * scale + offsetY
        return ZoomTile(
            pageSize = PixelSize(scaledW, scaledH),
            region = PageRegion(left, top, right - left, bottom - top),
            screenLeft = pageOriginX + left,
            screenTop = pageOriginY + top,
        )
    }

    /**
     * Max translation on one axis for content of [contentLength] px centered in [viewportLength] px
     * and scaled by [scale] around the center: the content edge never moves past the viewport edge.
     */
    fun maxOffset(contentLength: Int, viewportLength: Int, scale: Float): Float =
        max(0f, (contentLength * scale - viewportLength) / 2f)
}

/** Running render-time statistics shown on the debug screen. */
class RenderStats {
    var count: Int = 0
        private set
    private var totalMs: Double = 0.0
    var lastMs: Double = 0.0
        private set
    var maxMs: Double = 0.0
        private set

    val averageMs: Double get() = if (count == 0) 0.0 else totalMs / count

    fun record(ms: Double) {
        count++
        totalMs += ms
        lastMs = ms
        if (ms > maxMs) maxMs = ms
    }

    fun reset() {
        count = 0
        totalMs = 0.0
        lastMs = 0.0
        maxMs = 0.0
    }
}
