package dev.tiago.tankoreader.ui.reader

import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
import org.junit.Assert.assertEquals
import org.junit.Test

class OrientationLocksTest {

    @Test
    fun `the lock keeps the reader in portrait, and turning it off releases it`() {
        val locks = OrientationLocks()
        val reader = Any()

        assertEquals(SCREEN_ORIENTATION_USER_PORTRAIT, locks.update(reader, locked = true))
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, locks.update(reader, locked = false))
    }

    @Test
    fun `closing the reader releases the lock`() {
        val locks = OrientationLocks()
        val reader = Any()
        locks.update(reader, locked = true)

        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, locks.release(reader))
    }

    @Test
    fun `the chapter being left does not unlock the next one`() {
        val locks = OrientationLocks()
        val current = Any()
        val next = Any()
        locks.update(current, locked = true)

        // The next chapter starts while still loading the preference, then the old reader is disposed.
        assertEquals(SCREEN_ORIENTATION_USER_PORTRAIT, locks.update(next, locked = false))
        assertEquals(SCREEN_ORIENTATION_USER_PORTRAIT, locks.update(next, locked = true))
        assertEquals(SCREEN_ORIENTATION_USER_PORTRAIT, locks.release(current))
        assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, locks.release(next))
    }
}
