package dev.tiago.tankoreader.ui.debug

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.RenderedDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What a page slot holds: a rendered bitmap fitted to [viewport], or a render failure. */
sealed interface PageSlot {
    val viewport: PixelSize

    class Ready(
        override val viewport: PixelSize,
        val fitted: PixelSize,
        val bitmap: Bitmap,
    ) : PageSlot {
        val image: ImageBitmap = bitmap.asImageBitmap()
    }

    class Failed(override val viewport: PixelSize) : PageSlot
}

/**
 * Keeps the pages around the current one rendered at the real screen resolution ("Página
 * inteira" fit) and releases every bitmap that leaves the window.
 *
 * Pages are rendered one at a time in priority order (current, ahead, behind): the engine
 * serialises native calls anyway, and finishing the current page first is what the reader sees.
 * Must be used from the main thread ([scope] is a composition scope).
 */
@Stable
class PageBitmapWindow(
    private val document: RenderedDocument,
    private val scope: CoroutineScope,
    private val metrics: RenderMetrics,
) {
    private data class Request(val current: Int, val viewport: PixelSize)

    private val slots = mutableStateMapOf<Int, PageSlot>()
    private val requests = MutableStateFlow<Request?>(null)
    private var job: Job? = null

    /** Slot for [page], or null while it is not rendered yet. Backed by snapshot state. */
    fun slot(page: Int): PageSlot? = slots[page]

    /** Tells the window which page is on screen and the size of the viewport in pixels. */
    fun update(current: Int, viewport: PixelSize) {
        if (viewport.width <= 0 || viewport.height <= 0) return
        requests.value = Request(current, viewport)
        if (job == null) job = scope.launch { renderLoop() }
    }

    private suspend fun renderLoop() {
        while (scope.isActive) {
            val request = requests.filterNotNull().first()
            val wanted = prefetchOrder(request.current, document.pageCount)
            evictOutside(wanted)
            val next = wanted.firstOrNull { slots[it]?.viewport != request.viewport }
            if (next == null) {
                // Everything in the window is ready: sleep until the page or viewport changes.
                requests.first { it != request }
                continue
            }
            val slot = render(next, request.viewport)
            val latest = requests.value
            val stillWanted = latest != null &&
                latest.viewport == request.viewport &&
                next in prefetchOrder(latest.current, document.pageCount)
            if (stillWanted) {
                val previous = slots.put(next, slot)
                previous?.let(::release)
                publishWindow()
            } else {
                release(slot)
            }
        }
    }

    private suspend fun render(page: Int, viewport: PixelSize): PageSlot = try {
        val size = document.pageSize(page)
        val fitted = fitInside(size.width, size.height, viewport.width, viewport.height)
        val start = SystemClock.elapsedRealtimeNanos()
        val bitmap = document.renderPage(page, fitted.width, fitted.height)
        metrics.recordPageRender(SystemClock.elapsedRealtimeNanos() - start)
        // Starts the GPU texture upload now, so the first frame that shows the page doesn't pay it.
        bitmap.prepareToDraw()
        PageSlot.Ready(viewport, fitted, bitmap)
    } catch (_: PageRendererException) {
        PageSlot.Failed(viewport)
    } catch (_: IllegalArgumentException) {
        PageSlot.Failed(viewport)
    } catch (_: OutOfMemoryError) {
        PageSlot.Failed(viewport)
    }

    private fun evictOutside(wanted: List<Int>) {
        val evicted = slots.keys.filter { it !in wanted }
        if (evicted.isEmpty()) return
        evicted.forEach { page -> slots.remove(page)?.let(::release) }
        publishWindow()
    }

    /**
     * Frees a bitmap that is no longer in the state map. Recycling waits a moment so a frame that
     * was already recorded with it (e.g. the tail of a page swipe) never draws a recycled bitmap.
     */
    private fun release(slot: PageSlot) {
        if (slot !is PageSlot.Ready) return
        scope.launch {
            delay(RECYCLE_DELAY_MS)
            slot.bitmap.recycle()
        }
    }

    private fun publishWindow() {
        val ready = slots.entries.filter { it.value is PageSlot.Ready }
        metrics.updateWindow(
            bytes = ready.sumOf { (it.value as PageSlot.Ready).bitmap.allocationByteCount.toLong() },
            pages = ready.map { it.key }.sorted(),
        )
    }

    /** Stops rendering and drops every bitmap (the GC frees them once the last frame is gone). */
    fun dispose() {
        job?.cancel()
        job = null
        slots.clear()
        metrics.updateWindow(0, emptyList())
    }

    private companion object {
        const val RECYCLE_DELAY_MS = 300L
    }
}
