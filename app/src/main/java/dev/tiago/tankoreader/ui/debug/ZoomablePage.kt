package dev.tiago.tankoreader.ui.debug

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderMath
import kotlin.math.roundToInt

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/**
 * One page with pinch-zoom, pan and double-tap. At 1× single-finger drags are left unconsumed so
 * the parent pager swipes; once zoomed (or with two fingers) the gesture is consumed here.
 * When a gesture ends, [onZoomSettled] asks for a sharp render of the visible region, drawn by
 * [overlay] while the transform is still the one it was made for.
 */
@Composable
fun ZoomablePage(
    bitmap: Bitmap,
    viewport: PixelSize,
    overlay: ZoomOverlay?,
    covered: Boolean,
    onZoomChanged: (Float) -> Unit,
    onZoomSettled: (displayed: PixelSize, scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayed = PixelSize(bitmap.width, bitmap.height)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val center = Offset(viewport.width / 2f, viewport.height / 2f)
    val latestOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val latestOnZoomSettled by rememberUpdatedState(onZoomSettled)

    fun clamp(value: Offset, s: Float) = Offset(
        x = value.x.coerceIn(
            -RenderMath.maxOffset(displayed.width, viewport.width, s),
            RenderMath.maxOffset(displayed.width, viewport.width, s),
        ),
        y = value.y.coerceIn(
            -RenderMath.maxOffset(displayed.height, viewport.height, s),
            RenderMath.maxOffset(displayed.height, viewport.height, s),
        ),
    )

    fun apply(newScale: Float, newOffset: Offset) {
        scale = newScale
        offset = if (newScale <= 1f) Offset.Zero else clamp(newOffset, newScale)
        latestOnZoomChanged(scale)
    }

    val density = LocalDensity.current
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(displayed, viewport) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (scale > 1.01f) {
                            apply(1f, Offset.Zero)
                        } else {
                            // Keeps the tapped point under the finger.
                            apply(DOUBLE_TAP_SCALE, (tap - center) * (1f - DOUBLE_TAP_SCALE))
                        }
                        latestOnZoomSettled(displayed, scale, offset.x, offset.y)
                    },
                )
            }
            .pointerInput(displayed, viewport) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var transformed = false
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val newScale = (scale * zoom).coerceIn(1f, MAX_SCALE)
                                val z = newScale / scale
                                apply(newScale, offset * z + (centroid - center) * (1f - z) + pan)
                                transformed = true
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (transformed) {
                        if (scale < 1.02f) apply(1f, Offset.Zero)
                        latestOnZoomSettled(displayed, scale, offset.x, offset.y)
                    }
                }
            },
    ) {
        with(density) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(displayed.width.toDp(), displayed.height.toDp())
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            val sharp = overlay?.takeIf { it.scale == scale && it.offsetX == offset.x && it.offsetY == offset.y }
            if (sharp != null) {
                val overlayImage = remember(sharp) { sharp.bitmap.asImageBitmap() }
                Image(
                    bitmap = overlayImage,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset { IntOffset(sharp.tile.screenLeft.roundToInt(), sharp.tile.screenTop.roundToInt()) }
                        .size(sharp.tile.region.width.toDp(), sharp.tile.region.height.toDp()),
                )
            }
            if (covered) {
                // Covers the whole viewport, zoomed or not (screenshots must not show copyrighted pages).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.debug_renderer_covered),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
