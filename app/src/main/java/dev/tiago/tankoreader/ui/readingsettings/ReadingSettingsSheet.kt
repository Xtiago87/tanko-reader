package dev.tiago.tankoreader.ui.readingsettings

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.reader.OrientationLockSupport
import dev.tiago.tankoreader.ui.settings.SettingsSwitch
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTheme

/**
 * Contract (Phase 4): the "Leitura" bottom sheet (mockup 07): direction, mode and fit for this
 * series, "Travar orientação" (global, phones only: hidden on large screens per AGENTS.md §5 and
 * [OrientationLockSupport]), section default and "Restaurar". Stateful: it gets its own
 * ViewModel over ReadingSettingsRepository + UserPreferencesRepository, so callers only pass the
 * series id. Opened by the reader's tune button (#14) and the series screen's tune button (#13).
 * Closes itself (calls [onDismiss]) if the series disappears while open.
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
    val viewModel = hiltViewModel<ReadingSettingsViewModel, ReadingSettingsViewModel.Factory>(
        key = "reading-settings-$seriesFolderId",
        creationCallback = { factory -> factory.create(seriesFolderId) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val configuration = LocalConfiguration.current
    val lockAvailable = remember(activity, configuration) {
        activity?.let { OrientationLockSupport.isAvailable(it, configuration) } ?: true
    }
    if (state == ReadingSettingsUiState.Missing) {
        LaunchedEffect(Unit) { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // design-tokens.md §6: surfaceContainerLow, radius 28 on top, scrim #000 at 72% (40% light).
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = MaterialTheme.colorScheme.scrim,
        tonalElevation = 0.dp,
        dragHandle = { SheetHandle() },
    ) {
        ReadingSettingsContent(
            state = state,
            onDirectionChange = viewModel::setDirection,
            onModeChange = viewModel::setMode,
            onFitChange = viewModel::setFit,
            onLockOrientationChange = viewModel::setLockOrientation,
            onRestore = viewModel::restore,
            showLockOrientation = lockAvailable,
        )
    }
}

/**
 * Handle of .sheet (amoled.css): 32 x 4 dp, `onSurfaceFaint`, 16 dp above and 8 dp below. The sheet
 * makes it a button (tap closes the sheet); the label is what TalkBack reads for it.
 */
@Composable
private fun SheetHandle() {
    val label = stringResource(R.string.reading_settings_handle)
    Box(
        Modifier
            .semantics { contentDescription = label }
            .padding(top = Spacing.space4, bottom = Spacing.space2)
            .size(width = 32.dp, height = 4.dp)
            .background(TankoTheme.colors.onSurfaceFaint, RoundedCornerShape(2.dp)),
    )
}

@Composable
internal fun ReadingSettingsContent(
    state: ReadingSettingsUiState,
    onDirectionChange: (ReadingDirection) -> Unit,
    onModeChange: (ReadingMode) -> Unit,
    onFitChange: (FitMode) -> Unit,
    onLockOrientationChange: (Boolean) -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
    showLockOrientation: Boolean = true,
) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        val ready = state as? ReadingSettingsUiState.Ready
        // Header (.sheet .hd): padding 8 / 24.
        Column(Modifier.padding(horizontal = Spacing.space6, vertical = Spacing.space2)) {
            Text(
                text = stringResource(R.string.reading_settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (ready != null) {
                Text(
                    text = ready.seriesName
                        ?.let { stringResource(R.string.reading_settings_subtitle, it) }
                        ?: stringResource(R.string.reading_settings_subtitle_unnamed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (ready == null) {
            // Room answers in a few ms; keep the sheet's height close to the final one meanwhile.
            Spacer(Modifier.height(420.dp))
            return@Column
        }
        val effective = ready.settings.effective

        SettingsGroup(R.string.reading_settings_direction) {
            Segmented(
                options = DirectionOptions,
                selected = effective.direction,
                onSelect = onDirectionChange,
            )
        }
        SettingsGroup(R.string.reading_settings_mode) {
            Segmented(options = ModeOptions, selected = effective.mode, onSelect = onModeChange)
        }
        SettingsGroup(R.string.reading_settings_fit) {
            Segmented(options = FitOptions, selected = effective.fit, onSelect = onFitChange)
            Text(
                text = stringResource(effective.fit.hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.space2, start = Spacing.space1, end = Spacing.space1),
            )
        }

        // Large screens (smallest width >= 600 dp): Android 16+ ignores the lock, so the row is hidden.
        if (showLockOrientation) {
            LockOrientationRow(
                checked = ready.lockOrientation,
                onCheckedChange = onLockOrientationChange,
                modifier = Modifier.padding(top = Spacing.space2),
            )
        } else {
            Spacer(Modifier.height(Spacing.space2))
        }

        Footer(settings = ready.settings, onRestore = onRestore)
    }
}

/** Group (.grp): padding 16 top / 24 sides, overline + 8 dp + control. */
@Composable
private fun SettingsGroup(@StringRes label: Int, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space4)) {
        Overline(text = stringResource(label), modifier = Modifier.padding(bottom = Spacing.space2))
        content()
    }
}

private class SegmentOption<T>(
    val value: T,
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
    val iconRotation: Float = 0f,
)

// Mockup 07 order: "Direita → esquerda" first.
private val DirectionOptions = listOf(
    SegmentOption(ReadingDirection.RTL, R.drawable.ic_format_textdirection_r_to_l, R.string.reading_settings_direction_rtl),
    SegmentOption(ReadingDirection.LTR, R.drawable.ic_format_textdirection_l_to_r, R.string.reading_settings_direction_ltr),
)

private val ModeOptions = listOf(
    SegmentOption(ReadingMode.PAGED, R.drawable.ic_book_5, R.string.reading_settings_mode_paged),
    SegmentOption(ReadingMode.VERTICAL, R.drawable.ic_view_day, R.string.reading_settings_mode_vertical),
)

// design-tokens.md §6 "Modos de encaixe": fit_screen, height turned 90°, height.
private val FitOptions = listOf(
    SegmentOption(FitMode.PAGE, R.drawable.ic_fit_screen, R.string.reading_settings_fit_page),
    SegmentOption(FitMode.WIDTH, R.drawable.ic_height, R.string.reading_settings_fit_width, iconRotation = 90f),
    SegmentOption(FitMode.HEIGHT, R.drawable.ic_height, R.string.reading_settings_fit_height),
)

private val FitMode.label: Int
    get() = when (this) {
        FitMode.PAGE -> R.string.reading_settings_fit_page
        FitMode.WIDTH -> R.string.reading_settings_fit_width
        FitMode.HEIGHT -> R.string.reading_settings_fit_height
    }

private val FitMode.hint: Int
    get() = when (this) {
        FitMode.PAGE -> R.string.reading_settings_fit_page_hint
        FitMode.WIDTH -> R.string.reading_settings_fit_width_hint
        FitMode.HEIGHT -> R.string.reading_settings_fit_height_hint
    }

private val ReadingDirection.shortLabel: Int
    get() = when (this) {
        ReadingDirection.RTL -> R.string.reading_settings_direction_rtl_short
        ReadingDirection.LTR -> R.string.reading_settings_direction_ltr_short
    }

private val SegmentShape = RoundedCornerShape(12.dp)
private val SegmentItemShape = RoundedCornerShape(9.dp)

/**
 * Segmented control (.seg): `surfaceContainerLowest`, radius 12, 1 dp `outlineVariant`, padding
 * and gap 4; items 56 dp with icon 22 dp + label. Selected = `surfaceContainerHighest` and the
 * icon in `tertiary`. Read by TalkBack as a radio group.
 */
@Composable
private fun <T> Segmented(
    options: List<SegmentOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SegmentShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, SegmentShape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option.value == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(SegmentItemShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option.value) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                Icon(
                    painter = painterResource(option.icon),
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(option.iconRotation),
                )
                Text(
                    text = stringResource(option.label),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = Spacing.space1),
                )
            }
        }
    }
}

/** "Travar orientação" (.tg): padding 16 / 24, title 15/20 medium, subtitle 12/16. Whole row toggles. */
@Composable
private fun LockOrientationRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = Spacing.space6, vertical = Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_screen_lock_rotation),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.reading_settings_lock_orientation),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.reading_settings_lock_orientation_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        SettingsSwitch(checked = checked)
    }
}

/** Footer (.foot): 1 dp `outlineVariant` on top, section default on the left, "Restaurar" on the right. */
@Composable
private fun Footer(settings: SeriesReadingSettings, onRestore: () -> Unit) {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(top = Spacing.space2),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.space6, end = Spacing.space4, top = Spacing.space2, bottom = Spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                R.string.reading_settings_section_default,
                settings.sectionName,
                stringResource(settings.sectionDefault.direction.shortLabel),
                stringResource(settings.sectionDefault.fit.label),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onRestore,
            // Nothing to restore when the series already follows the section.
            enabled = settings.hasOverrides,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        ) {
            Text(stringResource(R.string.reading_settings_restore))
        }
    }
}

private val PreviewState = ReadingSettingsUiState.Ready(
    seriesName = "Lâmina do Vento",
    settings = SeriesReadingSettings(
        seriesFolderId = 1,
        sectionName = "Mangá",
        sectionDefault = ReadingSettings(direction = ReadingDirection.RTL),
        fitOverride = null,
    ),
    lockOrientation = true,
)

@Preview(name = "Leitura (escuro)", widthDp = 412, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ReadingSettingsContentPreview() {
    TankoReaderTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column {
                Box(Modifier.align(Alignment.CenterHorizontally)) { SheetHandle() }
                ReadingSettingsContent(PreviewState, {}, {}, {}, {}, {})
            }
        }
    }
}

@Preview(name = "Leitura (claro, com ajuste da série)", widthDp = 412, showBackground = true)
@Composable
private fun ReadingSettingsContentLightPreview() {
    TankoReaderTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            ReadingSettingsContent(
                state = PreviewState.copy(
                    settings = PreviewState.settings.copy(fitOverride = FitMode.WIDTH, modeOverride = ReadingMode.VERTICAL),
                    lockOrientation = false,
                ),
                onDirectionChange = {},
                onModeChange = {},
                onFitChange = {},
                onLockOrientationChange = {},
                onRestore = {},
            )
        }
    }
}

/** Large screen (smallest width >= 600 dp): no "Travar orientação" ([OrientationLockSupport]). */
@Preview(name = "Leitura (tablet, sem Travar orientação)", widthDp = 800, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ReadingSettingsContentTabletPreview() {
    TankoReaderTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            ReadingSettingsContent(
                state = PreviewState,
                onDirectionChange = {},
                onModeChange = {},
                onFitChange = {},
                onLockOrientationChange = {},
                onRestore = {},
                showLockOrientation = OrientationLockSupport.isAvailable(smallestWidthDp = 800),
            )
        }
    }
}
