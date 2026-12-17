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
 */
internal object StripPosition {

    /** The list is scrolled to its end: its last item is on screen with its bottom edge visible. */
    fun atEnd(items: List<StripSlot>, totalCount: Int, viewportHeight: Int): Boolean {
        val last = items.lastOrNull() ?: return false
        return last.index == totalCount - 1 && last.top + last.size <= viewportHeight
    }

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
