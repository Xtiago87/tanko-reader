package dev.tiago.tankoreader.ui.folders

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.PlaceholderNote
import dev.tiago.tankoreader.ui.components.PlaceholderScaffold
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

@Composable
fun LibraryFoldersScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    PlaceholderScaffold(
        title = { Text(stringResource(R.string.folders_title)) },
        onBack = onBack,
        modifier = modifier,
    ) {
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
    TankoReaderTheme { LibraryFoldersScreen(onBack = {}) }
}
