package dev.tiago.tankoreader.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.components.PlaceholderNote
import dev.tiago.tankoreader.ui.components.PlaceholderScaffold
import dev.tiago.tankoreader.ui.components.PrimaryButton
import dev.tiago.tankoreader.ui.components.SecondaryButton
import dev.tiago.tankoreader.ui.components.SettingsIconButton
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.components.Wordmark
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

/**
 * Library placeholder. Layout is chosen by window size class (never "is tablet"):
 * expanded width shows the two-pane outline (series list | detail).
 */
@Composable
fun LibraryScreen(
    onOpenGroup: () -> Unit,
    onOpenSeries: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val expanded = sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

    PlaceholderScaffold(
        title = { Wordmark() },
        actions = { SettingsIconButton(onClick = onOpenSettings) },
        modifier = modifier,
    ) {
        Overline(stringResource(R.string.library_overline_series))
        PlaceholderNote()
        if (expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
                PanePlaceholder(R.string.library_pane_list, Modifier.width(400.dp))
                PanePlaceholder(R.string.library_pane_detail, Modifier.weight(1f))
            }
        }
        PrimaryButton(text = R.string.library_sample_series, onClick = onOpenSeries)
        SecondaryButton(text = R.string.library_sample_group, onClick = onOpenGroup)
    }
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
    TankoReaderTheme { LibraryScreen(onOpenGroup = {}, onOpenSeries = {}, onOpenSettings = {}) }
}
