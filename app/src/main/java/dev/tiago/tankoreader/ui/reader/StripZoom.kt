package dev.tiago.tankoreader.ui.reader

import android.graphics.Bitmap
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderMath
import dev.tiago.tankoreader.render.ZoomTile

/**
 * Where the zoomed vertical strip (webtoon mode) stands: the zoom of the whole list, its sideways
 * offset in pixels and the list scroll. A sharp render is valid only for the view it was made for.
 */
data class StripView(val scale: Float, val offsetX: Float, val firstIndex: Int, val firstOffset: Int)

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
     * Every page fills the width, so it maps onto [RenderMath.zoomTile]'s centered page: the same page
     * centered in the viewport and moved down by how far its center is from the viewport's, zoomed.
     */
    fun tile(viewport: PixelSize, item: StripItem, scale: Float, offsetX: Float): ZoomTile? {
        if (item.height <= 0 || viewport.width <= 0 || viewport.height <= 0) return null
        val offsetY = (item.top + item.height / 2f - viewport.height / 2f) * scale
        return RenderMath.zoomTile(
            viewport = viewport,
            displayed = PixelSize(viewport.width, item.height),
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY,
        )
    }
}
