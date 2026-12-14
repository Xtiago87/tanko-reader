package dev.tiago.tankoreader.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.components.PlaceholderScaffold
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTheme
import dev.tiago.tankoreader.ui.theme.isDynamicAccentSupported

@Composable
fun SettingsRoute(
    onOpenLibraryFolders: () -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        showDynamicAccent = isDynamicAccentSupported,
        onOpenLibraryFolders = onOpenLibraryFolders,
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicAccentChange = viewModel::setDynamicAccent,
        onBack = onBack,
    )
}

/** Settings items approved in design-tokens.md, section 8, in this order. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    showDynamicAccent: Boolean,
    onOpenLibraryFolders: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicAccentChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScaffold(
        title = { Text(stringResource(R.string.settings_title)) },
        onBack = onBack,
        modifier = modifier,
    ) {
        Overline(stringResource(R.string.settings_section_library))
        SettingRow(
            title = R.string.settings_library_folders,
            subtitle = stringResource(R.string.settings_library_folders_subtitle),
            icon = R.drawable.ic_folder,
            onClick = onOpenLibraryFolders,
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = TankoTheme.colors.onSurfaceFaint,
                )
            },
        )
        SettingRow(
            title = R.string.settings_rescan,
            subtitle = stringResource(R.string.settings_rescan_subtitle),
        )

        Overline(stringResource(R.string.settings_section_appearance))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
            Text(
                text = stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val options = listOf(
                ThemeMode.LIGHT to R.string.settings_theme_light,
                ThemeMode.DARK to R.string.settings_theme_dark,
                ThemeMode.SYSTEM to R.string.settings_theme_system,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = state.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            activeContentColor = MaterialTheme.colorScheme.onSurface,
                            activeBorderColor = MaterialTheme.colorScheme.outline,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                    ) { Text(stringResource(label)) }
                }
            }
        }
        if (showDynamicAccent) {
            SettingRow(
                title = R.string.settings_dynamic_accent,
                subtitle = stringResource(R.string.settings_dynamic_accent_subtitle),
                onClick = { onDynamicAccentChange(!state.dynamicAccent) },
                trailing = {
                    Switch(
                        checked = state.dynamicAccent,
                        onCheckedChange = onDynamicAccentChange,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.tertiary,
                            checkedThumbColor = MaterialTheme.colorScheme.onTertiary,
                        ),
                    )
                },
            )
        }

        Overline(stringResource(R.string.settings_section_about))
        SettingRow(title = R.string.settings_version, subtitle = state.appVersion)
    }
}

/** Setting row (design: 72 dp min, icon 24 dp, title bodyLarge, subtitle bodyMedium). */
@Composable
private fun SettingRow(
    @StringRes title: Int,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = Spacing.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing()
    }
}

@TankoPreviews
@Composable
private fun SettingsScreenPreview() {
    TankoReaderTheme {
        SettingsScreen(
            state = SettingsUiState(appVersion = "0.1.0"),
            showDynamicAccent = true,
            onOpenLibraryFolders = {},
            onThemeModeChange = {},
            onDynamicAccentChange = {},
            onBack = {},
        )
    }
}
