package dev.tiago.tankoreader.ui.reader

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Fraction of the screen an edge tap scrolls in vertical mode. */
private const val TAP_SCROLL = 0.85f
private const val DOUBLE_TAP_SCALE = 2.5f
private const val MAX_SCALE = 5f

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
    /** The "Próximo" card is moving on screen or about to open the next chapter (true), or not any more (false). */
    onNextCardInUse: (Boolean) -> Unit,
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
    val latestOnNextCardInUse by rememberUpdatedState(onNextCardInUse)
    val latestOpenNext by rememberUpdatedState(onOpenNext)
    val latestTap by rememberUpdatedState(onCenterTap)
    val latestStripZoom by rememberUpdatedState(onStripZoom)
    val latestPages by rememberUpdatedState(pages)
    val density = LocalDensity.current

    fun maxOffsetX(s: Float) = (viewport.width * s - viewport.width) / 2f

    // Bottom of the last item of the list (list pixels) when it is laid out, as in a chapter shorter than the screen.
    fun contentBottom(): Float? {
        val info = listState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return null
        return if (last.index == info.totalItemsCount - 1) (last.offset + last.size).toFloat() else null
    }

    // Zoomed, the screen never shows past the end of the pages (see the "Próximo" card below).
    fun offsetYRange(s: Float) = StripZoom.offsetRange(viewport.height, s, contentBottom())

    fun currentView() = StripView(scale, offsetX, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, offsetY)

    // The zoom survives rotation (saveable) but its sideways offset is in pixels of the old width.
    LaunchedEffect(viewport) {
        offsetX = offsetX.coerceIn(-maxOffsetX(scale), maxOffsetX(scale))
        offsetY = offsetY.coerceIn(offsetYRange(scale))
    }
    // The content can change under a still layer (the card leaves the list when zooming in, a page is
    // laid out at its real height): the layer offset stays within the pages.
    LaunchedEffect(listState, viewport) {
        snapshotFlow { if (scale > 1.01f) offsetYRange(scale) else null }
            .collect { range -> if (range != null) offsetY = offsetY.coerceIn(range) }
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
    val cardReached by remember(listState, hasNext, viewport) {
        derivedStateOf {
            val items = slots()
            StripPosition.onCard(items, state.pageCount, hasNext, atEnd(items), userScrolled)
        }
    }
    fun cardRowsShown() = StripPosition.cardRowsShown(slots(), state.pageCount, viewport.height)
    // The card shows its text as soon as it comes in; it opens the next chapter only when reached (above).
    val cardShown by remember(listState, viewport) { derivedStateOf { cardRowsShown() > 0 } }
    // At rest with only part of the card on screen nothing is about to open: a new order may change it.
    LaunchedEffect(listState, hasNext, viewport) {
        snapshotFlow { cardShown && (cardReached || listState.isScrollInProgress || gestureMoving) }
            .distinctUntilChanged()
            .collect { latestOnNextCardInUse(it) }
    }
    DisposableEffect(Unit) { onDispose { latestOnNextCardInUse(false) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(listState, hasNext, viewport, lifecycle) {
        openNextWhenSettledOnCard(
            onCard = snapshotFlow { cardReached },
            moving = snapshotFlow { listState.isScrollInProgress || gestureMoving },
            resumed = lifecycle.resumed(),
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
                            .coerceIn(offsetYRange(scale))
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
                                .coerceIn(offsetYRange(newScale))
                            scale = newScale
                            // The list scrolls; at its top or bottom the layer moves so the ends stay reachable.
                            offsetY = StripZoom.panY(zoomedY, pan.y, scale, viewport.height) { listState.dispatchRawDelta(it) }
                                .coerceIn(offsetYRange(scale))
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
            // Only at 1x (AGENTS.md §5): zoomed, the list ends with the last page, so the screen never
            // shows past it and the next chapter never opens; the user zooms out and scrolls on.
            if (next != null && scale <= 1.01f) {
                item(key = "next") {
                    Box(Modifier.fillMaxWidth().height(with(density) { viewport.height.toDp() })) {
                        NextChapterCard(
                            next = next,
                            seriesName = state.document.seriesName,
                            direction = state.settings.direction,
                            visible = cardShown,
                            onCenterTap = onCenterTap,
                            shownRows = ::cardRowsShown,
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
