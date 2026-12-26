package dev.tiago.tankoreader.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Tells the second tap of a double tap, whatever screen each one lands on: after the first one
 * navigates, the second may hit a button of the new screen that the user has not even seen (#97).
 * It only watches ([watch]); no touch is consumed.
 */
internal class DoubleTaps {
    /** True while the touch being handled started right after another one ended. */
    var inSecondTap = false
        private set

    private var lastUp: Long? = null

    fun onDown(timeMs: Long, doubleTapTimeoutMs: Long) {
        inSecondTap = lastUp?.let { timeMs - it < doubleTapTimeoutMs } == true
    }

    /** The touch ended and every click of it was already delivered. */
    fun onUp(timeMs: Long) {
        inSecondTap = false
        lastUp = timeMs
    }
}

/** Shows [taps] every touch of this part of the screen before (down) and after (up) its children handle it. */
internal fun Modifier.watch(taps: DoubleTaps): Modifier = pointerInput(taps) {
    awaitEachGesture {
        var last = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).uptimeMillis
        taps.onDown(last, viewConfiguration.doubleTapTimeoutMillis)
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
                last = event.changes.maxOf { it.uptimeMillis }
            } while (event.changes.any { it.pressed })
        } finally {
            taps.onUp(last)
        }
    }
}
