package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.ui.theme.Spacing
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * One page of the paged reader, with pinch-zoom, double-tap zoom and pan (AGENTS.md §5).
 *
 * Gestures: a drag first moves the page (zoomed, or larger than the screen in "Largura"/"Altura");
 * a drag that starts with the page already at its edge in that direction is left unconsumed, so
 * the pager turns the page. Only horizontal swipes turn pages: in "Largura" a vertical drag only
 * scrolls the page, also at its bottom edge (AGENTS.md §5; only vertical mode pages vertically). While zoomed every drag pans (no page turn). Edge taps are
 * handled by the reader above the pager ([edgeTaps], fixed to the screen); the taps that reach the
 * page are the ones in the middle: [onCenterTap] (controls) and the double-tap zoom.
 *
 * [transform] is page-relative ([PageTransform]); [onTransformSettled] reports it when a gesture
 * ends so it survives rotation, and asks for a sharp re-render of the visible region.
 */
@Composable
fun ReaderPage(
    image: PageImage?,
    failed: Boolean,
    overlay: ZoomOverlay?,
    viewport: PixelSize,
    rtl: Boolean,
    /** Last settled zoom/pan of this page (rotation, process death); null = where the page opens ([PageTransform.initial]). */
    restore: () -> PageTransform?,
    /** False while another page is the settled one: this page goes back to its initial position. */
    isCurrent: Boolean,
    /** A gesture started moving the page (the sharp overlay of the previous zoom is stale). */
    onTransformStarted: () -> Unit,
    onTransformSettled: (PageTransform) -> Unit,
    /** The page is current and shows a zoom restored from [restore] (no gesture): ask for its sharp region. */
    onTransformRestored: (PageTransform) -> Unit,
    /** A single tap in the middle of the screen (edge taps never reach the page). */
    onCenterTap: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /** Size of the page on screen before it is rendered (from its known page size), for the placeholder. */
    expectedLayout: PixelSize? = null,
) {
    val base = image?.layout
    var transform by remember(base, viewport) {
        mutableStateOf(
            if (base == null) PageTransform() else restore()?.clamped(base, viewport) ?: PageTransform.initial(base, viewport, rtl),
        )
    }
    val latestStarted by rememberUpdatedState(onTransformStarted)
    val latestSettled by rememberUpdatedState(onTransformSettled)
    val latestRestored by rememberUpdatedState(onTransformRestored)
    LaunchedEffect(isCurrent, base, viewport) {
        if (base == null) return@LaunchedEffect
        if (!isCurrent) {
            transform = PageTransform.initial(base, viewport, rtl)
        } else if (transform.isZoomed) {
            // A new layout (rotation, fit) or a page coming back zoomed: the sharp region of the
            // old layout is gone, so the visible region is rendered again without waiting for a gesture.
            latestRestored(transform)
        }
    }
    val latestTap by rememberUpdatedState(onCenterTap)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            // Keyed on everything the gestures read: a new fit (base) or direction restarts them with
            // the current page size and transform state, never the ones of the layout before.
            // A drag is never a tap (issue #43): a vertical swipe on a page that cannot move toggles nothing.
            .readerTaps(
                key = Triple(base, viewport, rtl),
                onDoubleTap = { tap ->
                    // Before the bitmap arrives there is no page to zoom; the next base restarts this detector.
                    if (base != null) {
                        transform = transform.doubleTap(tap.x, tap.y, base, viewport, rtl)
                        latestSettled(transform)
                    }
                },
                onTap = { latestTap() },
            )
            .pointerInput(base, viewport, rtl) {
                if (base == null) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // null = not decided yet; true = this page owns the gesture; false = left to the pager.
                    var owned: Boolean? = null
                    var totalX = 0f
                    var totalY = 0f
                    var moved = false
                    do {
                        val event = awaitPointerEvent()
                        if (owned == false) continue
                        val fingers = event.changes.count { it.pressed }
                        val pan = event.calculatePan()
                        if (fingers >= 2) {
                            owned = true
                            val centroid = event.calculateCentroid(useCurrent = true)
                            transform = transform
                                .zoomAround(transform.scale * event.calculateZoom(), centroid.x, centroid.y, base, viewport)
                                .panBy(pan.x, pan.y, base, viewport)
                        } else if (owned == true) {
                            transform = transform.panBy(pan.x, pan.y, base, viewport)
                        } else {
                            totalX += pan.x
                            totalY += pan.y
                            if (hypot(totalX, totalY) < viewConfiguration.touchSlop) continue
                            val horizontal = abs(totalX) >= abs(totalY)
                            owned = transform.isZoomed ||
                                if (horizontal) transform.canPanX(totalX, base, viewport) else transform.canPanY(totalY, base, viewport)
                            if (owned != true) continue
                            transform = transform.panBy(totalX, totalY, base, viewport)
                        }
                        if (!moved) latestStarted()
                        moved = true
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } while (event.changes.any { it.pressed })
                    if (moved) {
                        if (!transform.isZoomed && transform.scale != 1f) transform = transform.copy(scale = 1f).clamped(base, viewport)
                        latestSettled(transform)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            image != null -> PageBitmap(image, overlay, transform)
            failed -> PageError(onRetry)
            else -> PagePlaceholder(placeholderSize(expectedLayout, viewport))
        }
    }
}

@Composable
private fun PageBitmap(image: PageImage, overlay: ZoomOverlay?, transform: PageTransform) {
    val density = LocalDensity.current
    val base = image.layout
    val bitmap = remember(image) { image.bitmap.asImageBitmap() }
    val offsetX = transform.offsetX(base)
    val offsetY = transform.offsetY(base)
    with(density) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .requiredSize(base.width.toDp(), base.height.toDp())
                .graphicsLayer {
                    scaleX = transform.scale
                    scaleY = transform.scale
                    translationX = offsetX
                    translationY = offsetY
                },
        )
        val sharp = overlay?.takeIf { it.transform == transform }
        if (sharp != null) {
            val overlayBitmap = remember(sharp) { sharp.bitmap.asImageBitmap() }
            Box(Modifier.fillMaxSize()) {
                Image(
                    bitmap = overlayBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset { IntOffset(sharp.tile.screenLeft.roundToInt(), sharp.tile.screenTop.roundToInt()) }
                        .requiredSize(sharp.tile.region.width.toDp(), sharp.tile.region.height.toDp()),
                )
            }
        }
    }
}

@Composable
private fun PageError(onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(Spacing.space8),
    ) {
        Text(
            text = stringResource(R.string.reader_page_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.reader_page_retry), style = MaterialTheme.typography.labelLarge)
        }
    }
}
