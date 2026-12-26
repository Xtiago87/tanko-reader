package dev.tiago.tankoreader.ui.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoubleTapsTest {

    private val taps = DoubleTaps()

    private fun down(timeMs: Long) = taps.onDown(timeMs, doubleTapTimeoutMs = 300)

    @Test
    fun `the first tap is never the second of a double tap`() {
        down(10)
        assertFalse(taps.inSecondTap)
    }

    @Test
    fun `a touch right after another one is, until it ends`() {
        down(1_000)
        taps.onUp(1_050)
        down(1_349)
        assertTrue(taps.inSecondTap)
        taps.onUp(1_400)
        assertFalse(taps.inSecondTap)
    }

    @Test
    fun `a touch some time after another one is not`() {
        down(1_000)
        taps.onUp(1_050)
        down(1_350)
        assertFalse(taps.inSecondTap)
    }
}
