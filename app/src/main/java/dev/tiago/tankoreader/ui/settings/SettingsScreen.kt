package dev.tiago.tankoreader.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.ui.components.CenteredContentColumn
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.components.TankoTopAppBar
import dev.tiago.tankoreader.ui.folders.LibraryFoldersPane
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
        onRescan = viewModel::rescan,
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicAccentChange = viewModel::setDynamicAccent,
        onBack = onBack,
    )
}

/**
 * Settings (items and order from design-tokens.md §8).
 * - Compact: own screen with back (mockup 11).
 * - Medium: rail + centered ~640 dp column, same list (13a).
 * - Expanded: rail | settings list (400 dp) | "Pastas da biblioteca" in the detail pane (13b).
 * Chosen by window size class, never by "is tablet", so it also works in split screen.
 */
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
    onRescan: () -> Unit = {},
    expanded: Boolean = isExpandedWidth(),
    /** Detail pane of the expanded layout. A slot so previews can show it without its ViewModel. */
    foldersPane: @Composable (Modifier) -> Unit = { LibraryFoldersPane(it) },
) {
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    val actions = SettingsActions(
        onOpenLibraryFolders = onOpenLibraryFolders,
        onRescan = onRescan,
        onOpenTheme = { showThemeDialog = true },
        onDynamicAccentChange = onDynamicAccentChange,
        onOpenLicenses = { showLicenses = true },
    )

    RailLayout(
        selected = RailDestination.SETTINGS,
        onOpenSettings = {},
        sections = state.sections,
        onOpenSection = onOpenSection,
        modifier = modifier,
    ) {
        if (expanded) {
            ExpandedSettings(state = state, showDynamicAccent = showDynamicAccent, actions = actions, foldersPane = foldersPane)
        } else {
            // Medium: centered ~640 dp column (13a); compact: full width (11).
            CenteredContentColumn {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TankoTopAppBar(title = { Text(stringResource(R.string.settings_title)) }, onBack = onBack)
                    },
                ) { padding ->
                    SettingsList(
                        state = state,
                        showDynamicAccent = showDynamicAccent,
                        actions = actions,
                        expanded = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .verticalScroll(rememberScrollState()),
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
    if (showLicenses) ThirdPartyLicensesDialog(onDismiss = { showLicenses = false })
}

@Composable
private fun isExpandedWidth(): Boolean =
    currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

private class SettingsActions(
    val onOpenLibraryFolders: () -> Unit,
    val onRescan: () -> Unit,
    val onOpenTheme: () -> Unit,
    val onDynamicAccentChange: (Boolean) -> Unit,
    val onOpenLicenses: () -> Unit,
)

/** Mockup 13b: list of 400 dp, 1 dp divider, detail pane with "Pastas da biblioteca". */
@Composable
private fun ExpandedSettings(
    state: SettingsUiState,
    showDynamicAccent: Boolean,
    actions: SettingsActions,
    foldersPane: @Composable (Modifier) -> Unit,
) {
    Row(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)),
    ) {
        Column(
            Modifier
                .width(400.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = Spacing.space4),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space4, bottom = Spacing.space2),
            )
            SettingsList(state = state, showDynamicAccent = showDynamicAccent, actions = actions, expanded = true)
        }
        VerticalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = Spacing.space4),
        )
        // 13b detail pane: #13's pane brings the headline, padding (32 dp sides), max width 680 dp,
        // lead text, folder cards, note and its own scroll.
        foldersPane(Modifier.weight(1f).fillMaxHeight())
    }
}

/** The settings items. In [expanded], "Pastas da biblioteca" is the selected row and has no chevron. */
@Composable
private fun SettingsList(
    state: SettingsUiState,
    showDynamicAccent: Boolean,
    actions: SettingsActions,
    expanded: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SettingsGroup(R.string.settings_section_library, expanded)
        if (expanded) {
            // Shown in the detail pane already: the row reads as selected, like a list-detail item.
            SettingRow(
                icon = R.drawable.ic_folder_copy,
                title = stringResource(R.string.settings_library_folders),
                subtitle = libraryFoldersSummary(state),
                selected = true,
                modifier = Modifier.selectable(selected = true, role = Role.Tab, onClick = {}),
            )
        } else {
            SettingRow(
                icon = R.drawable.ic_folder_copy,
                title = stringResource(R.string.settings_library_folders),
                subtitle = libraryFoldersSummary(state),
                modifier = Modifier.clickable(role = Role.Button, onClick = actions.onOpenLibraryFolders),
                trailing = { Chevron() },
            )
        }
        SettingRow(
            icon = R.drawable.ic_sync,
            title = stringResource(R.string.settings_rescan),
            // Decision 8 (docs/fase-4-contratos.md): "Procurando arquivos…" + small progress while scanning.
            subtitle = if (state.scanning) {
                stringResource(R.string.settings_rescan_scanning)
            } else {
                lastScanText(state.lastScan)
            },
            modifier = Modifier.clickable(
                enabled = !state.scanning,
                role = Role.Button,
                onClick = actions.onRescan,
            ),
            trailing = {
                if (state.scanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = TankoTheme.colors.progressTrack,
                        strokeWidth = 2.dp,
                    )
                }
            },
        )

        SettingsGroup(R.string.settings_section_appearance, expanded)
        SettingRow(
            icon = R.drawable.ic_dark_mode,
            title = stringResource(R.string.settings_theme),
            subtitle = stringResource(R.string.settings_theme_summary, stringResource(state.themeMode.label)),
            modifier = Modifier.clickable(role = Role.Button, onClick = actions.onOpenTheme),
            trailing = { if (!expanded) Chevron() },
        )
        if (showDynamicAccent) {
            SettingRow(
                icon = R.drawable.ic_palette,
                title = stringResource(R.string.settings_dynamic_accent),
                subtitle = stringResource(R.string.settings_dynamic_accent_subtitle),
                // Whole row is the switch: TalkBack reads title + "ligado/desligado".
                modifier = Modifier.toggleable(
                    value = state.dynamicAccent,
                    role = Role.Switch,
                    onValueChange = actions.onDynamicAccentChange,
                ),
                trailing = { SettingsSwitch(checked = state.dynamicAccent) },
            )
        }

        SettingsGroup(R.string.settings_section_about, expanded)
        SettingRow(
            icon = R.drawable.ic_info,
            title = stringResource(R.string.settings_about),
            subtitle = stringResource(R.string.settings_about_summary, state.appVersion),
        )
        SettingRow(
            icon = R.drawable.ic_description,
            title = stringResource(R.string.settings_licenses),
            subtitle = stringResource(R.string.settings_licenses_subtitle),
            modifier = Modifier.clickable(role = Role.Button, onClick = actions.onOpenLicenses),
            trailing = { if (!expanded) Chevron() },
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

/** Group label (.set-group: 24 top / 16 sides / 8 bottom; 13b list: 20 / 16 / 4). */
@Composable
private fun SettingsGroup(title: Int, expanded: Boolean) {
    Overline(
        text = stringResource(title),
        modifier = Modifier.padding(
            start = Spacing.space4,
            end = Spacing.space4,
            top = if (expanded) Spacing.space5 else Spacing.space6,
            bottom = if (expanded) Spacing.space1 else Spacing.space2,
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

private val SelectedRowShape = RoundedCornerShape(12.dp)

/**
 * Setting row (.set-row: 72 dp min, padding 12/16, icon 24 dp, title bodyLarge, subtitle
 * bodyMedium). [selected] (.set-row.on): `surfaceContainer`, radius 12, inset 8 dp on both sides.
 * Interaction (clickable / toggleable / selectable) comes in [modifier].
 */
@Composable
private fun SettingRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val shape = if (selected) {
        Modifier
            .padding(horizontal = Spacing.space2)
            .clip(SelectedRowShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(shape)
            .then(modifier)
            .heightIn(min = 72.dp)
            .padding(if (selected) RowPaddingSelected else RowPadding),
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

private val RowPadding = PaddingValues(horizontal = Spacing.space4, vertical = Spacing.space3)
private val RowPaddingSelected = PaddingValues(horizontal = Spacing.space2, vertical = Spacing.space3)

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

private val PreviewState = SettingsUiState(
    rootNames = listOf("Mangá", "HQ"),
    seriesCount = 16,
    lastScan = LastScanLabel.Today("21:38"),
    appVersion = "0.2.0",
    sections = listOf(
        LibrarySection(rootId = 1, name = "Mangá", seriesCount = 10, defaultDirection = ReadingDirection.RTL, accessible = true),
        LibrarySection(rootId = 2, name = "HQ", seriesCount = 6, defaultDirection = ReadingDirection.LTR, accessible = true),
    ),
)

/** Stand-in for [LibraryFoldersPane] (stateful, owned by #13) in previews: headline and lead text. */
@Composable
private fun PreviewFoldersPane(modifier: Modifier) {
    Column(modifier.padding(start = Spacing.space8, end = Spacing.space8, top = Spacing.space6)) {
        Text(
            text = stringResource(R.string.settings_library_folders),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Cada pasta vira uma seção da biblioteca, nesta ordem. Arraste para reordenar.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 520.dp).padding(top = Spacing.space2, bottom = Spacing.space6),
        )
    }
}

@TankoPreviews
@Composable
private fun SettingsScreenPreview() {
    TankoReaderTheme {
        SettingsScreen(
            state = PreviewState,
            showDynamicAccent = true,
            onOpenLibraryFolders = {},
            onThemeModeChange = {},
            onDynamicAccentChange = {},
            onBack = {},
            foldersPane = { PreviewFoldersPane(it) },
        )
    }
}

@Preview(
    name = "Tablet deitado (13b)",
    device = "spec:width=1280dp,height=800dp,dpi=320",
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun SettingsScreenExpandedPreview() {
    TankoReaderTheme {
        SettingsScreen(
            state = PreviewState,
            showDynamicAccent = true,
            onOpenLibraryFolders = {},
            onThemeModeChange = {},
            onDynamicAccentChange = {},
            onBack = {},
            expanded = true,
            foldersPane = { PreviewFoldersPane(it) },
        )
    }
}

@Preview(name = "Celular, procurando arquivos", device = "id:pixel_7", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsScreenScanningPreview() {
    TankoReaderTheme {
        SettingsScreen(
            state = PreviewState.copy(scanning = true),
            showDynamicAccent = true,
            onOpenLibraryFolders = {},
            onThemeModeChange = {},
            onDynamicAccentChange = {},
            onBack = {},
            expanded = false,
        )
    }
}

@Preview(name = "Celular claro, sem pastas", device = "id:pixel_7", showBackground = true)
@Composable
private fun SettingsScreenLightEmptyPreview() {
    TankoReaderTheme(themeMode = ThemeMode.LIGHT) {
        SettingsScreen(
            state = SettingsUiState(themeMode = ThemeMode.LIGHT, dynamicAccent = true, appVersion = "0.2.0"),
            showDynamicAccent = true,
            onOpenLibraryFolders = {},
            onThemeModeChange = {},
            onDynamicAccentChange = {},
            onBack = {},
            expanded = false,
        )
    }
}
