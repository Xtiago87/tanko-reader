package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.domain.reader.ChapterNavigation

/**
 * The page the reader is on and when it is saved (AGENTS.md §5): every page change, and the end
 * of the chapter even when the page does not change. That is the case of a one-page PDF, which
 * opens on its last page: it is finished when its page is shown, or when the reader moves on to
 * the "Próximo" card (pager item [pageCount]), even if the page could not be rendered.
 * Main thread only.
 */
internal class PageTracker(
    private val pageCount: Int,
    start: Int,
    private val saver: ProgressSaver,
) {
    var page: Int = start
        private set

    /** Pager item [index] is the visible one; returns true when the page changed. */
    fun onItem(index: Int): Boolean {
        val newPage = ChapterNavigation.progressPage(index, pageCount)
        val changed = newPage != page
        page = newPage
        if (changed || index >= pageCount) saver.onPage(newPage)
        return changed
    }

    /** [shownPage] is on screen (rendered): the last page shown finishes the chapter. */
    fun onShown(shownPage: Int) {
        if (shownPage == page && page == pageCount - 1) saver.onPage(page)
    }
}
