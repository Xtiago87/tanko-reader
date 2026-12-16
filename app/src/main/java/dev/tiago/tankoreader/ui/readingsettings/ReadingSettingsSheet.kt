package dev.tiago.tankoreader.ui.readingsettings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.PlaceholderNote
import dev.tiago.tankoreader.ui.theme.Spacing

/**
 * Contract (Phase 4): the "Leitura" bottom sheet (mockup 07): direction, mode and fit for this
 * series, "Travar orientação" (global), section default and "Restaurar". Stateful: it gets its own
 * ViewModel over ReadingSettingsRepository + UserPreferencesRepository, so callers only pass the
 * series id. Opened by the reader's tune button (#14) and the series screen's tune button (#13).
 *
 * Owner: #15. The signature is shared; keep it, or agree a change with #13 and #14.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingSettingsSheet(
    seriesFolderId: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.padding(Spacing.space6)) {
            Text(
                text = stringResource(R.string.reading_settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            PlaceholderNote(Modifier.padding(top = Spacing.space4))
        }
    }
}
