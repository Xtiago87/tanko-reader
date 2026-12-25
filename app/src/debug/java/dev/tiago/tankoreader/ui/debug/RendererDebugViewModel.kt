package dev.tiago.tankoreader.ui.debug

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Debug
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderMath
import dev.tiago.tankoreader.render.RenderStats
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.ZoomTile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class DebugError { PASSWORD, CORRUPTED, UNREADABLE }

data class RenderMetrics(
    val renderCount: Int = 0,
    val averageRenderMs: Double = 0.0,
    val lastRenderMs: Double = 0.0,
    val maxRenderMs: Double = 0.0,
    val zoomCount: Int = 0,
    val averageZoomMs: Double = 0.0,
    val openMs: Double = 0.0,
    val cachedPages: Int = 0,
    val cachedBytes: Long = 0,
    val nativeHeapBytes: Long = 0,
    val javaHeapBytes: Long = 0,
)

data class RendererDebugUiState(
    /** Changes on every opened document, so the pager starts over at page 1. */
    val documentKey: Int = 0,
    val fileName: String? = null,
    val pageCount: Int = 0,
    val loading: Boolean = false,
    val error: DebugError? = null,
    val rtl: Boolean = false,
    val coverPages: Boolean = false,
    val viewport: PixelSize? = null,
)

/** High-resolution render of the visible part of a zoomed page, valid only for the transform it was made for. */
class ZoomOverlay(
    val page: Int,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val tile: ZoomTile,
    val bitmap: Bitmap,
)

/**
 * Debug reader state: opens a PDF through [PageRenderer], keeps a window of rendered pages
 * (2 ahead, 1 behind) at the viewport's real pixel size and re-renders the visible region when zoomed.
 * All mutable fields are touched only on the main thread; rendering runs on the document's own thread.
 */
@HiltViewModel
class RendererDebugViewModel @Inject constructor(
    private val renderer: PageRenderer,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RendererDebugUiState())
    val uiState: StateFlow<RendererDebugUiState> = _uiState.asStateFlow()

    private val _pages = MutableStateFlow<Map<Int, Bitmap>>(emptyMap())
    val pages: StateFlow<Map<Int, Bitmap>> = _pages.asStateFlow()

    /** Separate from [uiState] so its 500 ms refresh recomposes only the metrics panel, not the pager. */
    private val _metrics = MutableStateFlow(RenderMetrics())
    val metrics: StateFlow<RenderMetrics> = _metrics.asStateFlow()

    private val _zoomOverlay = MutableStateFlow<ZoomOverlay?>(null)
    val zoomOverlay: StateFlow<ZoomOverlay?> = _zoomOverlay.asStateFlow()

    /** Pages that failed to render (shown as an error instead of retried forever). */
    private val _failedPages = MutableStateFlow<Set<Int>>(emptySet())
    val failedPages: StateFlow<Set<Int>> = _failedPages.asStateFlow()

    private var document: RenderedDocument? = null
    private val failed = mutableSetOf<Int>()
    private var currentPage = 0
    private val cache = mutableMapOf<Int, Bitmap>()
    private val renderStats = RenderStats()
    private val zoomStats = RenderStats()
    private var openMs = 0.0

    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var openJob: Job? = null
    private var zoomJob: Job? = null

    init {
        // Single worker: renders the next missing page of the current window, re-reading the window
        // after each page, so a page flip never cancels a render that is almost done.
        viewModelScope.launch {
            for (signal in wake) {
                while (isActive) {
                    val next = nextMissingPage() ?: break
                    renderIntoCache(next.first, next.second, next.third)
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                publishMetrics()
                delay(METRICS_INTERVAL_MS)
            }
        }
    }

    fun open(uri: Uri) {
        openJob?.cancel()
        closeDocument()
        _uiState.update { it.copy(loading = true, error = null, fileName = null, pageCount = 0) }
        openJob = viewModelScope.launch {
            try {
                val start = SystemClock.elapsedRealtimeNanos()
                val doc = renderer.open(uri)
                // Owned before the next suspension: if this job is cancelled from here on, the next
                // open()/onCleared() closes it through closeDocument() (issue #14, item 1).
                document = doc
                currentPage = 0
                openMs = elapsedMs(start)
                val name = withContext(Dispatchers.IO) { displayName(uri) }
                _uiState.update {
                    it.copy(
                        loading = false,
                        fileName = name,
                        pageCount = doc.pageCount,
                        documentKey = it.documentKey + 1,
                    )
                }
                wake.trySend(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: PageRendererException) {
                _uiState.update { it.copy(loading = false, error = e.toDebugError()) }
            }
        }
    }

    /** Pager area in pixels: pages are rendered exactly at this size ("Página inteira"). */
    fun onViewportChanged(size: PixelSize) {
        if (size.width <= 0 || size.height <= 0 || size == _uiState.value.viewport) return
        _uiState.update { it.copy(viewport = size) }
        cache.clear()
        _zoomOverlay.value = null
        publishPages()
        wake.trySend(Unit)
    }

    fun onPageChanged(page: Int) {
        if (page == currentPage) return
        currentPage = page
        val doc = document ?: return
        val window = RenderMath.preloadWindow(page, doc.pageCount)
        // Bitmaps outside the window are dropped here; the GC frees their native pixels.
        if (cache.keys.retainAll { it in window }) publishPages()
        if (_zoomOverlay.value?.page != page) _zoomOverlay.value = null
        wake.trySend(Unit)
    }

    fun setRtl(rtl: Boolean) = _uiState.update { it.copy(rtl = rtl) }

    fun setCoverPages(cover: Boolean) = _uiState.update { it.copy(coverPages = cover) }

    /**
     * Zoom settled at [scale] with translation ([offsetX], [offsetY]) on [page] drawn at [displayed]
     * size: re-renders just the visible region at screen resolution. A new call cancels the previous one.
     */
    fun onZoomSettled(page: Int, displayed: PixelSize, scale: Float, offsetX: Float, offsetY: Float) {
        zoomJob?.cancel()
        if (scale <= 1.01f) {
            _zoomOverlay.value = null
            return
        }
        val doc = document ?: return
        val viewport = _uiState.value.viewport ?: return
        val tile = RenderMath.zoomTile(viewport, displayed, scale, offsetX, offsetY) ?: return
        zoomJob = viewModelScope.launch {
            delay(ZOOM_DEBOUNCE_MS)
            val start = SystemClock.elapsedRealtimeNanos()
            val bitmap = try {
                doc.renderRegion(page, tile.pageSize.width, tile.pageSize.height, tile.region)
            } catch (e: PageRendererException) {
                return@launch
            }
            zoomStats.record(elapsedMs(start))
            bitmap.prepareToDraw()
            _zoomOverlay.value = ZoomOverlay(page, scale, offsetX, offsetY, tile, bitmap)
        }
    }

    private fun nextMissingPage(): Triple<RenderedDocument, Int, PixelSize>? {
        val doc = document ?: return null
        val viewport = _uiState.value.viewport ?: return null
        val page = RenderMath.loadOrder(currentPage, doc.pageCount).firstOrNull { it !in cache && it !in failed } ?: return null
        return Triple(doc, page, viewport)
    }

    private suspend fun renderIntoCache(doc: RenderedDocument, page: Int, viewport: PixelSize) {
        val start = SystemClock.elapsedRealtimeNanos()
        val bitmap = try {
            val fit = RenderMath.fitInside(doc.pageSize(page), viewport.width, viewport.height)
            doc.renderPage(page, fit.width, fit.height)
        } catch (e: PageRendererException) {
            // Page unreadable or document closed meanwhile: skip it; the next signal retries.
            if (doc === document) {
                failed += page
                _failedPages.value = failed.toSet()
            }
            return
        } catch (e: CancellationException) {
            // A document closed mid-dispatch surfaces as a cancellation; only the VM scope may stop the worker.
            if (!viewModelScope.isActive) throw e
            return
        }
        renderStats.record(elapsedMs(start))
        val stillWanted = doc === document &&
            viewport == _uiState.value.viewport &&
            page in RenderMath.preloadWindow(currentPage, doc.pageCount)
        if (stillWanted) {
            // Starts the GPU texture upload now, on the RenderThread, instead of on the first frame
            // that shows the page (which would drop frames mid-swipe).
            bitmap.prepareToDraw()
            cache[page] = bitmap
            publishPages()
        }
    }

    private fun publishPages() {
        _pages.value = cache.toMap()
    }

    private fun publishMetrics() {
        val runtime = Runtime.getRuntime()
        val overlayBytes = _zoomOverlay.value?.bitmap?.allocationByteCount?.toLong() ?: 0L
        val metrics = RenderMetrics(
            renderCount = renderStats.count,
            averageRenderMs = renderStats.averageMs,
            lastRenderMs = renderStats.lastMs,
            maxRenderMs = renderStats.maxMs,
            zoomCount = zoomStats.count,
            averageZoomMs = zoomStats.averageMs,
            openMs = openMs,
            cachedPages = cache.size,
            cachedBytes = cache.values.sumOf { it.allocationByteCount.toLong() } + overlayBytes,
            nativeHeapBytes = Debug.getNativeHeapAllocatedSize(),
            javaHeapBytes = runtime.totalMemory() - runtime.freeMemory(),
        )
        _metrics.value = metrics
    }

    private fun closeDocument() {
        document?.close()
        document = null
        cache.clear()
        failed.clear()
        _failedPages.value = emptySet()
        currentPage = 0
        zoomJob?.cancel()
        _zoomOverlay.value = null
        renderStats.reset()
        zoomStats.reset()
        openMs = 0.0
        publishPages()
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment

    override fun onCleared() {
        closeDocument()
    }

    private companion object {
        const val METRICS_INTERVAL_MS = 500L
        const val ZOOM_DEBOUNCE_MS = 120L

        fun elapsedMs(startNanos: Long) = (SystemClock.elapsedRealtimeNanos() - startNanos) / 1_000_000.0

        fun PageRendererException.toDebugError() = when (this) {
            is PageRendererException.PasswordProtected -> DebugError.PASSWORD
            is PageRendererException.Corrupted -> DebugError.CORRUPTED
            is PageRendererException.Unreadable, is PageRendererException.OutOfMemory, is PageRendererException.NoSpace -> DebugError.UNREADABLE
            is PageRendererException.PageFailed -> DebugError.CORRUPTED
        }
    }
}
