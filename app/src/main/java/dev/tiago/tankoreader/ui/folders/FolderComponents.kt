package dev.tiago.tankoreader.ui.folders

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.ui.library.directionIcon
import dev.tiago.tankoreader.ui.library.directionLabel
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme

/** What the count line of a folder card says. */
enum class FolderCountStyle {
    /** "10 séries"; while scanning "Lendo pastas… 3 séries até agora" (13a). */
    FOLDERS_SCREEN,

    /** "10 séries"; while scanning "3 séries…" + a scan line (onboarding, 08). */
    ONBOARDING,
}

/**
 * Root folder card (design-tokens.md §6): surfaceContainerLow, radius 16. Drag handle, folder icon,
 * name, readable path, count + direction chip, remove button. [lifted] = being dragged (12b).
 * The onboarding shows it without handle and path ([handle] null, [showPath] false).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderCard(
    root: LibraryRootFolder,
    scanning: Boolean,
    countStyle: FolderCountStyle,
    onToggleDirection: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    showPath: Boolean = true,
    lifted: Boolean = false,
    roomy: Boolean = false,
    handle: (@Composable () -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.large
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow)
            .then(if (lifted) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape) else Modifier)
            .padding(
                start = if (handle == null) Spacing.space3 else if (roomy) Spacing.space3 else Spacing.space2,
                top = if (roomy) Spacing.space4 else Spacing.space3,
                end = if (roomy) Spacing.space2 else Spacing.space1,
                bottom = if (roomy) Spacing.space4 else Spacing.space3,
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
        verticalAlignment = Alignment.Top,
    ) {
        handle?.invoke()
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_folder_fill),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .padding(top = 1.dp),
        ) {
            Text(
                root.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showPath) {
                Text(
                    root.pathLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = TankoTheme.colors.onSurfaceFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
            FlowRow(
                modifier = Modifier.padding(top = Spacing.space3),
                horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
                verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = folderCountText(root, scanning, countStyle),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                    color = if (root.accessible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
                DirectionToggleChip(root.name, root.defaultDirection, onToggleDirection)
            }
            if (scanning && countStyle == FolderCountStyle.ONBOARDING) {
                ScanLine(Modifier.padding(top = Spacing.space3))
            }
        }
        IconButtonSmall(
            icon = R.drawable.ic_close,
            contentDescription = stringResource(R.string.folders_remove, root.name),
            onClick = onRemove,
            modifier = Modifier.offset(y = (-4).dp),
        )
    }
}

@Composable
private fun folderCountText(root: LibraryRootFolder, scanning: Boolean, style: FolderCountStyle): String = when {
    !root.accessible -> stringResource(R.string.folders_no_access)
    scanning && style == FolderCountStyle.FOLDERS_SCREEN ->
        pluralStringResource(R.plurals.folders_scanning, root.seriesCount, root.seriesCount)
    scanning -> pluralStringResource(R.plurals.onboarding_scanning_count, root.seriesCount, root.seriesCount)
    else -> pluralStringResource(R.plurals.folders_series_count, root.seriesCount, root.seriesCount)
}

/** 48 dp touch target with a 24 dp icon in onSurfaceVariant. */
@Composable
private fun IconButtonSmall(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon), contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Drag handle (24 × 40, `drag_indicator`): onSurfaceFaint, accent while dragging. */
@Composable
fun DragHandleIcon(lifted: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(width = 24.dp, height = 40.dp), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.ic_drag_indicator),
            contentDescription = stringResource(R.string.folders_drag),
            tint = if (lifted) MaterialTheme.colorScheme.tertiary else TankoTheme.colors.onSurfaceFaint,
        )
    }
}

/**
 * Direction chip (tappable): 28 dp, surfaceContainerHigh, labelMedium onSurface; 16 dp icon in
 * the accent for right → left, onSurfaceVariant for left → right. Tap toggles. With large fonts the
 * label wraps and the chip grows (at least 28 dp), so "Direita → esquerda" is never cut.
 */
@Composable
fun DirectionToggleChip(folderName: String, direction: ReadingDirection, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = 28.dp)
            // 14 dp = half of 28 dp: a pill at one line, rounded corners when the label wraps.
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.folders_direction_toggle, folderName),
                onClick = onToggle,
            )
            .padding(start = Spacing.space2, end = Spacing.space3, top = Spacing.space1, bottom = Spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painterResource(directionIcon(direction)),
            contentDescription = null,
            tint = if (direction == ReadingDirection.RTL) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(directionLabel(direction), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** "Adicionar pasta": 56 dp, radius 16, dashed 1.5 dp outline, icon + labelLarge. */
@Composable
fun AddFolderButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(MaterialTheme.shapes.large)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    color = outline,
                    topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
            }
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_create_new_folder), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.folders_add), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Note under the list (`.folders-note`): 18 dp icon in onSurfaceFaint + bodySmall in onSurfaceVariant. */
@Composable
fun FoldersNote(text: String, @DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.space3)) {
        Icon(painterResource(icon), contentDescription = null, tint = TankoTheme.colors.onSurfaceFaint, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Hint while dragging (12b `.hintbar`): surfaceContainerLow, radius 12, swap_vert in the accent. */
@Composable
fun DragHintBar(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_swap_vert), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = MaterialTheme.typography.bodySmall.letterSpacing), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Indeterminate 2 dp scan line in the accent (onboarding, 08 `.scan`). */
@Composable
fun ScanLine(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scanLine")
    val position by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing), RepeatMode.Restart),
        label = "scanLinePosition",
    )
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(2.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(TankoTheme.colors.progressTrack),
    ) {
        val widthPx = constraints.maxWidth
        Box(
            Modifier
                .offset { IntOffset((widthPx * position).roundToInt(), 0) }
                .width(maxWidth * 0.35f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.tertiary),
        )
    }
}

/** "Remover HQ da biblioteca?" (12c): the folder leaves the library, no file is deleted. */
@Composable
fun RemoveFolderDialog(root: LibraryRootFolder, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strong = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    val body = if (root.seriesCount == 0) {
        stringResource(R.string.folders_remove_body_empty, root.name)
    } else {
        pluralStringResource(R.plurals.folders_remove_body, root.seriesCount, root.name, root.seriesCount)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        icon = { Icon(painterResource(R.drawable.ic_folder_off), contentDescription = null) },
        title = {
            Text(
                stringResource(R.string.folders_remove_title, root.name),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            // With a large font it may be taller than the screen.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.space3)) {
                Text(
                    buildAnnotatedString {
                        val start = body.indexOf(root.name)
                        if (start < 0) {
                            append(body)
                        } else {
                            append(body.substring(0, start))
                            withStyle(strong) { append(root.name) }
                            append(body.substring(start + root.name.length))
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    buildAnnotatedString {
                        withStyle(strong) { append(stringResource(R.string.folders_remove_files_kept)) }
                        append(" ")
                        append(stringResource(R.string.folders_remove_files_where, root.pathLabel))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = 40.dp),
                contentPadding = PaddingValues(horizontal = Spacing.space4),
            ) {
                Text(stringResource(R.string.folders_remove_confirm), style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

/** Snackbar (design-tokens.md §6): inverseSurface, radius 4, action in `inverseAccent`. */
@Composable
fun TankoSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    Snackbar(
        snackbarData = data,
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        containerColor = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        actionColor = TankoTheme.colors.inverseAccent,
        actionContentColor = TankoTheme.colors.inverseAccent,
    )
}
