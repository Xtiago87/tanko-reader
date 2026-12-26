package dev.tiago.tankoreader.ui.reader

import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Time on the "Próximo" card before the next chapter opens (250 ms fade + a beat to read it). */
internal const val NEXT_CHAPTER_DELAY_MS = 900L

/**
 * Opens the next chapter once the reader has stayed still on the "Próximo" card for [delayMs].
 *
 * [onCard] says whether the card is the current item; [moving] whether the reader is scrolling
 * (a swipe, the animation of an edge tap, a fling or a zoomed pan). Any movement cancels the
 * pending opening at once, even while the card is still the settled item (a back tap at 800 ms
 * whose animation ends after the delay), and the wait starts again only when the reader is still
 * on the card (each new value restarts it: collectLatest).
 *
 * [resumed] says whether the reader is the screen in use. Otherwise (the user left the app) nothing
 * opens, and the wait starts again when they come back to the card (#104).
 */
internal suspend fun openNextWhenSettledOnCard(
    onCard: Flow<Boolean>,
    moving: Flow<Boolean>,
    resumed: Flow<Boolean>,
    delayMs: Long = NEXT_CHAPTER_DELAY_MS,
    openNext: () -> Unit,
) {
    combine(onCard, moving, resumed) { card, isMoving, isResumed -> card && !isMoving && isResumed }
        .distinctUntilChanged()
        .collectLatest { stillOnCard ->
            if (stillOnCard) {
                delay(delayMs)
                openNext()
            }
        }
}

/** Whether this screen is in use: on top, with no navigation animation running, and the app open. */
internal fun Lifecycle.resumed(): Flow<Boolean> = currentStateFlow.map { it.isAtLeast(Lifecycle.State.RESUMED) }
