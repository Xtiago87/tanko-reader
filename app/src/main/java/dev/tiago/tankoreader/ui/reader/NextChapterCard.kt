package dev.tiago.tankoreader.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.reader.ChapterNavigation
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTheme

/** Fade of the end card (design-tokens §7: "cartão preto 'Próximo: cap. 48' com fade de 250 ms"). */
private const val CARD_FADE_MS = 250

/**
 * Black card after the last page: "Próximo: cap. 48". Reaching it opens the next chapter
 * automatically (the caller times it); taps keep working as on a page.
 */
@Composable
internal fun NextChapterCard(
    next: ChapterRef,
    seriesName: String,
    direction: ReadingDirection,
    visible: Boolean,
    /** A tap in the middle of the screen (controls); edge taps are handled by the reader around the card. */
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier,
    /** Rows of the card on screen, from its top, when it can be partly on screen (vertical mode); null: all of it. */
    shownRows: (() -> Int)? = null,
) {
    val latestTap by rememberUpdatedState(onCenterTap)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TankoTheme.colors.readerBackground)
            // No edgeTaps here: the reader around the card already handles edge taps (one owner per tap).
            .readerTaps(key = Unit) { latestTap() },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(CARD_FADE_MS)),
            exit = fadeOut(tween(CARD_FADE_MS)),
            modifier = if (shownRows == null) Modifier else Modifier.centeredInShownRows(shownRows),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                    Icon(
                        painter = painterResource(
                            if (ReadingSides(direction, LocalLayoutDirection.current).nextArrowIsBack) {
                                R.drawable.ic_arrow_back
                            } else {
                                R.drawable.ic_arrow_forward
                            },
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(R.string.reader_next_chapter, ChapterNavigation.shortLabel(next.title)),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = seriesName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Moves the text from the middle of the card to the middle of its rows on screen ([StripPosition.cardTextTop]). */
private fun Modifier.centeredInShownRows(shownRows: () -> Int): Modifier = layout { measurable, constraints ->
    val text = measurable.measure(constraints)
    layout(text.width, text.height) {
        // Read while placing: scrolling moves the text without composing or measuring the card again.
        val top = StripPosition.cardTextTop(shownRows(), text.height, minTop = Spacing.space4.roundToPx())
        text.place(0, top - (constraints.maxHeight - text.height) / 2)
    }
}
