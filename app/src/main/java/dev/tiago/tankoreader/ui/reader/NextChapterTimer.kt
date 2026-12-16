package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** Time on the "Próximo" card before the next chapter opens (250 ms fade + a beat to read it). */
internal const val NEXT_CHAPTER_DELAY_MS = 900L

/**
 * Opens the next chapter once the reader has stayed on the "Próximo" card for [delayMs].
 * [onCard] says whether the card is the current item; leaving it before the delay ends (back to the
 * last page) cancels the pending opening, because each new value restarts the wait (collectLatest).
 */
internal suspend fun openNextWhenSettledOnCard(
    onCard: Flow<Boolean>,
    delayMs: Long = NEXT_CHAPTER_DELAY_MS,
    openNext: () -> Unit,
) {
    onCard.distinctUntilChanged().collectLatest { isOnCard ->
        if (isOnCard) {
            delay(delayMs)
            openNext()
        }
    }
}
