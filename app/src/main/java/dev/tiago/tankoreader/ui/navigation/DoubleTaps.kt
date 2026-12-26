package dev.tiago.tankoreader.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * How far apart the two taps of a double tap can be: the smallest touch target. The 100 dp of Android's
 * own double tap would take in a chapter of the list and the button that comes in next to it.
 */
private val DOUBLE_TAP_DISTANCE = 48.dp

/**
 * Tells the second tap of a double tap, whatever screen each one lands on: after the first one
 * navigates, the second may hit a button of the new screen that the user has not even seen (#97).
 * The second tap is both quick and near the first: a quick one elsewhere is meant for what is there.
 * It only watches ([watch]); no touch is consumed.
 */
internal class DoubleTaps {
    /** True while the touch being handled started right after another one ended, and near it. */
    var inSecondTap = false
        private set

    private var lastDownAt: Offset? = null
    private var lastUp: Long? = null

    fun onDown(timeMs: Long, position: Offset, doubleTapTimeoutMs: Long, maxDistance: Float) {
        val quick = lastUp?.let { timeMs - it < doubleTapTimeoutMs } == true
        val near = lastDownAt?.let { (position - it).getDistance() < maxDistance } == true
        inSecondTap = quick && near
        lastDownAt = position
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
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        taps.onDown(down.uptimeMillis, down.position, viewConfiguration.doubleTapTimeoutMillis, DOUBLE_TAP_DISTANCE.toPx())
        var last = down.uptimeMillis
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
