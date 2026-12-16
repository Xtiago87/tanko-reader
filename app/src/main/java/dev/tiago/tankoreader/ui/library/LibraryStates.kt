package dev.tiago.tankoreader.ui.library

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.theme.Spacing

/**
 * Centered empty / error state (design-tokens.md §6, mockup 09a): outline illustration,
 * headlineSmall, bodyMedium in onSurfaceVariant, one primary action ("Pastas da biblioteca") and
 * an optional secondary one ("Procurar de novo").
 */
@Composable
fun LibraryMessageState(
    illustration: @Composable () -> Unit,
    title: String,
    body: AnnotatedString,
    onPrimary: (() -> Unit)?,
    onSecondary: (() -> Unit)?,
    modifier: Modifier = Modifier,
    primaryText: String = stringResource(R.string.library_open_folders),
    @DrawableRes primaryIcon: Int? = R.drawable.ic_folder_copy,
) {
    BoxWithConstraints(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = Spacing.space8, end = Spacing.space8, top = Spacing.space8, bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            illustration()
            Spacer(Modifier.height(Spacing.space8))
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = Spacing.space2)
                    .widthIn(max = 280.dp),
            )
            if (onPrimary != null) {
                PillButton(
                    text = primaryText,
                    icon = primaryIcon,
                    onClick = onPrimary,
                    modifier = Modifier.padding(top = Spacing.space8),
                )
            }
            if (onSecondary != null) {
                QuietTextButton(
                    text = stringResource(R.string.library_scan_again),
                    icon = R.drawable.ic_sync,
                    onClick = onSecondary,
                    modifier = Modifier.padding(top = Spacing.space2),
                )
            }
        }
    }
}

/** Three empty spines, outline only; the middle one leans in the accent (09a `.shelf`). */
@Composable
fun EmptyShelf(modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.tertiary
    val shape = RoundedCornerShape(4.dp)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.size(44.dp, 66.dp).border(1.5.dp, outline, shape))
        Box(
            Modifier
                .graphicsLayer {
                    rotationZ = 8f
                    translationY = -2.dp.toPx()
                    transformOrigin = TransformOrigin(0f, 1f)
                }
                .size(44.dp, 80.dp)
                .border(1.5.dp, accent, shape),
        )
        Box(Modifier.size(44.dp, 58.dp).border(1.5.dp, outline, shape))
    }
}

/** 56 dp error icon on errorContainer, radius 16 (09b `.ic`). */
@Composable
fun ErrorIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(56.dp)
            .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
    }
}
