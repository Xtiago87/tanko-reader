package dev.tiago.tankoreader.ui.reader

import android.content.pm.ActivityInfo

/**
 * "Travar orientação" (global preference, AGENTS.md §5): while it is on, the reader stays in
 * portrait ("Mantém em pé enquanto lê", mockup 07), whatever the state of the screen (loading,
 * error, ready).
 *
 * Several readers can be on screen at once: opening the next chapter replaces the reader, and the
 * old one is disposed only after the new one has started (navigation transition). Each reader
 * holds its own lock here, so the one leaving does not release the lock of the one arriving; the
 * activity is unlocked only when no reader asks for the lock. Main thread only.
 */
internal class OrientationLocks {
    private val holders = mutableMapOf<Any, Boolean>()

    /** [owner] wants the lock [locked]; returns the orientation the activity should request. */
    fun update(owner: Any, locked: Boolean): Int {
        holders[owner] = locked
        return orientation()
    }

    /** [owner] left the screen; returns the orientation the activity should request. */
    fun release(owner: Any): Int {
        holders.remove(owner)
        return orientation()
    }

    private fun orientation(): Int =
        if (holders.values.any { it }) ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}
