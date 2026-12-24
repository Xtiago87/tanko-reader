package dev.tiago.tankoreader.ui.library

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme
import androidx.compose.foundation.clickable

/** Progress line (design-tokens.md §6): 2 dp (3 dp when [thick]), accent; gray when [done]. */
@Composable
fun ProgressLine(
    fraction: Float,
    modifier: Modifier = Modifier,
    done: Boolean = false,
    thick: Boolean = false,
) {
    val height = if (thick) 3.dp else 2.dp
    val shape = RoundedCornerShape(1.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(TankoTheme.colors.progressTrack),
    ) {
        val value = fraction.coerceIn(0f, 1f)
        if (value > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (done) TankoTheme.colors.progressDone else MaterialTheme.colorScheme.tertiary),
            )
        }
    }
}

/** Badge "NOVO" on a cover: accent, radius 4, 10 sp (amoled.css `.badge.new`). */
@Composable
fun NewBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.library_new_badge),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.4.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MaterialTheme.colorScheme.onTertiary,
        modifier = modifier
            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}

/** Filled pill button with an optional leading icon (48 dp, 40 dp when [small]). */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    small: Boolean = false,
    tonal: Boolean = false,
    @DrawableRes trailingIcon: Int? = null,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val padding = PaddingValues(horizontal = if (small) Spacing.space4 else Spacing.space6)
    val height = if (small) 40.dp else 48.dp
    val content: @Composable () -> Unit = {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            Box(Modifier.width(Spacing.space2))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // TalkBack reads contentDescription in place of the visible text, never both.
            modifier = if (contentDescription == null) Modifier else Modifier.clearAndSetSemantics { this.contentDescription = contentDescription },
        )
        if (trailingIcon != null) {
            Box(Modifier.width(Spacing.space2))
            Icon(painterResource(trailingIcon), contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
    if (tonal) {
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = height),
            enabled = enabled,
            contentPadding = padding,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) { content() }
    } else {
        Button(onClick = onClick, modifier = modifier.heightIn(min = height), enabled = enabled, contentPadding = padding) { content() }
    }
}

/** Text button in onSurfaceVariant with a leading icon ("Procurar de novo", mockup 09a). */
@Composable
fun QuietTextButton(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = Spacing.space3),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Box(Modifier.width(Spacing.space2))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 48 dp icon button in onSurfaceVariant (`.iconbtn.muted`). */
@Composable
fun MutedIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconModifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon), contentDescription = contentDescription, tint = tint, modifier = iconModifier)
    }
}

/**
 * Sync icon; spins while a scan runs. Taps during a scan are ignored, since the scanner would
 * queue another full pass for a request the user already sees running.
 */
@Composable
fun RescanButton(scanning: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val rotation = if (scanning) {
        val transition = rememberInfiniteTransition(label = "rescan")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -360f,
            animationSpec = infiniteRepeatable(tween(1_000, easing = LinearEasing), RepeatMode.Restart),
            label = "rescanRotation",
        ).value
    } else {
        0f
    }
    MutedIconButton(
        icon = R.drawable.ic_sync,
        contentDescription = stringResource(R.string.library_rescan),
        onClick = { if (!scanning) onClick() },
        modifier = modifier,
        iconModifier = Modifier.rotate(rotation),
    )
}

/**
 * Sort menu of the series grid (decision 6): "A–Z", "Lidos recentemente", "Adicionados
 * recentemente". [anchor] receives the callback that opens the menu.
 */
@Composable
fun SortMenu(
    current: SeriesSort,
    onSelect: (SeriesSort) -> Unit,
    anchor: @Composable (open: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        anchor { expanded = true }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            SeriesSort.entries.forEach { sort ->
                val selected = sort == current
                DropdownMenuItem(
                    text = {
                        Text(
                            sortLabel(sort),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        if (!selected) onSelect(sort)
                    },
                )
            }
        }
    }
}

/** Clickable label "A–Z ▾" / "Crescente ↓" (labelMedium, onSurfaceVariant). */
@Composable
fun LabelAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    onClickLabel: String? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = Spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (icon != null) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp).size(16.dp),
            )
        }
    }
}

/** Informative chip: 28 dp (taller with large system fonts), 1 dp `outline`, labelMedium onSurfaceVariant, 16 dp icon. */
@Composable
fun InfoChip(text: String, @DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = 28.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            .padding(horizontal = Spacing.space3, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@DrawableRes
fun directionIcon(direction: ReadingDirection): Int = when (direction) {
    ReadingDirection.LTR -> R.drawable.ic_format_textdirection_l_to_r
    ReadingDirection.RTL -> R.drawable.ic_format_textdirection_r_to_l
}

/** Direction chip: "LTR"/"RTL" on the phone (03, 04), full text on wide panes (02b). */
@Composable
fun DirectionChip(direction: ReadingDirection, long: Boolean, modifier: Modifier = Modifier) {
    val text = if (long) {
        directionLabel(direction)
    } else {
        stringResource(
            if (direction == ReadingDirection.RTL) R.string.chip_direction_rtl_short else R.string.chip_direction_ltr_short,
        )
    }
    InfoChip(text = text, icon = directionIcon(direction), modifier = modifier)
}

/** Fit chip ("Página inteira" / "Largura" / "Altura"); icons from 07b. */
@Composable
fun FitChip(fit: FitMode, modifier: Modifier = Modifier) {
    when (fit) {
        FitMode.PAGE -> InfoChip(stringResource(R.string.chip_fit_page), R.drawable.ic_fit_screen, modifier)
        FitMode.HEIGHT -> InfoChip(stringResource(R.string.chip_fit_height), R.drawable.ic_height, modifier)
        FitMode.WIDTH -> Row(
            modifier = modifier
                .heightIn(min = 28.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                .padding(horizontal = Spacing.space3, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // "height" turned 90° (design-tokens.md §6, Modos de encaixe).
            Icon(
                painterResource(R.drawable.ic_height),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp).rotate(90f),
            )
            Text(
                stringResource(R.string.chip_fit_width),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Thin vertical divider between panes (`.vdiv`). */
@Composable
fun PaneDivider(modifier: Modifier = Modifier, verticalMargin: Dp = Spacing.space4) {
    Box(
        modifier
            .padding(vertical = verticalMargin)
            .width(1.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

/**
 * [count] columns of exactly the same width in pixels.
 *
 * `GridCells.Fixed` hands the leftover pixels to the first columns, so one column can be 1–2 px
 * narrower and its 2:3 cover shorter than the others. Here the leftover stays after the last column.
 */
class EqualColumns(private val count: Int) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val cell = ((availableSize - spacing * (count - 1)) / count).coerceAtLeast(0)
        return List(count) { cell }
    }

    override fun equals(other: Any?): Boolean = other is EqualColumns && other.count == count

    override fun hashCode(): Int = count
}
