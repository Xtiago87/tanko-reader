package dev.tiago.tankoreader.ui.reader

import androidx.compose.ui.geometry.Offset

/**
 * Holds a one-finger drag back until it moves past the touch [slop], so a finger that goes down
 * and up without moving stays a tap (controls, edges, double-tap) instead of a pan of zero length.
 */
internal class DragSlop(private val slop: Float) {
    private var total = Offset.Zero

    var passed: Boolean = false
        private set

    /** Adds a move; returns the distance to apply now (everything held back when the slop is crossed), or null while held. */
    fun add(delta: Offset): Offset? {
        if (passed) return delta
        total += delta
        if (total.getDistance() < slop) return null
        passed = true
        return total
    }

    /** The gesture is already a drag (e.g. it started as a pinch): later moves apply at once. */
    fun accept() {
        passed = true
    }
}
