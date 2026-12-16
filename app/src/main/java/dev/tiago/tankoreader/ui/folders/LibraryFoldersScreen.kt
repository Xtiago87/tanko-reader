package dev.tiago.tankoreader.ui.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.ui.components.CenteredContentColumn
import dev.tiago.tankoreader.ui.components.PlaceholderNote
import dev.tiago.tankoreader.ui.components.PlaceholderScaffold
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

/** Compact and medium: own screen with back (12a, 13a). Owner: #13. */
@Composable
fun LibraryFoldersScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSection: (rootId: Long) -> Unit,
    modifier: Modifier = Modifier,
    sections: List<LibrarySection> = emptyList(),
) {
    // Wide windows: rail with "Ajustes" active (mockup 13a), content in the ~640 dp column.
    RailLayout(
        selected = RailDestination.SETTINGS,
        onOpenSettings = onOpenSettings,
        sections = sections,
        onOpenSection = onOpenSection,
        modifier = modifier,
    ) {
        CenteredContentColumn {
            PlaceholderScaffold(
                title = { Text(stringResource(R.string.folders_title)) },
                onBack = onBack,
            ) {
                LibraryFoldersPane()
            }
        }
    }
}

/**
 * Contract (Phase 4): the folder list itself — add, remove with confirmation, reorder by drag,
 * direction chip per folder. Stateful (gets its own ViewModel with [LibraryFoldersUiState]) so it
 * can be embedded as is:
 * - by [LibraryFoldersScreen] (compact / medium);
 * - by Settings in the expanded detail pane, next to the settings list (mockup 13b, #15).
 *
 * Owner: #13. The signature is shared; keep it, or agree a change with #15.
 */
@Composable
fun LibraryFoldersPane(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        Text(
            text = stringResource(R.string.folders_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaceholderNote()
    }
}

@TankoPreviews
@Composable
private fun LibraryFoldersScreenPreview() {
    TankoReaderTheme { LibraryFoldersScreen(onBack = {}, onOpenSettings = {}, onOpenSection = {}) }
}
