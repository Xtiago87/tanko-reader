package dev.tiago.tankoreader.ui.reader

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Fraction of the screen an edge tap scrolls in vertical mode. */
private const val TAP_SCROLL = 0.85f
private const val DOUBLE_TAP_SCALE = 2.5f
private const val MAX_SCALE = 5f

/** Zoomed and stopped with the card on at least this share of the screen, the reader goes to the card. */
private const val CARD_SHARE_TO_CARD = 0.5f

/** Less card than this on screen is the rounding of the layer transform, not black under the last page. */
private const val CARD_SHARE_EPSILON = 0.002f

/**
 * Continuous vertical reading (webtoon): every page fills the width, one after the other. Pinch and
 * double-tap zoom the whole strip; while zoomed a drag pans sideways and scrolls, and once it stops
 * the visible part of the pages is rendered sharp ([ReaderPageLoader.onStripZoom]). The page at the
 * middle of the screen is the current one; the "Próximo" card at the end opens the next chapter.
 */
@Composable
internal fun VerticalReader(
    state: ReaderUiState.Ready,
    pages: Map<Int, PageImage>,
    failed: Set<Int>,
    sizes: Map<Int, PageSize>,
    viewport: PixelSize,
    stripOverlay: StripOverlay?,
    onPageChanged: (Int) -> Unit,
    /** Pages laid out on screen: the loader keeps all of them rendered (several short pages can show at once). */
    onVisiblePages: (IntRange) -> Unit,
    /** The zoomed strip stopped (view and pages on screen, for a sharp render) or started moving (null). */
    onStripZoom: (StripView?, List<StripItem>) -> Unit,
    onRetry: (Int) -> Unit,
    /** A single tap in the middle of the screen; edge taps are handled above this reader ([edgeTaps]). */
    onCenterTap: () -> Unit,
    onOpenNext: () -> Unit,
    onNavigator: (ReaderNavigator) -> Unit,
) {
    val hasNext = state.document.next != null
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.currentPage)
    val scope = rememberCoroutineScope()
    var scale by rememberSaveable { mutableFloatStateOf(1f) }
    var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
    // Up/down offset of the zoomed layer: reaches the first and last rows of the list (StripZoom.panY).
    var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
    // A zoomed pan or a pinch moves the strip without the list's own scrolling (isScrollInProgress).
    var gestureMoving by remember { mutableStateOf(false) }
    // A tap's scroll is running: the list takes no touches meanwhile (a touch would stop it and lose the
    // tap, see PagedReader). A fling after a swipe still stops on touch, as usual in a long strip.
    var tapScrolling by remember { mutableStateOf(false) }
    // The "Próximo" card counts only after the user moved through the strip (never right on opening).
    var userScrolled by rememberSaveable { mutableStateOf(false) }
    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
    val latestVisiblePages by rememberUpdatedState(onVisiblePages)
    val latestOpenNext by rememberUpdatedState(onOpenNext)
    val latestTap by rememberUpdatedState(onCenterTap)
    val latestStripZoom by rememberUpdatedState(onStripZoom)
    val latestPages by rememberUpdatedState(pages)
    val density = LocalDensity.current
    val rtl = state.settings.direction == ReadingDirection.RTL

    fun maxOffsetX(s: Float) = (viewport.width * s - viewport.width) / 2f

    fun maxOffsetY(s: Float) = StripZoom.maxOffset(viewport.height, s)

    fun currentView() = StripView(scale, offsetX, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, offsetY)

    // The zoom survives rotation (saveable) but its sideways offset is in pixels of the old width.
    LaunchedEffect(viewport) {
        offsetX = offsetX.coerceIn(-maxOffsetX(scale), maxOffsetX(scale))
        offsetY = offsetY.coerceIn(-maxOffsetY(scale), maxOffsetY(scale))
    }
    // Sharp zoom (AGENTS.md §5): once the zoomed strip stands still, the visible part of each page on
    // screen is rendered at full resolution; again when its pages are rendered anew (e.g. after rotation).
    LaunchedEffect(listState, viewport) {
        snapshotFlow {
            if (listState.isScrollInProgress || gestureMoving || scale <= 1.01f) {
                null
            } else {
                val shown = latestPages
                currentView() to listState.layoutInfo.visibleItemsInfo
                    .filter { it.index < state.pageCount && it.index in shown }
                    .map { StripItem(page = it.index, top = it.offset, height = it.size) }
            }
        }
            .distinctUntilChanged()
            .collect { request -> latestStripZoom(request?.first, request?.second.orEmpty()) }
    }
    // Drawn only while the strip is exactly where it was rendered for.
    val sharp by remember(stripOverlay) {
        derivedStateOf { stripOverlay?.takeIf { it.view == currentView() } }
    }

    fun slots() = listState.layoutInfo.visibleItemsInfo.map { StripSlot(it.index, it.offset, it.size) }
    // With the zoom applied: zoomed, the end counts only when the bottom of the last item is really on screen.
    fun atEnd(items: List<StripSlot>) =
        StripPosition.atEnd(items, listState.layoutInfo.totalItemsCount, viewport.height, scale, offsetY)

    LaunchedEffect(listState) {
        snapshotFlow {
            val pages = listState.layoutInfo.visibleItemsInfo.map { it.index }.filter { it < state.pageCount }
            if (pages.isEmpty()) IntRange.EMPTY else pages.min()..pages.max()
        }
            .distinctUntilChanged()
            .collect { latestVisiblePages(it) }
    }
    DisposableEffect(Unit) {
        // Back to paged reading: only the pre-load window stays.
        onDispose { latestVisiblePages(IntRange.EMPTY) }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress || gestureMoving }.first { it }
        userScrolled = true
    }
    LaunchedEffect(listState, viewport) {
        snapshotFlow {
            val items = slots()
            StripPosition.current(items, state.pageCount, atEnd(items), centerRow = viewport.height / 2f - offsetY / scale)
        }
            .distinctUntilChanged()
            .collect { index -> if (index != null) latestOnPageChanged(index) }
    }
    // The list itself at its end (zoom left out): the card then fills every row the zoomed layer can
    // show, so the screen shows nothing but the card. Waiting for the layer to be panned all the way
    // down too (the zoomed atEnd) left the end of the chapter black once the strip stopped there
    // (visual QA of PR #44).
    val cardReached by remember(listState, hasNext, viewport) {
        derivedStateOf {
            val items = slots()
            val listAtEnd = StripPosition.atEnd(items, listState.layoutInfo.totalItemsCount, viewport.height)
            StripPosition.onCard(items, state.pageCount, hasNext, listAtEnd, userScrolled)
        }
    }
    // Zoomed, the screen shows only the middle rows of the list (at 2.5x, 40% of them), so the card,
    // black until reached, fills part or all of it before the list end; its text may be off screen.
    // The end of the chapter looked black for seconds (issue #43, visual QA of PR #44). Once the strip
    // stops with the card on screen it never stays there: when the user moved the strip onto most of
    // the card, the zoom goes back to 1x on the card (the next chapter opens as at 1x); otherwise
    // (less card, or a zoom near the bottom of a short page) the strip goes back to the last page and
    // keeps the zoom. A short chapter cannot scroll back that far: the zoomed layer moves the rest,
    // within the zoom limits (Codex review of PR #44).
    var adjusting by remember { mutableStateOf(false) }
    // The user moved the strip (drag, pinch, fling, edge tap) since the last adjustment.
    var userMoved by remember { mutableStateOf(false) }
    // Where the last adjustment left the strip: a card that cannot be taken off (a page shorter than
    // the zoomed screen) is not adjusted again and again.
    var adjustedView by remember { mutableStateOf<StripView?>(null) }
    LaunchedEffect(listState) {
        snapshotFlow { gestureMoving || listState.isScrollInProgress }
            .collect { moving -> if (moving && !adjusting) userMoved = true }
    }
    LaunchedEffect(listState, viewport, hasNext) {
        if (!hasNext) return@LaunchedEffect
        snapshotFlow {
            if (scale <= 1.01f || gestureMoving || listState.isScrollInProgress || adjusting) {
                0f
            } else {
                StripPosition.cardShare(slots(), state.pageCount, viewport.height, scale, offsetY)
            }
        }
            .filter { it > CARD_SHARE_EPSILON && currentView() != adjustedView }
            .collect { share ->
                val toCard = cardReached || (share >= CARD_SHARE_TO_CARD && userMoved)
                userMoved = false
                if (toCard) {
                    scale = 1f
                    offsetX = 0f
                    offsetY = 0f
                }
                adjusting = true
                // In its own coroutine: a touch that stops the scroll must not end this effect.
                scope.launch {
                    try {
                        if (toCard) {
                            listState.animateScrollToItem(state.pageCount)
                        } else {
                            val back = StripPosition.scrollBackOffCard(slots(), state.pageCount, viewport.height, scale, offsetY)
                            val missing = back + listState.animateScrollBy(-back)
                            if (missing > 0.5f) {
                                val target = (offsetY + missing * scale).coerceIn(-maxOffsetY(scale), maxOffsetY(scale))
                                animate(offsetY, target) { value, _ -> offsetY = value }
                            }
                        }
                    } finally {
                        adjustedView = currentView()
                        adjusting = false
                    }
                }
            }
    }
    LaunchedEffect(listState, hasNext, viewport) {
        openNextWhenSettledOnCard(
            onCard = snapshotFlow { cardReached },
            moving = snapshotFlow { listState.isScrollInProgress || gestureMoving },
            openNext = { latestOpenNext() },
        )
    }
    LaunchedEffect(listState, viewport) {
        onNavigator(
            object : ReaderNavigator {
                // Quick taps in a row add up: what the running animation has not scrolled yet is
                // carried over to the next one instead of being lost when it is cancelled.
                var remaining = 0f
                var generation = 0

                override val animating: Boolean get() = tapScrolling

                fun step(distance: Float) {
                    remaining += distance
                    val mine = ++generation
                    tapScrolling = true
                    scope.launch {
                        try {
                            listState.scroll {
                                val target = remaining
                                var done = 0f
                                animate(0f, target) { value, _ ->
                                    val consumed = scrollBy(value - done)
                                    done += consumed
                                    remaining -= consumed
                                }
                            }
                        } finally {
                            // Done, the list end, or a drag: nothing left to carry over. A newer tap keeps it.
                            if (generation == mine) {
                                remaining = 0f
                                tapScrolling = false
                            }
                        }
                    }
                }

                override fun previous() = step(-viewport.height * TAP_SCROLL / scale)

                override fun next() = step(viewport.height * TAP_SCROLL / scale)

                override fun seek(page: Int) {
                    remaining = 0f
                    generation++
                    tapScrolling = false
                    scope.launch { listState.scrollToItem(page.coerceIn(0, state.pageCount - 1)) }
                }
            },
        )
    }

    // Typical page height until a page has been measured: the first page's aspect, else A-series portrait.
    val fallback = sizes[0]?.let { PageLayout.verticalSize(it, viewport.width) }
        ?: PixelSize(viewport.width, (viewport.width * 1.414f).toInt())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            // A drag is never a tap (issue #43), also at the ends of the strip where the list cannot scroll.
            .readerTaps(
                key = viewport,
                onTap = { latestTap() },
                onDoubleTap = { tap ->
                    if (scale > 1.01f) {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    } else {
                        scale = DOUBLE_TAP_SCALE
                        offsetX = ((viewport.width / 2f - tap.x) * (DOUBLE_TAP_SCALE - 1f))
                            .coerceIn(-maxOffsetX(scale), maxOffsetX(scale))
                        offsetY = ((viewport.height / 2f - tap.y) * (DOUBLE_TAP_SCALE - 1f))
                            .coerceIn(-maxOffsetY(scale), maxOffsetY(scale))
                    }
                },
            )
            .pointerInput(viewport) {
                // Initial pass: runs before the list, so a pinch or a zoomed pan never scrolls it twice.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val drag = DragSlop(viewConfiguration.touchSlop)
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val fingers = event.changes.count { it.pressed }
                            val pinch = fingers >= 2
                            if (!pinch && scale <= 1.01f) continue
                            if (pinch) drag.accept()
                            // Zoomed, a finger that has not moved past the slop is left alone (not consumed):
                            // its tap still reaches the controls, the edges and the double-tap back to 1x.
                            val pan = if (pinch) event.calculatePan() else drag.add(event.calculatePan()) ?: continue
                            val zoom = if (pinch) event.calculateZoom() else 1f
                            val newScale = (scale * zoom).coerceIn(1f, MAX_SCALE)
                            val z = newScale / scale
                            val centroid = if (pinch) event.calculateCentroid(useCurrent = true) else null
                            val centroidX = centroid?.x ?: (viewport.width / 2f)
                            val centroidY = centroid?.y ?: (viewport.height / 2f)
                            offsetX = (offsetX * z + (centroidX - viewport.width / 2f) * (1f - z) + pan.x)
                                .coerceIn(-maxOffsetX(newScale), maxOffsetX(newScale))
                            val zoomedY = (offsetY * z + (centroidY - viewport.height / 2f) * (1f - z))
                                .coerceIn(-maxOffsetY(newScale), maxOffsetY(newScale))
                            scale = newScale
                            // The list scrolls; at its top or bottom the layer moves so the ends stay reachable.
                            offsetY = StripZoom.panY(zoomedY, pan.y, scale, viewport.height) { listState.dispatchRawDelta(it) }
                            gestureMoving = true
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        gestureMoving = false
                    }
                    if (scale < 1.02f) {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            },
    ) {
        LazyColumn(
            state = listState,
            userScrollEnabled = !tapScrolling,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
        ) {
            items(count = state.pageCount, key = { it }) { index ->
                val image = pages[index]
                val layout = image?.layout ?: sizes[index]?.let { PageLayout.verticalSize(it, viewport.width) } ?: fallback
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { layout.height.toDp() }),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        image != null -> {
                            val bitmap = remember(image) { image.bitmap.asImageBitmap() }
                            Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                filterQuality = FilterQuality.Medium,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        index in failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.reader_page_error),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = Spacing.space8),
                            )
                            TextButton(onClick = { onRetry(index) }) {
                                Text(stringResource(R.string.reader_page_retry), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        else -> PagePlaceholder(size = null)
                    }
                }
            }
            val next = state.document.next
            if (next != null) {
                item(key = "next") {
                    Box(Modifier.fillMaxWidth().height(with(density) { viewport.height.toDp() })) {
                        NextChapterCard(
                            next = next,
                            seriesName = state.document.seriesName,
                            rtl = rtl,
                            // Black until the user reaches it (a short last page leaves it in view on opening).
                            visible = cardReached,
                            onCenterTap = onCenterTap,
                        )
                    }
                }
            }
        }
        sharp?.let { StripOverlayLayer(it) }
    }
}

@Composable
private fun StripOverlayLayer(overlay: StripOverlay) {
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        overlay.tiles.forEach { strip ->
            val bitmap = remember(strip) { strip.bitmap.asImageBitmap() }
            with(density) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset { IntOffset(strip.tile.screenLeft.roundToInt(), strip.tile.screenTop.roundToInt()) }
                        .requiredSize(strip.tile.region.width.toDp(), strip.tile.region.height.toDp()),
                )
            }
        }
    }
}
