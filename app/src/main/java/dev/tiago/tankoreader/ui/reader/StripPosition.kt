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

    /** Rows of the "Próximo" card (the item after the pages) that are on screen at 1x; 0 when it is off screen. */
    fun cardRowsShown(items: List<StripSlot>, pageCount: Int, viewportHeight: Int): Int {
        val card = items.firstOrNull { it.index == pageCount } ?: return 0
        return (viewportHeight - card.top).coerceIn(0, card.size)
    }

    /**
     * Top of the card's text, in the card, with [shown] rows of the card on screen: in the middle of
     * them, so a strip that stops halfway never leaves a black area without text (issue #60). When
     * they are too few for the text it stays [minTop] below the page and comes in with the card.
     */
    fun cardTextTop(shown: Int, textHeight: Int, minTop: Int): Int = ((shown - textHeight) / 2).coerceAtLeast(minTop)
}
