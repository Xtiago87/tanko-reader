package dev.tiago.tankoreader.ui.navigation

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoubleTapsTest {

    private val taps = DoubleTaps()

    private fun down(timeMs: Long, y: Float = 500f) =
        taps.onDown(timeMs, Offset(100f, y), doubleTapTimeoutMs = 300, maxDistance = 48f)

    @Test
    fun `the first tap is never the second of a double tap`() {
        down(10)
        assertFalse(taps.inSecondTap)
    }

    @Test
    fun `a touch right after another one and near it is, until it ends`() {
        down(1_000)
        taps.onUp(1_050)
        down(1_349, y = 547f)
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

    @Test
    fun `a touch right after another one but elsewhere is not`() {
        down(1_000)
        taps.onUp(1_050)
        down(1_100, y = 548f)
        assertFalse(taps.inSecondTap)
    }

    @Test
    fun `each touch is compared with the one just before it`() {
        down(1_000, y = 100f)
        taps.onUp(1_050)
        down(1_100)
        taps.onUp(1_150)
        down(1_200)
        assertTrue(taps.inSecondTap)
    }
}
