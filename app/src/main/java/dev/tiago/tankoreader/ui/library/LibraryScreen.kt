package dev.tiago.tankoreader.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.components.PlaceholderNote
import dev.tiago.tankoreader.ui.components.PlaceholderScaffold
import dev.tiago.tankoreader.ui.components.PrimaryButton
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.components.SecondaryButton
import dev.tiago.tankoreader.ui.components.SettingsIconButton
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.components.Wordmark
import dev.tiago.tankoreader.ui.components.usesNavigationRail
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

const val RENDERER_DEBUG_ENTRY_TAG = "renderer_debug_entry"

// Placeholder IDs until the library screens are built (#13).
private const val SAMPLE_GROUP_ID = 1L
private const val SAMPLE_SERIES_ID = 2L

/**
 * Library placeholder. Layout is chosen by window size class (never "is tablet"):
 * compact = app bar with wordmark and settings; medium = navigation rail + 1 pane (mockup 02a);
 * expanded = rail + the two-pane outline, series list | detail (mockup 02b).
 */
@Composable
fun LibraryScreen(
    onOpenGroup: (folderId: Long) -> Unit,
    onOpenSeries: (folderId: Long) -> Unit,
    onOpenChapter: (documentId: Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibraryFolders: () -> Unit,
    modifier: Modifier = Modifier,
    // Debug-only entry (long press on "Séries"); #14 moves the debug screen to src/debug but keeps this parameter.
    onOpenRendererDebug: (() -> Unit)? = null,
) {
    if (!usesNavigationRail()) {
        PlaceholderScaffold(
            title = { Wordmark() },
            actions = { SettingsIconButton(onClick = onOpenSettings) },
            modifier = modifier,
        ) {
            LibraryPlaceholderContent(onOpenGroup, onOpenSeries, onOpenRendererDebug, wide = false, expanded = false)
        }
        return
    }
    val expanded = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    RailLayout(selected = RailDestination.LIBRARY, onOpenSettings = onOpenSettings, modifier = modifier) {
        // .main in 02a: padding 24 top, 16 start, 32 end.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.space4, top = Spacing.space6, end = Spacing.space8),
            verticalArrangement = Arrangement.spacedBy(Spacing.space4),
        ) {
            LibraryPlaceholderContent(onOpenGroup, onOpenSeries, onOpenRendererDebug, wide = true, expanded = expanded)
        }
    }
}

@Composable
private fun LibraryPlaceholderContent(
    onOpenGroup: (Long) -> Unit,
    onOpenSeries: (Long) -> Unit,
    onOpenRendererDebug: (() -> Unit)?,
    wide: Boolean,
    expanded: Boolean,
) {
    // Hidden entry to the Phase 3 renderer debug screen: long-press "Séries" (debug builds only).
    val overlineModifier = if (onOpenRendererDebug != null) {
        Modifier
            .testTag(RENDERER_DEBUG_ENTRY_TAG)
            .pointerInput(onOpenRendererDebug) { detectTapGestures(onLongPress = { onOpenRendererDebug() }) }
    } else {
        Modifier
    }
    Overline(stringResource(R.string.library_overline_series), overlineModifier)
    PlaceholderNote()
    if (expanded) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
            PanePlaceholder(R.string.library_pane_list, Modifier.width(400.dp))
            PanePlaceholder(R.string.library_pane_detail, Modifier.weight(1f))
        }
    }
    PrimaryButton(text = R.string.library_sample_series, onClick = { onOpenSeries(SAMPLE_SERIES_ID) }, fillWidth = !wide)
    SecondaryButton(text = R.string.library_sample_group, onClick = { onOpenGroup(SAMPLE_GROUP_ID) }, fillWidth = !wide)
}

@Composable
private fun PanePlaceholder(label: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(160.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
            .padding(Spacing.space4),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@TankoPreviews
@Composable
private fun LibraryScreenPreview() {
    TankoReaderTheme {
        LibraryScreen(onOpenGroup = {}, onOpenSeries = {}, onOpenChapter = {}, onOpenSettings = {}, onOpenLibraryFolders = {})
    }
}
