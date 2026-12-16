package dev.tiago.tankoreader.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.ui.components.CenteredContentColumn
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.components.TankoTopAppBar
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTheme
import dev.tiago.tankoreader.ui.theme.isDynamicAccentSupported

@Composable
fun SettingsRoute(
    onOpenLibraryFolders: () -> Unit,
    /** Rail item of a library section (medium / expanded). */
    onOpenSection: (rootId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        showDynamicAccent = isDynamicAccentSupported,
        onOpenLibraryFolders = onOpenLibraryFolders,
        onOpenSection = onOpenSection,
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicAccentChange = viewModel::setDynamicAccent,
        onBack = onBack,
    )
}

/** Settings, following docs/design/11-configuracoes.html (items and order from design-tokens.md §8). */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    showDynamicAccent: Boolean,
    onOpenLibraryFolders: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicAccentChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSection: (rootId: Long) -> Unit = {},
) {
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    // Wide windows: rail with "Ajustes" active and a centered ~640 dp column (mockup 13a).
    RailLayout(
        selected = RailDestination.SETTINGS,
        onOpenSettings = {},
        onOpenSection = onOpenSection,
        modifier = modifier,
    ) {
        CenteredContentColumn {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TankoTopAppBar(title = { Text(stringResource(R.string.settings_title)) }, onBack = onBack)
                },
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SettingsGroup(R.string.settings_section_library)
                    SettingRow(
                        icon = R.drawable.ic_folder_copy,
                        title = stringResource(R.string.settings_library_folders),
                        subtitle = libraryFoldersSummary(state),
                        onClick = onOpenLibraryFolders,
                        trailing = { Chevron() },
                    )
                    SettingRow(
                        icon = R.drawable.ic_sync,
                        title = stringResource(R.string.settings_rescan),
                        subtitle = lastScanText(state.lastScan),
                    )

                    SettingsGroup(R.string.settings_section_appearance)
                    SettingRow(
                        icon = R.drawable.ic_dark_mode,
                        title = stringResource(R.string.settings_theme),
                        subtitle = stringResource(R.string.settings_theme_summary, stringResource(state.themeMode.label)),
                        onClick = { showThemeDialog = true },
                        trailing = { Chevron() },
                    )
                    if (showDynamicAccent) {
                        SettingRow(
                            icon = R.drawable.ic_palette,
                            title = stringResource(R.string.settings_dynamic_accent),
                            subtitle = stringResource(R.string.settings_dynamic_accent_subtitle),
                            onClick = { onDynamicAccentChange(!state.dynamicAccent) },
                            role = Role.Switch,
                            trailing = {
                                Switch(
                                    checked = state.dynamicAccent,
                                    onCheckedChange = null,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = MaterialTheme.colorScheme.tertiary,
                                        checkedThumbColor = MaterialTheme.colorScheme.onTertiary,
                                        checkedBorderColor = MaterialTheme.colorScheme.tertiary,
                                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                                    ),
                                )
                            },
                        )
                    }

                    SettingsGroup(R.string.settings_section_about)
                    SettingRow(
                        icon = R.drawable.ic_info,
                        title = stringResource(R.string.settings_about),
                        subtitle = stringResource(R.string.settings_about_summary, state.appVersion),
                    )
                }
            }
        }
    }

    if (showThemeDialog) {
        ThemeDialog(
            current = state.themeMode,
            onConfirm = {
                onThemeModeChange(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
        ThemeMode.SYSTEM -> R.string.settings_theme_system
    }

@Composable
private fun libraryFoldersSummary(state: SettingsUiState): String =
    if (state.rootNames.isEmpty()) {
        stringResource(R.string.settings_library_folders_empty)
    } else {
        stringResource(
            R.string.settings_library_folders_summary,
            state.rootNames.joinToString(", "),
            pluralStringResource(R.plurals.settings_series_count, state.seriesCount, state.seriesCount),
        )
    }

@Composable
private fun lastScanText(label: LastScanLabel): String = when (label) {
    LastScanLabel.Never -> stringResource(R.string.settings_rescan_never)
    is LastScanLabel.Today -> stringResource(R.string.settings_rescan_today, label.time)
    is LastScanLabel.Yesterday -> stringResource(R.string.settings_rescan_yesterday, label.time)
    is LastScanLabel.OnDate -> stringResource(R.string.settings_rescan_date, label.date, label.time)
}

/** Group label (.set-group: overline, padding 24 top / 16 sides / 8 bottom). */
@Composable
private fun SettingsGroup(title: Int) {
    Overline(
        text = stringResource(title),
        modifier = Modifier.padding(
            start = Spacing.space4,
            end = Spacing.space4,
            top = Spacing.space6,
            bottom = Spacing.space2,
        ),
    )
}

@Composable
private fun Chevron() {
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = TankoTheme.colors.onSurfaceFaint,
    )
}

/** Setting row (.set-row: 72 dp min, padding 12/16, icon 24 dp, title bodyLarge, subtitle bodyMedium). */
@Composable
private fun SettingRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    role: Role = Role.Button,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = role, onClick = onClick) else Modifier)
            .heightIn(min = 72.dp)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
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

/** Theme picker. M3 basic dialog as specified in design-tokens.md §6 ("Diálogo"). */
@Composable
private fun ThemeDialog(current: ThemeMode, onConfirm: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        // design-tokens.md §6: dialog width 328 dp on every window. The platform default width would
        // cap it at ~320 dp on phones and stretch it on tablets; keep 16 dp margins on narrow screens.
        modifier = Modifier
            .padding(horizontal = Spacing.space4)
            .width(328.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(painterResource(R.drawable.ic_dark_mode), contentDescription = null) },
        title = {
            Text(
                text = stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = mode == selected,
                                onClick = { selected = mode },
                                role = Role.RadioButton,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
                    ) {
                        RadioButton(
                            selected = mode == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.tertiary),
                        )
                        Text(
                            text = stringResource(mode.label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurface)
            }
        },
    )
}

@TankoPreviews
@Composable
private fun SettingsScreenPreview() {
    TankoReaderTheme {
        SettingsScreen(
            state = SettingsUiState(
                rootNames = listOf("Mangá", "HQ"),
                seriesCount = 16,
                lastScan = LastScanLabel.Today("21:38"),
                appVersion = "0.1.0",
            ),
            showDynamicAccent = true,
            onOpenLibraryFolders = {},
            onThemeModeChange = {},
            onDynamicAccentChange = {},
            onBack = {},
        )
    }
}
