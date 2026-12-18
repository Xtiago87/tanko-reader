package dev.tiago.tankoreader.ui.reader

import android.graphics.Bitmap
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderMath
import dev.tiago.tankoreader.render.ZoomTile
import kotlin.math.abs

/**
 * Where the zoomed vertical strip (webtoon mode) stands: the zoom of the whole list, its offsets in
 * pixels (sideways, and up/down at the ends of the list, see [StripZoom.panY]) and the list scroll.
 * A sharp render is valid only for the view it was made for.
 */
data class StripView(
    val scale: Float,
    val offsetX: Float,
    val firstIndex: Int,
    val firstOffset: Int,
    val offsetY: Float = 0f,
)

/** A page of the strip on screen: its index, its top in list pixels (may be negative) and its laid-out height. */
data class StripItem(val page: Int, val top: Int, val height: Int)

/** Sharp render of the visible part of one page of the strip. */
class StripTile(val page: Int, val tile: ZoomTile, val bitmap: Bitmap)

/** Sharp render of everything on screen for [view] (one tile per visible page). */
class StripOverlay(val view: StripView, val tiles: List<StripTile>)

object StripZoom {

    /**
     * The visible region of [item] when the strip is zoomed by [scale] around the viewport center and
     * moved sideways by [offsetX]; null when the page is off screen.
     *
     * [stripOffsetY] is the up/down offset of the zoomed layer ([panY]).
     * Every page fills the width, so it maps onto [RenderMath.zoomTile]'s centered page: the same page
     * centered in the viewport and moved down by how far its center is from the viewport's, zoomed.
     */
    fun tile(viewport: PixelSize, item: StripItem, scale: Float, offsetX: Float, stripOffsetY: Float = 0f): ZoomTile? {
        if (item.height <= 0 || viewport.width <= 0 || viewport.height <= 0) return null
        val offsetY = (item.top + item.height / 2f - viewport.height / 2f) * scale + stripOffsetY
        return RenderMath.zoomTile(
            viewport = viewport,
            displayed = PixelSize(viewport.width, item.height),
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY,
        )
    }

    /** How far the zoomed layer can move from centered on an axis of [size] pixels at [scale]. */
    fun maxOffset(size: Int, scale: Float): Float = ((size * scale - size) / 2f).coerceAtLeast(0f)

    /**
     * Up/down offsets of the layer zoomed by [scale] that keep the screen on the pages. [contentBottom]
     * is the bottom of the last item of the list (list pixels) when it is laid out, else null.
     *
     * Zoomed, the list ends with the last page (the "Próximo" card shows only at 1x), so the list's
     * own end and [maxOffset] already stop at its bottom. A list shorter than the screen (a short
     * chapter) leaves empty rows under it: the offset is limited so the screen ends at [contentBottom].
     * A page shorter than the zoomed screen cannot fill it: the screen then starts at its top.
     */
    fun offsetRange(viewportHeight: Int, scale: Float, contentBottom: Float?): ClosedFloatingPointRange<Float> {
        val max = maxOffset(viewportHeight, scale)
        if (contentBottom == null || contentBottom >= viewportHeight) return -max..max
        val center = viewportHeight / 2f
        // The bottom row on screen is center + (center - offset) / scale.
        val lowest = (center - scale * (contentBottom - center)).coerceIn(-max, max)
        return lowest..max
    }

    /**
     * Applies a vertical finger move [dy] (screen pixels, down = positive) to the strip zoomed by
     * [scale] and returns the new up/down offset of the zoomed layer.
     *
     * The strip is zoomed around the middle of the screen, so with the list at its top (or bottom)
     * the first rows (or last ones) of the list would sit above (or below) the screen: at 2.5x, 30%
     * of a screen. The layer offset gives them back. The move goes first to bringing the layer back
     * to centered, then to the list ([scrollBy] takes list pixels, forward = positive, and returns
     * what it consumed, like `dispatchRawDelta`); what the list cannot take at its ends moves the
     * layer, up to the edge of the content.
     */
    fun panY(offsetY: Float, dy: Float, scale: Float, viewportHeight: Int, scrollBy: (Float) -> Float): Float {
        val max = maxOffset(viewportHeight, scale)
        var offset = offsetY.coerceIn(-max, max)
        var rest = dy
        if (offset * rest < 0f) {
            val step = if (abs(rest) < abs(offset)) rest else -offset
            offset += step
            rest -= step
        }
        if (rest != 0f && scale > 0f) {
            val consumed = scrollBy(-rest / scale)
            rest += consumed * scale
        }
        return (offset + rest).coerceIn(-max, max)
    }
}
