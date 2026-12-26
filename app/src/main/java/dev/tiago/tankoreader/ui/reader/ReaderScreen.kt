package dev.tiago.tankoreader.ui.reader

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.reader.ChapterNavigation
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.readingsettings.ReadingSettingsSheet
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTheme
import java.util.WeakHashMap
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Fade of the reader controls (design-tokens §7). */
private const val CONTROLS_FADE_MS = 150

/**
 * Reader (mockups 05, 06, 07, 07b, 09b): always black and immersive. A tap in the middle shows the
 * controls; edge taps and swipes turn pages (mirrored in RTL); paged or vertical (webtoon) reading.
 */
@Composable
fun ReaderScreen(
    documentId: Long,
    /** Opens another chapter in place of this one (next chapter). */
    onOpenChapter: (documentId: Long) -> Unit,
    /** The same, from "Pular para cap. N" on the error screen, which may still be coming in. */
    onSkipToChapter: (documentId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lockOrientation by viewModel.lockOrientation.collectAsStateWithLifecycle()
    // Applies to the whole reader (loading, error, ready), not only to an open chapter. On large
    // screens the system ignores orientation requests: no option and no request at all there.
    val lockAvailable = orientationLockAvailable()
    if (lockAvailable) OrientationLock(lockOrientation)
    // One owner of the system bars for the whole reader (loading, error, ready), so switching state
    // never hands the decision back to a reader that is leaving: hidden while loading, shown on the
    // error screen, shown with the controls once open.
    var controlsVisible by rememberSaveable { mutableStateOf(false) }
    ImmersiveSystemBars(
        showBars = when (state) {
            ReaderUiState.Loading -> false
            is ReaderUiState.Error -> true
            is ReaderUiState.Ready -> controlsVisible
        },
        // The app's theme: ReaderTheme, always dark, starts below.
        lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f,
    )
    ReaderTheme {
        when (val current = state) {
            ReaderUiState.Loading -> Box(modifier.fillMaxSize().background(TankoTheme.colors.readerBackground))
            is ReaderUiState.Error -> {
                ReaderErrorContent(
                    error = current.error,
                    document = current.document,
                    onOpenNext = onSkipToChapter,
                    onBack = onBack,
                    modifier = modifier,
                )
            }
            is ReaderUiState.Ready -> {
                val pages by viewModel.loader.pages.collectAsStateWithLifecycle()
                val failed by viewModel.loader.failed.collectAsStateWithLifecycle()
                val overlay by viewModel.loader.overlay.collectAsStateWithLifecycle()
                val sizes by viewModel.loader.sizes.collectAsStateWithLifecycle()
                val stripOverlay by viewModel.loader.stripOverlay.collectAsStateWithLifecycle()
                ReaderReadyContent(
                    state = current,
                    pages = pages,
                    failed = failed,
                    overlay = overlay,
                    sizes = sizes,
                    stripOverlay = stripOverlay,
                    savedTransform = viewModel::savedTransform,
                    callbacks = ReaderCallbacks(
                        onSpecChanged = viewModel.loader::setSpec,
                        onPageChanged = viewModel::onPageChanged,
                        onTargetPage = viewModel.loader::setTargetPage,
                        onShownPages = viewModel.loader::setShownPages,
                        onNextCardInUse = viewModel::onNextCardInUse,
                        onTransformStarted = viewModel::onTransformStarted,
                        onTransformSettled = viewModel::onTransformSettled,
                        onTransformRestored = viewModel::onTransformRestored,
                        onStripZoom = viewModel.loader::onStripZoom,
                        onVisiblePages = viewModel.loader::setVisiblePages,
                        onRetryPage = viewModel::retryPage,
                        onOpenChapter = onOpenChapter,
                        onBack = onBack,
                        onToggleDirection = viewModel::toggleDirection,
                        onCycleFit = viewModel::cycleFit,
                        onToggleVertical = viewModel::toggleVertical,
                        onToggleOrientationLock = viewModel::toggleOrientationLock,
                    ),
                    modifier = modifier,
                    orientationLockAvailable = lockAvailable,
                    onControlsVisibleChanged = { controlsVisible = it },
                )
            }
        }
    }
}

/** Everything the ready reader can ask for; grouped so previews can pass no-ops. */
class ReaderCallbacks(
    val onSpecChanged: (PageSpec) -> Unit = {},
    val onPageChanged: (index: Int) -> Unit = {},
    /** Paged mode: the page the pager is going to (a page-turn animation's target, then the settled page). */
    val onTargetPage: (index: Int) -> Unit = {},
    /** Paged mode: the pages the pager draws right now (during an animation, the ones it passes over). */
    val onShownPages: (IntRange) -> Unit = {},
    /** The reader started going to the "Próximo" card (true) or left it (false). */
    val onNextCardInUse: (Boolean) -> Unit = {},
    val onTransformStarted: (page: Int) -> Unit = {},
    val onTransformSettled: (page: Int, PageTransform) -> Unit = { _, _ -> },
    val onTransformRestored: (page: Int, PageTransform) -> Unit = { _, _ -> },
    val onStripZoom: (StripView?, List<StripItem>) -> Unit = { _, _ -> },
    val onVisiblePages: (IntRange) -> Unit = {},
    val onRetryPage: (page: Int) -> Unit = {},
    val onOpenChapter: (documentId: Long) -> Unit = {},
    val onBack: () -> Unit = {},
    val onToggleDirection: () -> Unit = {},
    val onCycleFit: () -> Unit = {},
    val onToggleVertical: () -> Unit = {},
    val onToggleOrientationLock: () -> Unit = {},
)

/** The two ways a tap or the slider moves through the chapter, for paged and vertical reading. */
internal interface ReaderNavigator {
    fun previous()
    fun next()
    fun seek(page: Int)

    /**
     * True while the reader animates on its own (a page turn from a tap, or the settle after a
     * swipe) and does not take touches itself: the tap layer above handles them, so a touch never
     * stops the animation halfway and loses the tap (visual QA of PR #39).
     */
    val animating: Boolean get() = false
}

@Composable
fun ReaderReadyContent(
    state: ReaderUiState.Ready,
    pages: Map<Int, PageImage>,
    failed: Set<Int>,
    overlay: ZoomOverlay?,
    sizes: Map<Int, PageSize>,
    savedTransform: (page: Int) -> PageTransform?,
    callbacks: ReaderCallbacks,
    modifier: Modifier = Modifier,
    stripOverlay: StripOverlay? = null,
    initialControlsVisible: Boolean = false,
    /** False on large screens, where "Travar orientação" is hidden ([OrientationLockSupport]). */
    orientationLockAvailable: Boolean = true,
    /** The controls were shown or hidden (the system bars follow them, see [ReaderScreen]). */
    onControlsVisibleChanged: (Boolean) -> Unit = {},
) {
    var controlsVisible by rememberSaveable { mutableStateOf(initialControlsVisible) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(PixelSize(0, 0)) }
    val settings = state.settings
    val rtl = settings.direction == ReadingDirection.RTL
    val vertical = settings.mode == ReadingMode.VERTICAL
    val next = state.document.next
    val latestCallbacks by rememberUpdatedState(callbacks)
    val openNext = { next?.let { latestCallbacks.onOpenChapter(it.documentId) } ?: Unit }

    val latestControlsVisibleChanged by rememberUpdatedState(onControlsVisibleChanged)
    LaunchedEffect(controlsVisible) { latestControlsVisibleChanged(controlsVisible) }
    LaunchedEffect(viewport, settings.fit, vertical) {
        latestCallbacks.onSpecChanged(PageSpec(viewport, settings.fit, vertical))
    }

    var navigator by remember { mutableStateOf<ReaderNavigator?>(null) }
    val onCenterTap: () -> Unit = { controlsVisible = !controlsVisible }
    // Taps on the screen edges, measured on the screen (this layer never moves with the pages).
    val onEdgeTap: (Float) -> Unit = { x ->
        when (EdgeTaps.action(x, rtl)) {
            TapAction.PREVIOUS -> navigator?.previous()
            TapAction.NEXT -> navigator?.next()
            TapAction.CONTROLS -> onCenterTap()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TankoTheme.colors.readerBackground)
            .onSizeChanged { viewport = PixelSize(it.width, it.height) },
    ) {
        // One fixed layer owns the edge taps for the pager and the list (and the cards in them): the
        // zones stay put while a page slides by, and no tap is handled twice. The controls are siblings
        // of this layer, so their buttons near the edges are not taken for page turns.
        // The back gesture's strip on each side (gesture navigation; 0 with buttons). Paged mode only:
        // in vertical mode a drag there scrolls the strip and never turns a page sideways.
        val gestureInsets = WindowInsets.systemGestures
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        if (viewport.width > 0 && viewport.height > 0) Box(
            Modifier.fillMaxSize().edgeTaps(
                ownsSwipes = { navigator?.animating == true && !vertical },
                onSwipe = { dx -> if (EdgeTaps.swipeStep(dx, rtl) > 0) navigator?.next() else navigator?.previous() },
                systemGestureEdges = {
                    if (vertical) {
                        0f to 0f
                    } else {
                        gestureInsets.getLeft(density, layoutDirection).toFloat() to
                            gestureInsets.getRight(density, layoutDirection).toFloat()
                    }
                },
                onEdgeTap = onEdgeTap,
            ),
        ) {
            if (vertical) {
                VerticalReader(
                    state = state,
                    pages = pages,
                    failed = failed,
                    sizes = sizes,
                    viewport = viewport,
                    stripOverlay = stripOverlay,
                    onPageChanged = callbacks.onPageChanged,
                    onStripZoom = callbacks.onStripZoom,
                    onVisiblePages = callbacks.onVisiblePages,
                    onNextCardInUse = callbacks.onNextCardInUse,
                    onRetry = callbacks.onRetryPage,
                    onCenterTap = onCenterTap,
                    onOpenNext = openNext,
                    onNavigator = { navigator = it },
                )
            } else {
                PagedReader(
                    state = state,
                    pages = pages,
                    sizes = sizes,
                    failed = failed,
                    overlay = overlay,
                    viewport = viewport,
                    savedTransform = savedTransform,
                    callbacks = callbacks,
                    onCenterTap = onCenterTap,
                    onOpenNext = openNext,
                    onNavigator = { navigator = it },
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(CONTROLS_FADE_MS, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(CONTROLS_FADE_MS, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ReaderTopBar(
                seriesName = state.document.seriesName,
                chapterTitle = state.document.chapterTitle,
                onBack = callbacks.onBack,
                onOpenSettings = { showSettings = true },
            )
        }
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(CONTROLS_FADE_MS, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(CONTROLS_FADE_MS, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderBottomBar(
                page = state.currentPage,
                pageCount = state.pageCount,
                nextChapterTitle = next?.title,
                settings = settings,
                lockOrientation = state.lockOrientation.takeIf { orientationLockAvailable },
                onSeek = { navigator?.seek(it) },
                onOpenNext = openNext,
                onToggleDirection = callbacks.onToggleDirection,
                onCycleFit = callbacks.onCycleFit,
                onToggleVertical = callbacks.onToggleVertical,
                onToggleOrientationLock = callbacks.onToggleOrientationLock,
            )
        }
    }

    if (showSettings) {
        ReadingSettingsSheet(
            seriesFolderId = state.document.seriesFolderId,
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun PagedReader(
    state: ReaderUiState.Ready,
    pages: Map<Int, PageImage>,
    sizes: Map<Int, PageSize>,
    failed: Set<Int>,
    overlay: ZoomOverlay?,
    viewport: PixelSize,
    savedTransform: (page: Int) -> PageTransform?,
    callbacks: ReaderCallbacks,
    onCenterTap: () -> Unit,
    onOpenNext: () -> Unit,
    onNavigator: (ReaderNavigator) -> Unit,
) {
    val hasNext = state.document.next != null
    val count = ChapterNavigation.pagerCount(state.pageCount, hasNext)
    val pagerState = rememberPagerState(initialPage = state.currentPage) { count }
    val rtl = state.settings.direction == ReadingDirection.RTL
    val scope = rememberCoroutineScope()
    val latestOnPageChanged by rememberUpdatedState(callbacks.onPageChanged)
    val latestOnTargetPage by rememberUpdatedState(callbacks.onTargetPage)
    val latestOnShownPages by rememberUpdatedState(callbacks.onShownPages)
    val latestOnNextCardInUse by rememberUpdatedState(callbacks.onNextCardInUse)
    val latestOpenNext by rememberUpdatedState(onOpenNext)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { latestOnPageChanged(it) }
    }
    // Quick taps send the animation several pages ahead of what is on screen: pages are pre-loaded
    // around where it goes, not around the page it left (those in between are passed over).
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.distinctUntilChanged().collect { latestOnTargetPage(it) }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow {
            val drawn = pagerState.layoutInfo.visiblePagesInfo.map { it.index }
            if (drawn.isEmpty()) IntRange.EMPTY else drawn.min()..drawn.max()
        }.distinctUntilChanged().collect { latestOnShownPages(it) }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow {
            pagerState.targetPage == state.pageCount || pagerState.layoutInfo.visiblePagesInfo.any { it.index == state.pageCount }
        }.distinctUntilChanged().collect { latestOnNextCardInUse(it) }
    }
    DisposableEffect(pagerState) { onDispose { latestOnNextCardInUse(false) } }
    // Vertical mode has no pager: the pages it left on screen must not stay pinned.
    DisposableEffect(pagerState) { onDispose { latestOnShownPages(IntRange.EMPTY) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(pagerState, hasNext, lifecycle) {
        openNextWhenSettledOnCard(
            onCard = snapshotFlow { ChapterNavigation.isNextCard(pagerState.settledPage, state.pageCount, hasNext) },
            // A swipe or the animation of an edge tap: settledPage is still the card while it runs.
            moving = snapshotFlow { pagerState.isScrollInProgress },
            resumed = lifecycle.resumed(),
            openNext = { latestOpenNext() },
        )
    }
    // While the pager animates without a finger on it (a tap's page turn, the settle after a swipe), it
    // takes no touches: a scrollable in motion starts a drag on the first touch (to stop it), which
    // swallowed the tap and snapped back. The tap layer above turns those touches into pages.
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    val animating by remember(pagerState) { derivedStateOf { pagerState.isScrollInProgress && !dragged } }
    LaunchedEffect(pagerState, count) {
        onNavigator(PagerNavigator(pagerState, count, isAnimating = { animating }) { block -> scope.launch { block() } })
    }

    HorizontalPager(
        state = pagerState,
        userScrollEnabled = !animating,
        // Page 0 on the reading's start in any app language (an RTL layout already mirrors the pager).
        reverseLayout = ReadingSides(state.settings.direction, LocalLayoutDirection.current).pagerReverseLayout,
        beyondViewportPageCount = 1,
        key = { it },
        modifier = Modifier.fillMaxSize(),
    ) { index ->
        if (ChapterNavigation.isNextCard(index, state.pageCount, hasNext)) {
            NextChapterCard(
                next = state.document.next ?: return@HorizontalPager,
                seriesName = state.document.seriesName,
                direction = state.settings.direction,
                visible = pagerState.settledPage == index,
                onCenterTap = onCenterTap,
            )
        } else {
            ReaderPage(
                image = pages[index],
                failed = index in failed,
                overlay = overlay?.takeIf { it.page == index },
                viewport = viewport,
                rtl = rtl,
                restore = { savedTransform(index) },
                isCurrent = pagerState.settledPage == index,
                onTransformStarted = { callbacks.onTransformStarted(index) },
                onTransformSettled = { callbacks.onTransformSettled(index, it) },
                onTransformRestored = { callbacks.onTransformRestored(index, it) },
                onCenterTap = onCenterTap,
                onRetry = { callbacks.onRetryPage(index) },
                // Pages not measured yet take the first page's size: chapters rarely mix page sizes.
                expectedLayout = (sizes[index] ?: sizes[0])?.let { PageLayout.fitSize(it, viewport, state.settings.fit) },
            )
        }
    }
}

private class PagerNavigator(
    private val pagerState: PagerState,
    private val count: Int,
    private val isAnimating: () -> Boolean,
    private val launch: (suspend () -> Unit) -> Unit,
) : ReaderNavigator {
    override val animating: Boolean get() = isAnimating()

    // Quick taps in a row: each one turns a page, counted from where the running animation goes.
    private val taps = PageTapQueue()

    override fun previous() = step(-1)
    override fun next() = step(1)

    override fun seek(page: Int) {
        taps.reset()
        if (page !in 0 until count || page == pagerState.currentPage) return
        launch { pagerState.scrollToPage(page) }
    }

    private fun step(delta: Int) {
        // During the settle after a swipe, count from the page it settles on, not the one half on screen.
        val from = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
        val target = taps.target(from, delta, count) ?: return
        launch {
            try {
                pagerState.animateScrollToPage(target)
            } finally {
                // Done, or stopped by the next tap or a swipe.
                taps.finished(target)
            }
        }
    }
}

/** One system bars registry per activity: readers that overlap during a chapter change share it. */
private val systemBars = WeakHashMap<Activity, SystemBarsRequests>()

/**
 * Hides status and navigation bars while reading; shows them with the controls; restores them on
 * exit. The newest reader on screen decides ([SystemBarsRequests]): the chapter being left never
 * shows the bars over the next one.
 *
 * The reader is black in both themes, so the icons on the bars are light while it is open; on exit
 * they go back to dark if the app is [lightTheme].
 */
@Composable
private fun ImmersiveSystemBars(showBars: Boolean, lightTheme: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val activity = LocalActivity.current ?: return
    val window = activity.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    val owner = remember { Any() }
    val requests = remember(activity) { systemBars.getOrPut(activity) { SystemBarsRequests() } }
    fun apply(show: Boolean) {
        if (show) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    fun darkIcons(dark: Boolean) {
        controller.isAppearanceLightStatusBars = dark
        controller.isAppearanceLightNavigationBars = dark
    }
    DisposableEffect(controller, owner) {
        darkIcons(false)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            apply(requests.release(owner))
            if (requests.isEmpty) darkIcons(lightTheme)
        }
    }
    LaunchedEffect(controller, owner, showBars) {
        apply(requests.update(owner, showBars))
    }
}

/** Whether "Travar orientação" can work on this display (phones); see [OrientationLockSupport]. */
@Composable
private fun orientationLockAvailable(): Boolean {
    val activity = LocalActivity.current ?: return true
    val configuration = LocalConfiguration.current
    return remember(activity, configuration) { OrientationLockSupport.isAvailable(activity, configuration) }
}

/** One lock registry per activity: readers that overlap during a chapter change share it. */
private val orientationLocks = WeakHashMap<Activity, OrientationLocks>()

/** "Travar orientação" (global preference, AGENTS.md §5): keeps the reader in portrait ([OrientationLocks]). */
@Composable
private fun OrientationLock(locked: Boolean) {
    val activity = LocalActivity.current ?: return
    val owner = remember { Any() }
    val locks = remember(activity) { orientationLocks.getOrPut(activity) { OrientationLocks() } }
    DisposableEffect(activity, owner) {
        onDispose { activity.requestedOrientation = locks.release(owner) }
    }
    LaunchedEffect(activity, owner, locked) {
        activity.requestedOrientation = locks.update(owner, locked)
    }
}

// ---------- Previews (sample data; pages stay black without a document) ----------

private val PreviewDocument = ReaderDocument(
    documentId = 47,
    uri = "content://preview/cap47.pdf",
    seriesFolderId = 1,
    seriesName = "Lâmina do Vento",
    chapterTitle = "Cap 47",
    fileName = "cap 47.pdf",
    folderPath = "Mangá/Lâmina do Vento",
    sizeBytes = 19_293_798,
    startPage = 11,
    next = ChapterRef(documentId = 48, title = "Cap 48"),
    previous = ChapterRef(documentId = 46, title = "Cap 46"),
)

@TankoPreviews
@Composable
private fun ReaderControlsRtlPreview() {
    TankoReaderTheme {
        ReaderTheme {
            ReaderReadyContent(
                state = ReaderUiState.Ready(
                    document = PreviewDocument,
                    pageCount = 38,
                    currentPage = 11,
                    settings = ReadingSettings(direction = ReadingDirection.RTL),
                    lockOrientation = false,
                ),
                pages = emptyMap(),
                failed = emptySet(),
                overlay = null,
                sizes = emptyMap(),
                savedTransform = { null },
                callbacks = ReaderCallbacks(),
                initialControlsVisible = true,
            )
        }
    }
}

@TankoPreviews
@Composable
private fun ReaderControlsLtrPreview() {
    TankoReaderTheme {
        ReaderTheme {
            ReaderReadyContent(
                state = ReaderUiState.Ready(
                    document = PreviewDocument,
                    pageCount = 38,
                    currentPage = 11,
                    settings = ReadingSettings(direction = ReadingDirection.LTR, mode = ReadingMode.VERTICAL),
                    lockOrientation = true,
                ),
                pages = emptyMap(),
                failed = setOf(11),
                overlay = null,
                sizes = emptyMap(),
                savedTransform = { null },
                callbacks = ReaderCallbacks(),
                initialControlsVisible = true,
            )
        }
    }
}

@TankoPreviews
@Composable
private fun ReaderErrorPreview() {
    TankoReaderTheme {
        ReaderTheme {
            ReaderErrorContent(
                error = ReaderError.CORRUPTED,
                document = PreviewDocument.copy(chapterTitle = "Cap 49", fileName = "cap 49.pdf", next = ChapterRef(50, "Cap 50")),
                onOpenNext = {},
                onBack = {},
            )
        }
    }
}
