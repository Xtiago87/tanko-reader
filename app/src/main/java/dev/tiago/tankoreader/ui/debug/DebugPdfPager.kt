package dev.tiago.tankoreader.ui.debug

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.RenderedDocument
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

const val DEBUG_PAGER_TAG = "debug_pdf_pager"

/**
 * Minimal one-page-per-screen reader used to evaluate the rendering engine: prefetch window,
 * real-resolution renders, pinch/double-tap zoom with a high-resolution re-render of the visible
 * region. In RTL the pager is mirrored, so swiping right moves forward.
 */
@Composable
fun DebugPdfPager(
    document: RenderedDocument,
    pagerState: PagerState,
    metrics: RenderMetrics,
    rtl: Boolean,
    coverPages: Boolean,
    onTapCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val window = remember(document) { PageBitmapWindow(document, scope, metrics) }
    DisposableEffect(window) { onDispose { window.dispose() } }

    var viewport by remember { mutableStateOf(PixelSize(0, 0)) }
    LaunchedEffect(window, viewport) {
        snapshotFlow { pagerState.currentPage }.collect { window.update(it, viewport) }
    }
    // Zoom state of the page on screen; reset whenever the page changes.
    var zoomedPage by remember { mutableIntStateOf(-1) }

    HorizontalPager(
        state = pagerState,
        reverseLayout = rtl,
        userScrollEnabled = zoomedPage != pagerState.currentPage,
        key = { it },
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewport = PixelSize(it.width, it.height) }
            .testTag(DEBUG_PAGER_TAG),
    ) { page ->
        ZoomablePage(
            slot = window.slot(page),
            document = document,
            page = page,
            viewport = viewport,
            metrics = metrics,
            covered = coverPages,
            onZoomChanged = { zoomed ->
                if (zoomed) zoomedPage = page else if (zoomedPage == page) zoomedPage = -1
            },
            onTapCenter = onTapCenter,
        )
    }
}

/** High-resolution render of [region] of the page laid out at [fullWidth] pixels wide. */
private class ZoomTile(val fullWidth: Int, val region: PixelRect, val bitmap: Bitmap) {
    val image: ImageBitmap = bitmap.asImageBitmap()
}

@Composable
private fun ZoomablePage(
    slot: PageSlot?,
    document: RenderedDocument,
    page: Int,
    viewport: PixelSize,
    metrics: RenderMetrics,
    covered: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    onTapCenter: () -> Unit,
) {
    val density = LocalDensity.current
    var transform by remember(page) { mutableStateOf(PageTransform()) }
    var tile by remember(page) { mutableStateOf<ZoomTile?>(null) }
    val ready = slot as? PageSlot.Ready
    val fitted = ready?.fitted

    LaunchedEffect(transform.isZoomed) { onZoomChanged(transform.isZoomed) }
    DisposableEffect(page) {
        onDispose {
            tile?.bitmap?.recycle()
            metrics.updateZoomTile(0)
        }
    }

    // Re-render the visible region at full resolution once the zoom settles.
    LaunchedEffect(transform, fitted, viewport) {
        val old = tile
        if (fitted == null || !transform.isZoomed) {
            if (old != null) {
                tile = null
                delay(TILE_RECYCLE_DELAY_MS)
                old.bitmap.recycle()
                metrics.updateZoomTile(0)
            }
            return@LaunchedEffect
        }
        delay(ZOOM_SETTLE_MS)
        val region = visiblePageRegion(transform, viewport, fitted) ?: return@LaunchedEffect
        val fullWidth = (fitted.width * transform.scale).roundToInt()
        val fullHeight = (fitted.height * transform.scale).roundToInt()
        val start = SystemClock.elapsedRealtimeNanos()
        val bitmap = try {
            document.renderRegion(
                page,
                fullWidth,
                fullHeight,
                Rect(region.left, region.top, region.right, region.bottom),
            )
        } catch (_: PageRendererException) {
            return@LaunchedEffect
        } catch (_: OutOfMemoryError) {
            return@LaunchedEffect
        }
        metrics.recordZoomRender(SystemClock.elapsedRealtimeNanos() - start)
        tile = ZoomTile(fullWidth, region, bitmap)
        metrics.updateZoomTile(bitmap.allocationByteCount.toLong())
        if (old != null) {
            delay(TILE_RECYCLE_DELAY_MS)
            old.bitmap.recycle()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(page, fitted, viewport) {
                if (fitted == null) return@pointerInput
                detectTapGestures(
                    onDoubleTap = { tap ->
                        transform = transform.doubleTapped(tap.x, tap.y, viewport, fitted)
                    },
                    onTap = { onTapCenter() },
                )
            }
            .pointerInput(page, fitted, viewport) {
                if (fitted == null) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        // One finger without zoom belongs to the pager (page swipe).
                        if (fingers >= 2 || transform.isZoomed) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan.x != 0f || pan.y != 0f) {
                                val focus = event.calculateCentroid(useCurrent = true)
                                transform = transform.transformed(
                                    zoom, pan.x, pan.y, focus.x, focus.y, viewport, fitted,
                                )
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            ready != null -> PageCanvas(ready, transform, tile)
            slot is PageSlot.Failed -> Text(
                text = stringResource(R.string.debug_page_error),
                color = MaterialTheme.colorScheme.error,
            )
            else -> CircularProgressIndicator(Modifier.size(32.dp))
        }
        if (covered && ready != null) {
            // Copyrighted pages are hidden for screenshots; only the metrics are shown.
            Box(
                modifier = Modifier
                    .size(
                        width = with(density) { ready.fitted.width.toDp() },
                        height = with(density) { ready.fitted.height.toDp() },
                    )
                    .background(Color(0xFF2A2A2A)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = stringResource(R.string.debug_page_covered, page + 1), color = Color(0xFFBBBBBB))
            }
        }
    }
}

@Composable
private fun PageCanvas(ready: PageSlot.Ready, transform: PageTransform, tile: ZoomTile?) {
    Canvas(Modifier.fillMaxSize()) {
        val pageWidth = ready.fitted.width * transform.scale
        val pageHeight = ready.fitted.height * transform.scale
        val left = (size.width - pageWidth) / 2f + transform.offsetX
        val top = (size.height - pageHeight) / 2f + transform.offsetY
        drawImage(
            image = ready.image,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(pageWidth.roundToInt(), pageHeight.roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
        if (tile != null && !tile.bitmap.isRecycled) {
            // The tile may come from a slightly different scale; map it through the current one.
            val factor = pageWidth / tile.fullWidth
            drawImage(
                image = tile.image,
                dstOffset = IntOffset(
                    (left + tile.region.left * factor).roundToInt(),
                    (top + tile.region.top * factor).roundToInt(),
                ),
                dstSize = IntSize(
                    (tile.region.width * factor).roundToInt(),
                    (tile.region.height * factor).roundToInt(),
                ),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

private const val ZOOM_SETTLE_MS = 150L
private const val TILE_RECYCLE_DELAY_MS = 300L
