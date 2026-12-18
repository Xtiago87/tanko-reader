package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Taps on the edges of the reader (AGENTS.md §5: the sides turn the page, the middle toggles the
 * controls). Since the visual QA of PR #39, the double-tap zoom exists only in the middle: a tap on
 * an edge turns the page at once, without waiting to see whether a second tap comes, and quick taps
 * in a row each turn one page ([PageTapQueue]).
 */
internal object EdgeTaps {

    /** Fraction of the width on each side that turns the page. */
    const val ZONE = 0.3f

    /** Whether a tap at [xFraction] of the width is on an edge (turns the page). */
    fun isEdge(xFraction: Float): Boolean = xFraction < ZONE || xFraction > 1f - ZONE

    /** What a tap at [xFraction] of the screen width does; the edges swap sides in RTL. */
    fun action(xFraction: Float, rtl: Boolean): TapAction = when {
        xFraction < ZONE -> if (rtl) TapAction.NEXT else TapAction.PREVIOUS
        xFraction > 1f - ZONE -> if (rtl) TapAction.PREVIOUS else TapAction.NEXT
        else -> TapAction.CONTROLS
    }
}

enum class TapAction { PREVIOUS, NEXT, CONTROLS }

/**
 * Put it on a layer that does not move with the pages (above the pager or the list): the zones are
 * fixed to the screen, so a tap on the right edge stays a right-edge tap while a page slides by.
 * Reports taps on the edges right away ([onEdgeTap] gets the x position as a fraction of the width)
 * and hides them from the tap detectors below (Main pass), so they never become a double-tap.
 * Runs in the Initial pass and consumes only the lift of a finger that did not move: swipes from
 * the edge, pinches and taps in the middle go on as before.
 */
internal fun Modifier.edgeTaps(onEdgeTap: (xFraction: Float) -> Unit): Modifier = composed {
    val latest by rememberUpdatedState(onEdgeTap)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val width = size.width.coerceAtLeast(1)
            val fraction = down.position.x / width
            if (!EdgeTaps.isEdge(fraction)) return@awaitEachGesture
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                // A second finger: a pinch, not a tap.
                if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
                if (!change.pressed) {
                    change.consume()
                    latest(fraction)
                    return@awaitEachGesture
                }
            }
        }
    }
}

/**
 * Edge taps in a row each turn one page, also while the previous turn is still animating: the next
 * target counts from the page the running animation goes to, not from the page on screen.
 * Main thread only.
 */
internal class PageTapQueue {
    private var pending: Int? = null

    /** Page to animate to for a tap moving by [delta] from [current]; null when it would leave 0 until [count]. */
    fun target(current: Int, delta: Int, count: Int): Int? {
        val target = (pending ?: current) + delta
        if (target !in 0 until count) return null
        pending = target
        return target
    }

    /** The animation to [target] ended (done, or stopped by a swipe): later taps count from the page on screen again. */
    fun finished(target: Int) {
        if (pending == target) pending = null
    }

    /** A jump (slider) replaces any pending tap. */
    fun reset() {
        pending = null
    }
}
