package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.ui.theme.TankoTheme

/**
 * A page that is not rendered yet (quick taps pass over pages faster than they render): a neutral
 * surface where the page will be, with a small loading spinner, instead of the black background.
 * [size] is the page's expected layout in pixels (null fills the space it is given). Colors come
 * from docs/design/design-tokens.md: `surfaceContainerLow` and `onSurfaceFaint` (the reader is
 * always dark, ReaderTheme).
 */
@Composable
internal fun PagePlaceholder(size: PixelSize?, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.reader_page_loading)
    val area = if (size == null) {
        Modifier.fillMaxSize()
    } else {
        with(LocalDensity.current) { Modifier.requiredSize(size.width.toDp(), size.height.toDp()) }
    }
    Box(
        modifier = modifier
            .then(area)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(SPINNER_SIZE),
            color = TankoTheme.colors.onSurfaceFaint,
            trackColor = Color.Transparent,
            strokeWidth = SPINNER_STROKE,
        )
    }
}

/** What the placeholder of a page should cover: the page's fit on screen, cut to the screen. */
internal fun placeholderSize(layout: PixelSize?, viewport: PixelSize): PixelSize? = layout?.let {
    PixelSize(it.width.coerceAtMost(viewport.width), it.height.coerceAtMost(viewport.height))
}

private val SPINNER_SIZE = 24.dp
private val SPINNER_STROKE = 2.dp
