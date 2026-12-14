package dev.tiago.tankoreader.ui.debug

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Running render-time statistics shown on the debug screen and read by the jank test. */
data class RenderStats(
    val pageRenders: Int = 0,
    val pageRenderNanos: Long = 0,
    val lastPageRenderNanos: Long = 0,
    val maxPageRenderNanos: Long = 0,
    val zoomRenders: Int = 0,
    val zoomRenderNanos: Long = 0,
    /** Bytes of the page bitmaps currently held in the prefetch window. */
    val windowBytes: Long = 0,
    val windowPages: List<Int> = emptyList(),
    /** Bytes of the high-resolution zoom tile, if any. */
    val zoomTileBytes: Long = 0,
) {
    val averagePageMillis: Double
        get() = if (pageRenders == 0) 0.0 else pageRenderNanos / pageRenders / NANOS_PER_MILLI
    val averageZoomMillis: Double
        get() = if (zoomRenders == 0) 0.0 else zoomRenderNanos / zoomRenders / NANOS_PER_MILLI

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000.0
    }
}

class RenderMetrics {
    private val _stats = MutableStateFlow(RenderStats())
    val stats: StateFlow<RenderStats> = _stats.asStateFlow()

    fun recordPageRender(nanos: Long) = _stats.update {
        it.copy(
            pageRenders = it.pageRenders + 1,
            pageRenderNanos = it.pageRenderNanos + nanos,
            lastPageRenderNanos = nanos,
            maxPageRenderNanos = maxOf(it.maxPageRenderNanos, nanos),
        )
    }

    fun recordZoomRender(nanos: Long) = _stats.update {
        it.copy(zoomRenders = it.zoomRenders + 1, zoomRenderNanos = it.zoomRenderNanos + nanos)
    }

    fun updateWindow(bytes: Long, pages: List<Int>) = _stats.update {
        it.copy(windowBytes = bytes, windowPages = pages)
    }

    fun updateZoomTile(bytes: Long) = _stats.update { it.copy(zoomTileBytes = bytes) }

    fun reset() {
        _stats.value = RenderStats()
    }
}
