package dev.tiago.tankoreader.ui.group

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.PlaceholderNote
import dev.tiago.tankoreader.ui.components.PlaceholderScaffold
import dev.tiago.tankoreader.ui.components.PrimaryButton
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

// Placeholder ID until the group screen is built (#13).
private const val SAMPLE_SERIES_ID = 2L

@Composable
fun GroupScreen(
    folderId: Long,
    /** A group can contain other groups (any depth, AGENTS.md §4.5). */
    onOpenGroup: (folderId: Long) -> Unit,
    onOpenSeries: (folderId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScaffold(
        title = { Text(stringResource(R.string.group_title)) },
        onBack = onBack,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.group_title) + " #$folderId",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.group_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaceholderNote()
        PrimaryButton(text = R.string.library_sample_series, onClick = { onOpenSeries(SAMPLE_SERIES_ID) })
    }
}

@TankoPreviews
@Composable
private fun GroupScreenPreview() {
    TankoReaderTheme { GroupScreen(folderId = 1, onOpenGroup = {}, onOpenSeries = {}, onBack = {}) }
}
