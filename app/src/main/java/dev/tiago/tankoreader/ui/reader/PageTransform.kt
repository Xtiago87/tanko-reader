package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Zoom and pan of one page, kept in page-relative terms so it survives rotation and process death
 * (issue #14, item 3): [scale] multiplies the fit size and ([centerX], [centerY]) is the point of
 * the page at the viewport center, as a fraction of the page (0.5, 0.5 = centered).
 *
 * The page is drawn centered in the viewport at its fit size and then scaled around the viewport
 * center and translated (same model as [dev.tiago.tankoreader.render.RenderMath.zoomTile]).
 */
data class PageTransform(
    val scale: Float = 1f,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
) {
    val isZoomed: Boolean get() = scale > ZOOM_EPSILON

    /** Translation in pixels for a page laid out at [base] (centered in the viewport). */
    fun offsetX(base: PixelSize): Float = (0.5f - centerX) * base.width * scale
    fun offsetY(base: PixelSize): Float = (0.5f - centerY) * base.height * scale

    /** Moves the page by ([dx], [dy]) screen pixels (finger movement), clamped to the page edges. */
    fun panBy(dx: Float, dy: Float, base: PixelSize, viewport: PixelSize): PageTransform = copy(
        centerX = if (base.width > 0) centerX - dx / (base.width * scale) else centerX,
        centerY = if (base.height > 0) centerY - dy / (base.height * scale) else centerY,
    ).clamped(base, viewport)

    /**
     * Zooms to [newScale] (clamped to 1..[MAX_SCALE]) keeping the page point under ([focusX],
     * [focusY]) (screen pixels) in place: pinch centroid or double-tap position.
     */
    fun zoomAround(newScale: Float, focusX: Float, focusY: Float, base: PixelSize, viewport: PixelSize): PageTransform {
        val target = newScale.coerceIn(1f, MAX_SCALE)
        if (base.width <= 0 || base.height <= 0) return copy(scale = target)
        val dx = focusX - viewport.width / 2f
        val dy = focusY - viewport.height / 2f
        val pointX = centerX + dx / (base.width * scale)
        val pointY = centerY + dy / (base.height * scale)
        return PageTransform(
            scale = target,
            centerX = pointX - dx / (base.width * target),
            centerY = pointY - dy / (base.height * target),
        ).clamped(base, viewport)
    }

    /**
     * Double-tap at ([x], [y]) on a page laid out at [base] (its current fit size): back to where the
     * page opens when zoomed, else [DOUBLE_TAP_SCALE] around the tap.
     */
    fun doubleTap(x: Float, y: Float, base: PixelSize, viewport: PixelSize, rtl: Boolean): PageTransform =
        if (isZoomed) initial(base, viewport, rtl) else zoomAround(DOUBLE_TAP_SCALE, x, y, base, viewport)

    /** Keeps the page covering the viewport on each axis where it is larger; centers it where it is smaller. */
    fun clamped(base: PixelSize, viewport: PixelSize): PageTransform = copy(
        scale = scale.coerceIn(1f, MAX_SCALE),
        centerX = clampAxis(centerX, base.width, viewport.width, scale.coerceIn(1f, MAX_SCALE)),
        centerY = clampAxis(centerY, base.height, viewport.height, scale.coerceIn(1f, MAX_SCALE)),
    )

    /** Whether a finger moving by [dx] / [dy] can still move the page on that axis (not at its edge yet). */
    fun canPanX(dx: Float, base: PixelSize, viewport: PixelSize): Boolean =
        canPan(centerX, dx, base.width, viewport.width)

    fun canPanY(dy: Float, base: PixelSize, viewport: PixelSize): Boolean =
        canPan(centerY, dy, base.height, viewport.height)

    private fun canPan(center: Float, delta: Float, base: Int, viewport: Int): Boolean {
        if (delta == 0f || base <= 0) return false
        val (low, high) = range(base, viewport, scale)
        // Finger to the right/down moves the page that way, showing more of its left/top side.
        return if (delta > 0) center > low + EDGE_EPSILON else center < high - EDGE_EPSILON
    }

    companion object {
        const val MAX_SCALE = 5f
        const val DOUBLE_TAP_SCALE = 2.5f
        private const val ZOOM_EPSILON = 1.01f
        private const val EDGE_EPSILON = 0.001f

        /**
         * Where a page opens: top edge when taller than the screen ("Largura"); left edge in LTR and
         * right edge in RTL when wider ("Altura"), so reading starts where the panels start.
         */
        fun initial(base: PixelSize, viewport: PixelSize, rtl: Boolean): PageTransform =
            PageTransform(centerX = if (rtl) 1f else 0f, centerY = 0f).clamped(base, viewport)

        private fun range(base: Int, viewport: Int, scale: Float): Pair<Float, Float> {
            val visible = viewport / (base * scale)
            if (visible >= 1f) return 0.5f to 0.5f
            return visible / 2f to 1f - visible / 2f
        }

        private fun clampAxis(center: Float, base: Int, viewport: Int, scale: Float): Float {
            if (base <= 0) return 0.5f
            val (low, high) = range(base, viewport, scale)
            return center.coerceIn(low, high)
        }
    }
}

/** Size a page is laid out at for the fit mode (the zoom is applied on top of it). */
object PageLayout {

    /** Fit size in pixels of a page of [page] points in [viewport], for paged reading. */
    fun fitSize(page: PageSize, viewport: PixelSize, fit: FitMode): PixelSize {
        if (page.width <= 0 || page.height <= 0 || viewport.width <= 0 || viewport.height <= 0) return PixelSize(1, 1)
        val scaleX = viewport.width / page.width.toFloat()
        val scaleY = viewport.height / page.height.toFloat()
        val scale = when (fit) {
            FitMode.PAGE -> min(scaleX, scaleY)
            FitMode.WIDTH -> scaleX
            FitMode.HEIGHT -> scaleY
        }
        return PixelSize(
            width = (page.width * scale).roundToInt().coerceAtLeast(1),
            height = (page.height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /** Vertical (webtoon) mode: every page fills the width. */
    fun verticalSize(page: PageSize, viewportWidth: Int): PixelSize =
        fitSize(page, PixelSize(viewportWidth, Int.MAX_VALUE / 4), FitMode.WIDTH)

    /**
     * Bitmap size to render a page laid out at [layout]: the real pixel size, shrunk (same aspect)
     * when it would exceed [maxPixels], e.g. a very long strip in "Largura". The zoom re-render
     * brings the detail back where the user looks.
     */
    fun renderSize(layout: PixelSize, maxPixels: Long): PixelSize {
        val pixels = layout.width.toLong() * layout.height
        if (pixels <= maxPixels || pixels <= 0) return layout
        val factor = kotlin.math.sqrt(maxPixels.toDouble() / pixels)
        return PixelSize(
            width = max(1, (layout.width * factor).toInt()),
            height = max(1, (layout.height * factor).toInt()),
        )
    }

    /** Whether two sizes differ by more than rounding (avoids re-rendering on a 1 px jitter). */
    fun differs(a: PixelSize, b: PixelSize): Boolean = abs(a.width - b.width) > 1 || abs(a.height - b.height) > 1
}
