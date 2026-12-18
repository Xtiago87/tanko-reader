package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.render.RenderMath

/**
 * Pages the loader keeps rendered: the pre-load window around the focus page (2 ahead, 1 behind,
 * AGENTS.md §5) plus every page on screen. In vertical mode several short pages can be on screen at
 * once and the current one may be the last of them (end of the list): without [visible] the first
 * ones would fall out of the window and stay blank.
 *
 * The focus is where the reader is going, not where it was: during a page-turn animation it is the
 * page the animation settles on, so quick taps render ahead of the pass instead of behind it.
 */
internal object PageWindow {

    /**
     * Pages to keep: the pre-load window and the [visible] pages (clamped to the document). [shown]
     * pages (paged mode: the ones the pager draws mid-animation) keep a bitmap they already have,
     * but are never rendered for that alone: they are being skipped.
     */
    fun keep(
        current: Int,
        pageCount: Int,
        ahead: Int,
        behind: Int,
        visible: IntRange,
        shown: IntRange = IntRange.EMPTY,
    ): Set<Int> {
        if (pageCount <= 0) return emptySet()
        return RenderMath.preloadWindow(current, pageCount, ahead, behind).toSet() +
            clamp(visible, pageCount) + clamp(shown, pageCount)
    }

    private fun clamp(pages: IntRange, pageCount: Int): IntRange =
        pages.first.coerceAtLeast(0)..pages.last.coerceAtMost(pageCount - 1)

    /** Render order: the pages on screen first (nearest to [current] first), then the rest of the pre-load window. */
    fun loadOrder(current: Int, pageCount: Int, ahead: Int, behind: Int, visible: IntRange): List<Int> {
        val preload = RenderMath.loadOrder(current, pageCount, ahead, behind)
        val onScreen = keep(current, pageCount, 0, 0, visible).sortedBy { kotlin.math.abs(it - current) }
        return (onScreen + preload).distinct()
    }
}
