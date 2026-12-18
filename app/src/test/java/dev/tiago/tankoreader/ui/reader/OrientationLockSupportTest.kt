package dev.tiago.tankoreader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationLockSupportTest {

    @Test
    fun `phones keep the orientation lock`() {
        // 1080 × 2400 at 2.625 (411 dp wide).
        val smallest = OrientationLockSupport.smallestWidthDp(1080, 2400, 2.625f)

        assertEquals(411, smallest)
        assertTrue(OrientationLockSupport.isAvailable(smallest))
    }

    @Test
    fun `tablets do not offer it, in portrait or landscape`() {
        // 1600 × 2560 at 2.0: 800 dp; the same display turned sideways.
        assertFalse(OrientationLockSupport.isAvailable(OrientationLockSupport.smallestWidthDp(1600, 2560, 2f)))
        assertFalse(OrientationLockSupport.isAvailable(OrientationLockSupport.smallestWidthDp(2560, 1600, 2f)))
    }

    @Test
    fun `the limit is the system's 600 dp`() {
        assertTrue(OrientationLockSupport.isAvailable(599))
        assertFalse(OrientationLockSupport.isAvailable(600))
    }
}
