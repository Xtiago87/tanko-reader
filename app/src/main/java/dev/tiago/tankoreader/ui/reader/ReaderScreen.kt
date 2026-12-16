package dev.tiago.tankoreader.ui.reader

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTheme

/** Reader placeholder: always black, immersive; a tap in the middle toggles the controls. */
@Composable
fun ReaderScreen(
    documentId: Long,
    /** Opens another chapter in place of this one (next chapter, "Pular para cap. N"). */
    onOpenChapter: (documentId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ReaderTheme { ReaderContent(documentId, onBack, modifier) }
}

@Composable
private fun ReaderContent(documentId: Long, onBack: () -> Unit, modifier: Modifier) {
    ImmersiveSystemBars()
    var controlsVisible by rememberSaveable { mutableStateOf(true) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TankoTheme.colors.readerBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { controlsVisible = !controlsVisible },
    ) {
        Text(
            text = stringResource(R.string.reader_placeholder) + " #$documentId",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.Center),
        )
        if (controlsVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TankoTheme.colors.readerScrim)
                    .safeDrawingPadding(),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(TankoTheme.colors.readerScrim)
                    .safeDrawingPadding()
                    .padding(Spacing.space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.space3),
            ) {
                Text(
                    text = stringResource(R.string.reader_page, 1, 1),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Page slider track (design: 4 dp, active part in the accent).
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.tertiary, CircleShape),
                )
            }
        }
    }
}

/** Hides status and navigation bars while the reader is on screen; restores them on exit. */
@Composable
private fun ImmersiveSystemBars() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@TankoPreviews
@Composable
private fun ReaderScreenPreview() {
    TankoReaderTheme { ReaderScreen(documentId = 1, onOpenChapter = {}, onBack = {}) }
}
