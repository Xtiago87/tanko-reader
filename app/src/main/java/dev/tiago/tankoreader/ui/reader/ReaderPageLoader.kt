package dev.tiago.tankoreader.ui.reader

import android.graphics.Bitmap
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderMath
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.ZoomTile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/** A rendered page. [bitmap] is drawn at [layout] (pixels); it can be smaller when the page is huge. */
class PageImage(val bitmap: Bitmap, val layout: PixelSize)

/** Sharp render of the visible part of a zoomed page, valid only for the [transform] it was made for. */
class ZoomOverlay(val page: Int, val transform: PageTransform, val tile: ZoomTile, val bitmap: Bitmap)

/** How pages are laid out: the reader area in pixels, the fit mode and paged or vertical reading. */
data class PageSpec(val viewport: PixelSize, val fit: FitMode, val vertical: Boolean)

/**
 * Keeps the pages around the focus page rendered at the screen's real pixel size: 2 ahead and
 * 1 behind (AGENTS.md §5), dropping bitmaps that leave the window. The focus is the settled page,
 * or the page a running page-turn animation goes to ([setTargetPage]): quick taps render where the
 * reader is heading, and a render of a page that was skipped is cancelled. Re-renders the visible region
 * at full resolution when a page is zoomed. A page that fails shows an error instead of crashing;
 * running out of memory shrinks the window and tries again (issue #14, item 2).
 *
 * Bitmaps live here, not in the UI state, so a render never recomposes the pager (PR #32).
 * Must be used from the main thread; renders run on the document's own render thread.
 */
class ReaderPageLoader(private val scope: CoroutineScope) {

    private val _pages = MutableStateFlow<Map<Int, PageImage>>(emptyMap())
    val pages: StateFlow<Map<Int, PageImage>> = _pages.asStateFlow()

    private val _failed = MutableStateFlow<Set<Int>>(emptySet())
    val failed: StateFlow<Set<Int>> = _failed.asStateFlow()

    /** Intrinsic page sizes learned so far (vertical mode lays pages out before they render). */
    private val _sizes = MutableStateFlow<Map<Int, PageSize>>(emptyMap())
    val sizes: StateFlow<Map<Int, PageSize>> = _sizes.asStateFlow()

    private val _overlay = MutableStateFlow<ZoomOverlay?>(null)
    val overlay: StateFlow<ZoomOverlay?> = _overlay.asStateFlow()

    /** Vertical mode: sharp render of what is on screen of the zoomed strip. */
    private val _stripOverlay = MutableStateFlow<StripOverlay?>(null)
    val stripOverlay: StateFlow<StripOverlay?> = _stripOverlay.asStateFlow()

    private var document: RenderedDocument? = null
    private var spec: PageSpec? = null
    /** Center of the pre-load window: the settled page, or where the running animation goes. */
    private var focus = 0

    /** Pages on screen besides [focus] (vertical mode can show several), always kept rendered. */
    private var visible: IntRange = IntRange.EMPTY

    /** Paged mode: pages the pager draws mid-animation. Kept if already rendered, never rendered for this. */
    private var shown: IntRange = IntRange.EMPTY
    private var ahead = AHEAD
    private var behind = BEHIND
    private val cache = mutableMapOf<Int, PageImage>()
    private val failedPages = mutableSetOf<Int>()
    private val outOfMemory = mutableSetOf<Int>()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var zoomJob: Job? = null
    private var stripJob: Job? = null
    private var worker: Job? = null

    /** The render in progress and its page: cancelled when the page leaves the window (skipped). */
    private var renderJob: Job? = null
    private var rendering: Int? = null

    /** Takes ownership of [doc] (closed by [close]) and starts rendering around [startPage]. */
    fun attach(doc: RenderedDocument, startPage: Int) {
        document?.close()
        document = doc
        focus = startPage
        worker = worker ?: scope.launch {
            for (signal in wake) {
                while (isActive) {
                    val (page, target) = nextMissing() ?: break
                    rendering = page
                    val job = scope.launch { render(page, target) }
                    renderJob = job
                    job.join()
                    rendering = null
                    renderJob = null
                }
            }
        }
        scope.launch {
            // The first page's size lets vertical mode lay out the pages not measured yet.
            runCatching { recordSize(0, doc.pageSize(0)) }
        }
        wake.trySend(Unit)
    }

    fun setSpec(newSpec: PageSpec) {
        if (newSpec.viewport.width <= 0 || newSpec.viewport.height <= 0 || newSpec == spec) return
        spec = newSpec
        // Every page must be laid out again; the old bitmaps are dropped (the GC frees them).
        cache.clear()
        failedPages.clear()
        outOfMemory.clear()
        _failed.value = emptySet()
        clearOverlay()
        clearStrip()
        publish()
        // A render for the old layout would be thrown away when it ends.
        renderJob?.cancel()
        wake.trySend(Unit)
    }

    /** The page the reader settled on. */
    fun setCurrentPage(page: Int) = setTargetPage(page)

    /**
     * The page the reader is going to: a page-turn animation's target while it runs (quick taps move
     * it several pages ahead of what is on screen), then the settled page.
     */
    fun setTargetPage(page: Int) {
        if (page == focus) return
        focus = page
        if (_overlay.value?.page != page) clearOverlay()
        windowChanged()
    }

    /** Vertical mode: the pages on screen; they stay rendered even when [focus] is the last of them. */
    fun setVisiblePages(pages: IntRange) {
        if (pages == visible) return
        visible = pages
        windowChanged()
    }

    /** Paged mode: the pages the pager is drawing (during an animation, the ones it passes over). */
    fun setShownPages(pages: IntRange) {
        if (pages == shown) return
        shown = pages
        windowChanged()
    }

    /** Drops the bitmaps and the render that left the window, then renders what is missing. */
    private fun windowChanged() {
        val doc = document ?: return
        val window = PageWindow.keep(focus, doc.pageCount, ahead, behind, visible, shown)
        if (cache.keys.retainAll { it in window }) publish()
        // A page passed over by quick taps (even one the pager still draws): its render would hold
        // the render thread while the target waits.
        if (rendering?.let { !wanted(doc, it) } == true) renderJob?.cancel()
        wake.trySend(Unit)
    }

    /** Pages worth rendering: the pre-load window around [focus] and the [visible] pages. */
    private fun wanted(doc: RenderedDocument, page: Int): Boolean =
        page in PageWindow.keep(focus, doc.pageCount, ahead, behind, visible)

    /** A page failed to show: clear its error and try again (e.g. after memory was freed). */
    fun retry(page: Int) {
        if (failedPages.remove(page)) {
            _failed.value = failedPages.toSet()
            wake.trySend(Unit)
        }
    }

    /**
     * Zoom on [page] settled at [transform]: renders the visible region at screen resolution, so the
     * page stays sharp (AGENTS.md §5). A new call cancels the previous one.
     */
    fun onZoomSettled(page: Int, transform: PageTransform) {
        zoomJob?.cancel()
        // The overlay of another zoom (e.g. before a double-tap) is no longer drawn: release it now.
        if (_overlay.value?.let { it.page != page || it.transform != transform } == true) _overlay.value = null
        val doc = document
        val currentSpec = spec
        val image = cache[page]
        if (!transform.isZoomed || doc == null || currentSpec == null || currentSpec.vertical || image == null) {
            clearOverlay()
            return
        }
        val layout = image.layout
        val tile = RenderMath.zoomTile(
            viewport = currentSpec.viewport,
            displayed = layout,
            scale = transform.scale,
            offsetX = transform.offsetX(layout),
            offsetY = transform.offsetY(layout),
        ) ?: return clearOverlay()
        zoomJob = scope.launch {
            delay(ZOOM_DEBOUNCE_MS)
            val bitmap = try {
                doc.renderRegion(page, tile.pageSize.width, tile.pageSize.height, tile.region)
            } catch (e: PageRendererException) {
                // The blurry base page stays on screen; nothing else to do.
                return@launch
            }
            if (doc !== document || spec != currentSpec) return@launch
            bitmap.prepareToDraw()
            _overlay.value = ZoomOverlay(page, transform, tile, bitmap)
        }
    }

    /**
     * A gesture started moving [page]: its sharp overlay (or the one being rendered) no longer matches
     * what is on screen, so it is dropped now instead of at the next page change.
     */
    fun onZoomStarted(page: Int) {
        val pending = zoomJob?.isActive == true
        if (pending || _overlay.value?.page == page) clearOverlay()
    }

    /**
     * Vertical mode: the zoomed strip stopped at [view] with [items] on screen; renders the visible
     * part of each page at screen resolution (AGENTS.md §5), like [onZoomSettled] does for one page.
     * A null [view] means the strip is moving or not zoomed: the sharp render is dropped.
     */
    fun onStripZoom(view: StripView?, items: List<StripItem>) {
        stripJob?.cancel()
        if (_stripOverlay.value?.view != view) _stripOverlay.value = null
        val doc = document
        val currentSpec = spec
        if (view == null || !PageTransform(scale = view.scale).isZoomed || doc == null || currentSpec == null || !currentSpec.vertical) {
            return clearStrip()
        }
        val wanted = items.mapNotNull { item ->
            if (item.page !in cache) return@mapNotNull null
            StripZoom.tile(currentSpec.viewport, item, view.scale, view.offsetX, view.offsetY)?.let { item.page to it }
        }
        if (wanted.isEmpty()) return clearStrip()
        stripJob = scope.launch {
            delay(ZOOM_DEBOUNCE_MS)
            val tiles = try {
                wanted.map { (page, tile) ->
                    StripTile(page, tile, doc.renderRegion(page, tile.pageSize.width, tile.pageSize.height, tile.region))
                }
            } catch (e: PageRendererException) {
                // The blurry pages stay on screen; nothing else to do.
                return@launch
            }
            if (doc !== document || spec != currentSpec) return@launch
            tiles.forEach { it.bitmap.prepareToDraw() }
            _stripOverlay.value = StripOverlay(view, tiles)
        }
    }

    fun close() {
        zoomJob?.cancel()
        stripJob?.cancel()
        _stripOverlay.value = null
        worker?.cancel()
        renderJob?.cancel()
        wake.close()
        document?.close()
        document = null
        cache.clear()
        _overlay.value = null
        publish()
    }

    private fun clearOverlay() {
        zoomJob?.cancel()
        _overlay.value = null
    }

    private fun clearStrip() {
        stripJob?.cancel()
        _stripOverlay.value = null
    }

    private fun nextMissing(): Pair<Int, PageSpec>? {
        val doc = document ?: return null
        val target = spec ?: return null
        val page = PageWindow.loadOrder(focus, doc.pageCount, ahead, behind, visible)
            .firstOrNull { it !in cache && it !in failedPages } ?: return null
        return page to target
    }

    private suspend fun render(page: Int, target: PageSpec) {
        val doc = document ?: return
        val image = try {
            val size = doc.pageSize(page)
            recordSize(page, size)
            val layout = if (target.vertical) {
                PageLayout.verticalSize(size, target.viewport.width)
            } else {
                PageLayout.fitSize(size, target.viewport, target.fit)
            }
            val maxPixels = max(target.viewport.width.toLong() * target.viewport.height * 2, MIN_MAX_PIXELS)
            val bitmapSize = PageLayout.renderSize(layout, maxPixels)
            PageImage(doc.renderPage(page, bitmapSize.width, bitmapSize.height), layout)
        } catch (e: PageRendererException.OutOfMemory) {
            onOutOfMemory(doc, page)
            return
        } catch (e: PageRendererException) {
            if (doc === document) {
                failedPages += page
                _failed.value = failedPages.toSet()
            }
            return
        } catch (e: CancellationException) {
            // A skipped page (its job was cancelled) or a document closed mid-dispatch: only our
            // scope may stop the worker.
            if (!scope.isActive) throw e
            return
        }
        val stillWanted = doc === document && target == spec &&
            wanted(doc, page)
        if (stillWanted) {
            // Starts the GPU upload now instead of on the first frame that shows the page (no jank mid-swipe).
            image.bitmap.prepareToDraw()
            cache[page] = image
            publish()
        }
    }

    /** Less pre-loading from now on, drop what is not needed and try once more; then give up on the page. */
    private fun onOutOfMemory(doc: RenderedDocument, page: Int) {
        if (doc !== document) return
        ahead = 1
        behind = 0
        clearOverlay()
        clearStrip()
        // The pages on screen stay: dropping them would only show blank space and render them again.
        cache.keys.retainAll { it == focus || it in visible }
        publish()
        if (!outOfMemory.add(page)) {
            failedPages += page
            _failed.value = failedPages.toSet()
        }
    }

    private fun recordSize(page: Int, size: PageSize) {
        if (_sizes.value[page] != size) _sizes.value = _sizes.value + (page to size)
    }

    private fun publish() {
        _pages.value = cache.toMap()
    }

    private companion object {
        const val AHEAD = 2
        const val BEHIND = 1
        const val ZOOM_DEBOUNCE_MS = 120L

        /** Floor for the per-page pixel budget (about 16 MB at ARGB_8888). */
        const val MIN_MAX_PIXELS = 4_000_000L
    }
}
