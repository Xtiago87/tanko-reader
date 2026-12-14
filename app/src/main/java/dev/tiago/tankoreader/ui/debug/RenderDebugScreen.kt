package dev.tiago.tankoreader.ui.debug

import android.content.ContentResolver
import android.net.Uri
import android.os.Debug
import android.provider.OpenableColumns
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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.reader.ImmersiveSystemBars
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Hidden engine test screen (Phase 3): opens any PDF and shows render metrics. */
@Composable
fun RenderDebugRoute(onBack: () -> Unit, viewModel: RenderDebugViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val stats by viewModel.metrics.stats.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { context.contentResolver.displayName(uri) }
                viewModel.open(uri, name)
            }
        }
    }
    ReaderTheme {
        RenderDebugScreen(
            state = state,
            stats = stats,
            metrics = viewModel.metrics,
            onOpen = { picker.launch(arrayOf("application/pdf")) },
            onRtlChange = viewModel::setRtl,
            onCoverChange = viewModel::setCoverPages,
            onBack = onBack,
        )
    }
}

@Composable
fun RenderDebugScreen(
    state: RenderDebugUiState,
    stats: RenderStats,
    metrics: RenderMetrics,
    onOpen: () -> Unit,
    onRtlChange: (Boolean) -> Unit,
    onCoverChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ImmersiveSystemBars()
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    val document = state.document

    Box(modifier.fillMaxSize().background(TankoTheme.colors.readerBackground)) {
        when (document) {
            is DocumentState.Ready -> {
                val pagerState = key(document) {
                    rememberPagerState { document.document.pageCount }
                }
                DebugPdfPager(
                    document = document.document,
                    pagerState = pagerState,
                    metrics = metrics,
                    rtl = state.rtl,
                    coverPages = state.coverPages,
                    onTapCenter = { controlsVisible = !controlsVisible },
                )
                if (controlsVisible) {
                    MetricsPanel(
                        fileName = document.fileName,
                        page = pagerState.currentPage + 1,
                        pageCount = document.document.pageCount,
                        stats = stats,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
            DocumentState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            DocumentState.Empty -> CenterMessage(stringResource(R.string.debug_empty), Modifier.align(Alignment.Center))
            is DocumentState.Error -> CenterMessage(
                text = stringResource(
                    when (document.reason) {
                        ErrorReason.PASSWORD -> R.string.debug_error_password
                        ErrorReason.CORRUPTED -> R.string.debug_error_corrupted
                        ErrorReason.UNREADABLE -> R.string.debug_error_unreadable
                    },
                ),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (controlsVisible || document !is DocumentState.Ready) {
            TopControls(state, onOpen, onRtlChange, onCoverChange, onBack)
        }
    }
}

@Composable
private fun TopControls(
    state: RenderDebugUiState,
    onOpen: () -> Unit,
    onRtlChange: (Boolean) -> Unit,
    onCoverChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TankoTheme.colors.readerScrim)
            .safeDrawingPadding()
            .padding(bottom = Spacing.space2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.debug_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onOpen, modifier = Modifier.padding(end = Spacing.space4)) {
                Text(stringResource(R.string.debug_open_pdf))
            }
        }
        Row(
            modifier = Modifier.padding(horizontal = Spacing.space4),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LabeledSwitch(stringResource(R.string.debug_rtl), state.rtl, onRtlChange)
            LabeledSwitch(stringResource(R.string.debug_cover_pages), state.coverPages, onCoverChange)
        }
    }
}

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun CenterMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(Spacing.space6),
    )
}

/** Process memory, sampled once a second off the main thread. */
private data class MemorySample(val javaHeapMb: Double = 0.0, val nativeHeapMb: Double = 0.0, val pssMb: Double = 0.0)

@Composable
private fun rememberMemorySample(): MemorySample {
    val sample by produceState(MemorySample()) {
        while (true) {
            value = withContext(Dispatchers.Default) {
                val runtime = Runtime.getRuntime()
                val info = Debug.MemoryInfo().also(Debug::getMemoryInfo)
                MemorySample(
                    javaHeapMb = (runtime.totalMemory() - runtime.freeMemory()).toMb(),
                    nativeHeapMb = Debug.getNativeHeapAllocatedSize().toMb(),
                    pssMb = info.totalPss / KB_PER_MB,
                )
            }
            delay(MEMORY_SAMPLE_MS)
        }
    }
    return sample
}

@Composable
private fun MetricsPanel(fileName: String, page: Int, pageCount: Int, stats: RenderStats, modifier: Modifier = Modifier) {
    val memory = rememberMemorySample()
    val lines = listOf(
        stringResource(R.string.debug_metric_engine),
        stringResource(R.string.debug_metric_file, fileName, page, pageCount),
        stringResource(
            R.string.debug_metric_render,
            stats.averagePageMillis.fmt(),
            stats.pageRenders,
            (stats.lastPageRenderNanos / NANOS_PER_MS).fmt(),
            (stats.maxPageRenderNanos / NANOS_PER_MS).fmt(),
        ),
        stringResource(R.string.debug_metric_zoom, stats.averageZoomMillis.fmt(), stats.zoomRenders, stats.zoomTileBytes.toMb().fmt()),
        stringResource(
            R.string.debug_metric_window,
            stats.windowPages.joinToString(",") { (it + 1).toString() },
            stats.windowBytes.toMb().fmt(),
        ),
        stringResource(R.string.debug_metric_memory, memory.javaHeapMb.fmt(), memory.nativeHeapMb.fmt(), memory.pssMb.fmt()),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TankoTheme.colors.readerScrim)
            .safeDrawingPadding()
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        verticalArrangement = Arrangement.spacedBy(Spacing.space1),
    ) {
        lines.forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** OpenableColumns.DISPLAY_NAME of a picked document, or null if the provider has none. */
private fun ContentResolver.displayName(uri: Uri): String? = try {
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
} catch (_: SecurityException) {
    null
}

private fun Long.toMb(): Double = this / BYTES_PER_MB
private fun Double.fmt(): String = String.format(Locale.ROOT, "%.1f", this)

private const val BYTES_PER_MB = 1024.0 * 1024.0
private const val KB_PER_MB = 1024.0
private const val NANOS_PER_MS = 1_000_000.0
private const val MEMORY_SAMPLE_MS = 1_000L

@TankoPreviews
@Composable
private fun RenderDebugScreenEmptyPreview() {
    TankoReaderTheme {
        ReaderTheme {
            RenderDebugScreen(
                state = RenderDebugUiState(),
                stats = RenderStats(),
                metrics = RenderMetrics(),
                onOpen = {},
                onRtlChange = {},
                onCoverChange = {},
                onBack = {},
            )
        }
    }
}
