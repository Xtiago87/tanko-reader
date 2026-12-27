package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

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

    /** Page step for a horizontal swipe of [dx] pixels: the finger going left goes forward in LTR, back in RTL. */
    fun swipeStep(dx: Float, rtl: Boolean): Int = if ((dx < 0f) != rtl) 1 else -1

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
 *
 * The page turns only on a real lift. A cancel (the system took the touch for its back gesture, so
 * the app never sees the finger lift) does nothing: Compose delivers it as a release that is already
 * consumed when it reaches the first pass, and a lift that something else consumed is not ours either.
 *
 * A drag that starts in the system gesture area of the left or right edge ([systemGestureEdges]) is
 * the system's: in immersive mode the first swipe from the edge only brings the bars back and the app
 * receives it whole, as a normal drag. Its moves are consumed here, so the content below (the pager)
 * does not turn a page; a tap there (no movement) is still an edge tap.
 *
 * While [ownsSwipes] is true (the pager is animating and does not take touches, see PagedReader),
 * a horizontal swipe is reported to [onSwipe] (finger movement in pixels, left = negative), so a
 * swipe during a page-turn animation still turns a page. A drag the content below already used
 * (a pan of a zoomed or wide page consumes its moves in the Main pass) is never also a swipe.
 */
internal fun Modifier.edgeTaps(
    ownsSwipes: () -> Boolean = { false },
    onSwipe: (dx: Float) -> Unit = {},
    /** Width in pixels of the system gesture area on the left and right edges (back gesture). */
    systemGestureEdges: () -> Pair<Float, Float> = { 0f to 0f },
    onEdgeTap: (xFraction: Float) -> Unit,
): Modifier = composed {
    val latest by rememberUpdatedState(onEdgeTap)
    val latestSwipe by rememberUpdatedState(onSwipe)
    val latestOwnsSwipes by rememberUpdatedState(ownsSwipes)
    val latestGestureEdges by rememberUpdatedState(systemGestureEdges)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val width = size.width.coerceAtLeast(1)
            val fraction = down.position.x / width
            val edge = EdgeTaps.isEdge(fraction)
            val swipes = latestOwnsSwipes()
            val (gestureLeft, gestureRight) = latestGestureEdges()
            val systemEdge = down.position.x < gestureLeft || down.position.x > width - gestureRight
            if (!edge && !swipes) return@awaitEachGesture
            var moved = false
            // A move consumed by the content below (Main pass): seen on the same change one event later.
            var lastMove: PointerInputChange? = null
            var usedBelow = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (lastMove?.isConsumed == true) usedBelow = true
                // A second finger: a pinch, not a tap.
                if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                val travel = change.position - down.position
                // Started in the system gesture area: the moves are the system's, never a page swipe.
                if (systemEdge && change.pressed) change.consume()
                if (travel.getDistance() > viewConfiguration.touchSlop) {
                    if (!swipes && !systemEdge) return@awaitEachGesture
                    moved = true
                }
                if (change.pressed) lastMove = change
                if (!change.pressed) {
                    // Cancelled (system back gesture) or taken by someone else: neither a tap nor a swipe.
                    if (change.isConsumed) return@awaitEachGesture
                    when {
                        // The system's drag, seen only now (no move came before the lift): not a swipe,
                        // nor a tap for the content below.
                        moved && systemEdge -> change.consume()
                        moved -> if (!usedBelow && abs(travel.x) > abs(travel.y)) {
                            change.consume()
                            latestSwipe(travel.x)
                        }
                        edge -> {
                            change.consume()
                            latest(fraction)
                        }
                    }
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
