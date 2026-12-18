package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/**
 * Taps and double-taps in the middle of the reader, like `detectTapGestures`, except that a finger
 * that moves past the touch slop is a drag, never a tap. `detectTapGestures` only gives up a tap
 * when something consumes the moves, and a drag nothing used (a vertical swipe on a page that
 * cannot move, issue #43) reached it as a tap in the middle and toggled the controls.
 *
 * A gesture with more than one finger is never a tap either (a pinch whose first finger stays still).
 *
 * The moves are never consumed, so the page pan, the pager and the list see the drag as before;
 * only the down and the release of an accepted tap are, like `detectTapGestures`.
 * The travel is measured on the screen, not on the page: during a page-turn animation the page
 * slides under a finger that stays still, and that tap must still count.
 * [onTap] comes after the double-tap timeout when [onDoubleTap] is set.
 */
internal fun Modifier.readerTaps(
    key: Any?,
    onDoubleTap: ((Offset) -> Unit)? = null,
    onTap: (Offset) -> Unit,
): Modifier = composed {
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    onPlaced { placed[0] = it }.pointerInput(key) {
        fun onScreen(position: Offset): Offset = placed[0]?.takeIf { it.isAttached }?.localToRoot(position) ?: position

        /**
         * The release of a tap that started at [down], or null when it was consumed, moved, left the
         * bounds or another finger came down: a gesture with two fingers (a pinch) is never a tap,
         * even when the first finger stays still. Nothing of the pinch is consumed here.
         */
        suspend fun AwaitPointerEventScope.awaitTapUp(down: PointerInputChange): PointerInputChange? {
            val start = onScreen(down.position)
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.any { it.id != down.id }) return null
                val change = event.changes.firstOrNull { it.id == down.id } ?: return null
                if (change.changedToUp()) return if (change.isConsumed) null else change
                if (change.isConsumed || change.isOutOfBounds(size, extendedTouchPadding)) return null
                if ((onScreen(change.position) - start).getDistance() > viewConfiguration.touchSlop) return null
                // Like detectTapGestures: a move consumed after the Main pass also cancels the tap.
                if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) return null
            }
        }

        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            val up = awaitTapUp(down) ?: return@awaitEachGesture
            up.consume()
            if (onDoubleTap == null) {
                onTap(up.position)
                return@awaitEachGesture
            }
            val secondDown = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                var next: PointerInputChange
                do {
                    next = awaitFirstDown()
                } while (next.uptimeMillis - up.uptimeMillis < viewConfiguration.doubleTapMinTimeMillis)
                next
            }
            if (secondDown == null) {
                onTap(up.position)
                return@awaitEachGesture
            }
            secondDown.consume()
            val secondUp = awaitTapUp(secondDown)
            if (secondUp == null) {
                onTap(up.position)
            } else {
                secondUp.consume()
                onDoubleTap(secondUp.position)
            }
        }
    }
}
