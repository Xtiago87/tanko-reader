package dev.tiago.tankoreader.ui.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemBarsRequestsTest {

    @Test
    fun `the reader hides the bars and shows them with the controls`() {
        val bars = SystemBarsRequests()
        val reader = Any()

        assertFalse(bars.update(reader, show = false))
        assertTrue(bars.update(reader, show = true))
    }

    @Test
    fun `leaving the reader for the series shows the bars`() {
        val bars = SystemBarsRequests()
        val reader = Any()
        bars.update(reader, show = false)

        assertTrue(bars.release(reader))
    }

    @Test
    fun `the chapter being left does not show the bars over the next one`() {
        val bars = SystemBarsRequests()
        val current = Any()
        val next = Any()
        // Controls open on the old chapter ("Próximo" pill), then the next chapter starts immersive.
        bars.update(current, show = true)

        assertFalse(bars.update(next, show = false))
        // The old reader is disposed after the transition.
        assertFalse(bars.release(current))
        // Then the new one goes back to the series.
        assertTrue(bars.release(next))
    }

    @Test
    fun `the chapter being left cannot hide the bars of the next one`() {
        val bars = SystemBarsRequests()
        val current = Any()
        val next = Any()
        bars.update(current, show = false)
        // The next chapter failed to open: its error screen shows the bars.
        bars.update(next, show = true)

        assertTrue(bars.update(current, show = false))
        assertTrue(bars.release(current))
    }

    /** The icons go back to the app's theme only then: the next chapter is still black (issue #109). */
    @Test
    fun `the bars are the app's again only when the last reader leaves`() {
        val bars = SystemBarsRequests()
        val current = Any()
        val next = Any()
        bars.update(current, show = true)
        bars.update(next, show = true)

        bars.release(current)
        assertFalse(bars.isEmpty)
        bars.release(next)
        assertTrue(bars.isEmpty)
    }
}
