package dev.tiago.tankoreader.ui.debug

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pages kept rendered around the current one (AGENTS.md §5: at least 2 ahead and 1 behind). */
const val PAGES_AHEAD = 2
const val PAGES_BEHIND = 1

/**
 * Pages that must stay rendered while [current] is on screen, in priority order: the current page
 * first, then the pages ahead (reading direction), then the ones behind.
 */
fun prefetchOrder(current: Int, pageCount: Int, ahead: Int = PAGES_AHEAD, behind: Int = PAGES_BEHIND): List<Int> {
    if (pageCount <= 0) return emptyList()
    val page = current.coerceIn(0, pageCount - 1)
    val forward = (1..ahead).map { page + it }
    val backward = (1..behind).map { page - it }
    return (listOf(page) + forward + backward).filter { it in 0 until pageCount }
}

/** Integer pixel rectangle (plain Kotlin so the math stays unit-testable on the JVM). */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Integer pixel size of a bitmap. */
data class PixelSize(val width: Int, val height: Int) {
    val pixels: Long get() = width.toLong() * height
}

/**
 * Largest size with the page's aspect ratio that fits inside [boxWidth] x [boxHeight] ("Página
 * inteira"). Never returns zero, so it is always a valid bitmap size.
 */
fun fitInside(pageWidth: Float, pageHeight: Float, boxWidth: Int, boxHeight: Int): PixelSize {
    require(pageWidth > 0f && pageHeight > 0f) { "Invalid page size" }
    require(boxWidth > 0 && boxHeight > 0) { "Invalid box size" }
    val scale = min(boxWidth / pageWidth, boxHeight / pageHeight)
    return PixelSize(
        width = max(1, (pageWidth * scale).roundToInt()),
        height = max(1, (pageHeight * scale).roundToInt()),
    )
}

/**
 * Zoom/pan transform of one page: the fitted page is scaled by [scale] around the viewport centre
 * and then moved by ([offsetX], [offsetY]) pixels.
 */
data class PageTransform(val scale: Float = 1f, val offsetX: Float = 0f, val offsetY: Float = 0f) {
    val isZoomed: Boolean get() = scale > 1.01f
}

const val MIN_SCALE = 1f
const val MAX_SCALE = 5f
const val DOUBLE_TAP_SCALE = 2.5f

/**
 * Applies a pinch ([zoom] factor around [focusX],[focusY]) plus a pan, keeping the point under the
 * fingers fixed, then clamps so the page never leaves an empty gap inside the viewport.
 */
fun PageTransform.transformed(
    zoom: Float,
    panX: Float,
    panY: Float,
    focusX: Float,
    focusY: Float,
    viewport: PixelSize,
    fitted: PixelSize,
): PageTransform {
    val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
    val ratio = newScale / scale
    // Focus relative to the viewport centre.
    val fx = focusX - viewport.width / 2f
    val fy = focusY - viewport.height / 2f
    val newOffsetX = fx - ratio * (fx - offsetX) + panX
    val newOffsetY = fy - ratio * (fy - offsetY) + panY
    return PageTransform(newScale, newOffsetX, newOffsetY).clamped(viewport, fitted)
}

/** Keeps the scaled page covering the viewport on each axis where it is larger than it. */
fun PageTransform.clamped(viewport: PixelSize, fitted: PixelSize): PageTransform {
    val maxX = max(0f, (fitted.width * scale - viewport.width) / 2f)
    val maxY = max(0f, (fitted.height * scale - viewport.height) / 2f)
    return copy(offsetX = offsetX.coerceIn(-maxX, maxX), offsetY = offsetY.coerceIn(-maxY, maxY))
}

/** Double tap: zooms in on the tapped point, or back to fit when already zoomed. */
fun PageTransform.doubleTapped(tapX: Float, tapY: Float, viewport: PixelSize, fitted: PixelSize): PageTransform =
    if (isZoomed) {
        PageTransform()
    } else {
        transformed(DOUBLE_TAP_SCALE / scale, 0f, 0f, tapX, tapY, viewport, fitted)
    }

/**
 * Part of the zoomed page that is visible in the viewport, in the coordinates of the page scaled
 * to `fitted * scale` pixels. Null when nothing is visible. This is the region re-rendered in high
 * resolution after a zoom.
 */
fun visiblePageRegion(transform: PageTransform, viewport: PixelSize, fitted: PixelSize): PixelRect? {
    val pageWidth = fitted.width * transform.scale
    val pageHeight = fitted.height * transform.scale
    val pageLeft = (viewport.width - pageWidth) / 2f + transform.offsetX
    val pageTop = (viewport.height - pageHeight) / 2f + transform.offsetY
    val left = max(0f, -pageLeft)
    val top = max(0f, -pageTop)
    val right = min(pageWidth, viewport.width - pageLeft)
    val bottom = min(pageHeight, viewport.height - pageTop)
    if (right - left < 1f || bottom - top < 1f) return null
    return PixelRect(left.toInt(), top.toInt(), right.roundToInt(), bottom.roundToInt())
}
