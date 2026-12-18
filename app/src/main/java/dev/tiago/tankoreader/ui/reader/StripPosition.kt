package dev.tiago.tankoreader.ui.reader

/** An item of the vertical strip as laid out: its index (pages, then the "Próximo" card), top and height in list pixels. */
internal data class StripSlot(val index: Int, val top: Int, val size: Int)

/**
 * Where the reader is in the vertical strip (webtoon mode). The middle of the screen gives the
 * current page while reading, but the ends of the list need their own rules: a short last page
 * (a landscape page, 1080 × 600 on a 1080 × 2400 screen) may never reach the middle, and the card
 * after it may already be in the middle when the chapter opens. So:
 * - at the end of the list, the last page on screen is the current one (it counts as read);
 * - the "Próximo" card counts only once the user has scrolled the list to its very end.
 *
 * Zoomed ([scale], with the layer offset [offsetY] of [StripZoom.panY]), the screen shows only part
 * of the laid-out list: the end counts when the bottom of the last item is really on screen.
 */
internal object StripPosition {

    /** The list is scrolled to its end: its last item is on screen with its bottom edge visible (zoom applied). */
    fun atEnd(items: List<StripSlot>, totalCount: Int, viewportHeight: Int, scale: Float = 1f, offsetY: Float = 0f): Boolean {
        val last = items.lastOrNull() ?: return false
        val shown = shownRows(viewportHeight, scale, offsetY)
        return last.index == totalCount - 1 && last.top + last.size <= shown.endInclusive + EDGE_PX
    }

    /** List rows on screen when the list is zoomed by [scale] around the middle and moved by [offsetY] (screen pixels). */
    fun shownRows(viewportHeight: Int, scale: Float = 1f, offsetY: Float = 0f): ClosedFloatingPointRange<Float> {
        val center = viewportHeight / 2f
        val s = scale.coerceAtLeast(1f)
        return (center - (center + offsetY) / s)..(center + (center - offsetY) / s)
    }

    /**
     * Share of the screen (0 to 1) the "Próximo" card ([pageCount] in [items]) fills, zoom applied.
     * The card is black until it counts as reached, so this is the black left under the last page.
     */
    fun cardShare(items: List<StripSlot>, pageCount: Int, viewportHeight: Int, scale: Float = 1f, offsetY: Float = 0f): Float {
        val card = items.firstOrNull { it.index == pageCount } ?: return 0f
        val shown = shownRows(viewportHeight, scale, offsetY)
        val span = shown.endInclusive - shown.start
        if (span <= 0f) return 0f
        val covered = minOf(shown.endInclusive, (card.top + card.size).toFloat()) - maxOf(shown.start, card.top.toFloat())
        return (covered / span).coerceIn(0f, 1f)
    }

    /** List pixels to scroll back so the card ([pageCount] in [items]) leaves the screen, zoom applied (0 when off screen). */
    fun scrollBackOffCard(items: List<StripSlot>, pageCount: Int, viewportHeight: Int, scale: Float = 1f, offsetY: Float = 0f): Float {
        val card = items.firstOrNull { it.index == pageCount } ?: return 0f
        return (shownRows(viewportHeight, scale, offsetY).endInclusive - card.top).coerceAtLeast(0f)
    }

    /** Rounding of the layer transform (a fraction of a pixel) must not hide the end of the list. */
    private const val EDGE_PX = 1f

    /**
     * Item to report as current: the page crossing [centerRow] (list pixels); at the end of the list
     * the last page on screen, or the card ([pageCount]) when it fills the screen. Away from the end
     * the card is never reported, even when it crosses the middle.
     */
    fun current(items: List<StripSlot>, pageCount: Int, atEnd: Boolean, centerRow: Float): Int? {
        if (items.isEmpty() || pageCount <= 0) return null
        val pagesShown = items.filter { it.index < pageCount }
        if (atEnd) return pagesShown.maxOfOrNull { it.index } ?: pageCount
        val center = items.firstOrNull { it.top <= centerRow && it.top + it.size > centerRow } ?: items.last()
        return center.index.coerceAtMost(pageCount - 1)
    }

    /** The reader is on the "Próximo" card: the user scrolled ([userScrolled]) to the end of the list, where the card is. */
    fun onCard(items: List<StripSlot>, pageCount: Int, hasNext: Boolean, atEnd: Boolean, userScrolled: Boolean): Boolean =
        hasNext && userScrolled && atEnd && items.any { it.index == pageCount }
}
