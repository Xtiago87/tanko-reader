package dev.tiago.tankoreader.ui.series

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

// Placeholder ID until the series screen is built (#13).
private const val SAMPLE_DOCUMENT_ID = 1L

@Composable
fun SeriesScreen(
    folderId: Long,
    onOpenChapter: (documentId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScaffold(
        title = { Text(stringResource(R.string.series_title)) },
        onBack = onBack,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.series_title) + " #$folderId",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.series_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaceholderNote()
        PrimaryButton(text = R.string.series_read_chapter, onClick = { onOpenChapter(SAMPLE_DOCUMENT_ID) })
    }
}

@TankoPreviews
@Composable
private fun SeriesScreenPreview() {
    TankoReaderTheme { SeriesScreen(folderId = 2, onOpenChapter = {}, onBack = {}) }
}
