package dev.tiago.tankoreader.ui.debug

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme

const val DEBUG_PAGER_TAG = "renderer_debug_pager"
private const val BYTES_PER_MB = 1024.0 * 1024.0

/**
 * Phase 3 debug reader for the rendering engine (debug builds only, long-press "Séries" in the
 * library): one page per screen, RTL option, preload window, zoom re-render and live metrics.
 * [onPagerState] exposes the pager to the instrumented page-flip test.
 */
@Composable
fun RendererDebugScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RendererDebugViewModel = hiltViewModel(),
    onPagerState: (PagerState) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val failed by viewModel.failedPages.collectAsStateWithLifecycle()
    val overlay by viewModel.zoomOverlay.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.open(uri)
    }
    ReaderTheme {
        RendererDebugContent(
            state = state,
            pages = pages,
            failedPages = failed,
            overlay = overlay,
            metrics = { metrics },
            onBack = onBack,
            onPickFile = { picker.launch(arrayOf("application/pdf")) },
            onRtlChange = viewModel::setRtl,
            onCoverChange = viewModel::setCoverPages,
            onViewportChanged = viewModel::onViewportChanged,
            onPageChanged = viewModel::onPageChanged,
            onZoomSettled = viewModel::onZoomSettled,
            onPagerState = onPagerState,
            modifier = modifier,
        )
    }
}

@Composable
private fun RendererDebugContent(
    state: RendererDebugUiState,
    pages: Map<Int, Bitmap>,
    failedPages: Set<Int>,
    overlay: ZoomOverlay?,
    metrics: () -> RenderMetrics,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onRtlChange: (Boolean) -> Unit,
    onCoverChange: (Boolean) -> Unit,
    onViewportChanged: (PixelSize) -> Unit,
    onPageChanged: (Int) -> Unit,
    onZoomSettled: (page: Int, displayed: PixelSize, scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    onPagerState: (PagerState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TankoTheme.colors.readerBackground)
            .safeDrawingPadding(),
    ) {
        DebugTopBar(state, onBack, onPickFile, onRtlChange, onCoverChange)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { onViewportChanged(PixelSize(it.width, it.height)) },
            contentAlignment = Alignment.Center,
        ) {
            val viewport = state.viewport
            when {
                state.loading -> CircularProgressIndicator()
                state.error != null -> CenteredMessage(state.error.messageRes())
                state.pageCount == 0 || viewport == null -> CenteredMessage(R.string.debug_renderer_empty)
                else -> key(state.documentKey) {
                    val pagerState = rememberPagerState { state.pageCount }
                    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
                    LaunchedEffect(pagerState) {
                        onPagerState(pagerState)
                        snapshotFlow { pagerState.currentPage }.collect { page ->
                            zoom = 1f
                            latestOnPageChanged(page)
                        }
                    }
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = state.rtl,
                        userScrollEnabled = zoom <= 1f,
                        beyondViewportPageCount = 0,
                        key = { it },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(DEBUG_PAGER_TAG),
                    ) { page ->
                        val bitmap = pages[page]
                        when {
                            bitmap != null -> ZoomablePage(
                                bitmap = bitmap,
                                viewport = viewport,
                                overlay = overlay?.takeIf { it.page == page },
                                covered = state.coverPages,
                                onZoomChanged = { if (page == pagerState.currentPage) zoom = it },
                                onZoomSettled = { displayed, scale, x, y -> onZoomSettled(page, displayed, scale, x, y) },
                            )
                            page in failedPages -> CenteredMessage(R.string.debug_renderer_page_error)
                            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    // Lambdas: page, zoom and metrics are read inside the panel, so their changes
                    // recompose only the panel and never the pager mid-swipe.
                    MetricsPanel(
                        state = state,
                        metrics = metrics,
                        currentPage = { pagerState.currentPage },
                        zoom = { zoom },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun DebugTopBar(
    state: RendererDebugUiState,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onRtlChange: (Boolean) -> Unit,
    onCoverChange: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = Spacing.space2)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = state.fileName ?: stringResource(R.string.debug_renderer_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onPickFile) { Text(stringResource(R.string.debug_renderer_open)) }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
            modifier = Modifier.padding(start = Spacing.space3, bottom = Spacing.space2),
        ) {
            LabeledSwitch(R.string.debug_renderer_rtl, state.rtl, onRtlChange)
            LabeledSwitch(R.string.debug_renderer_cover, state.coverPages, onCoverChange)
        }
    }
}

@Composable
private fun LabeledSwitch(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
        Switch(checked = checked, onCheckedChange = onChange)
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MetricsPanel(
    state: RendererDebugUiState,
    metrics: () -> RenderMetrics,
    currentPage: () -> Int,
    zoom: () -> Float,
    modifier: Modifier = Modifier,
) {
    val m = metrics()
    val viewport = state.viewport ?: PixelSize(0, 0)
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TankoTheme.colors.readerScrim)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        verticalArrangement = Arrangement.spacedBy(Spacing.space1),
    ) {
        val lines = listOf(
            stringResource(R.string.debug_metric_page, currentPage() + 1, state.pageCount, zoom()),
            stringResource(R.string.debug_metric_render, m.averageRenderMs, m.lastRenderMs, m.maxRenderMs, m.renderCount),
            stringResource(R.string.debug_metric_zoom, m.averageZoomMs, m.zoomCount),
            stringResource(R.string.debug_metric_open, m.openMs, state.pageCount, viewport.width, viewport.height),
            stringResource(
                R.string.debug_metric_memory,
                m.cachedBytes / BYTES_PER_MB,
                m.cachedPages,
                m.nativeHeapBytes / BYTES_PER_MB,
                m.javaHeapBytes / BYTES_PER_MB,
            ),
        )
        lines.forEach { Text(text = it, style = style, color = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun CenteredMessage(text: Int) {
    Box(Modifier.fillMaxSize().padding(Spacing.space6), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun DebugError.messageRes(): Int = when (this) {
    DebugError.PASSWORD -> R.string.debug_renderer_error_password
    DebugError.CORRUPTED -> R.string.debug_renderer_error_corrupted
    DebugError.UNREADABLE -> R.string.debug_renderer_error_unreadable
}

@TankoPreviews
@Composable
private fun RendererDebugEmptyPreview() {
    TankoReaderTheme {
        ReaderTheme {
            RendererDebugContent(
                state = RendererDebugUiState(viewport = PixelSize(1080, 1800)),
                pages = emptyMap(),
                failedPages = emptySet(),
                overlay = null,
                metrics = { RenderMetrics() },
                onBack = {},
                onPickFile = {},
                onRtlChange = {},
                onCoverChange = {},
                onViewportChanged = {},
                onPageChanged = {},
                onZoomSettled = { _, _, _, _, _ -> },
                onPagerState = {},
            )
        }
    }
}

@TankoPreviews
@Composable
private fun RendererDebugErrorPreview() {
    TankoReaderTheme {
        ReaderTheme {
            RendererDebugContent(
                state = RendererDebugUiState(error = DebugError.PASSWORD),
                pages = emptyMap(),
                failedPages = emptySet(),
                overlay = null,
                metrics = { RenderMetrics() },
                onBack = {},
                onPickFile = {},
                onRtlChange = {},
                onCoverChange = {},
                onViewportChanged = {},
                onPageChanged = {},
                onZoomSettled = { _, _, _, _, _ -> },
                onPagerState = {},
            )
        }
    }
}
