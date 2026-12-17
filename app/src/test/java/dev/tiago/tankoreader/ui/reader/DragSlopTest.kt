package dev.tiago.tankoreader.ui.reader

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DragSlopTest {

    @Test
    fun `a finger that does not move stays a tap`() {
        val drag = DragSlop(slop = 8f)

        assertNull(drag.add(Offset.Zero))
        assertNull(drag.add(Offset(3f, 4f)))
        assertFalse(drag.passed)
    }

    @Test
    fun `crossing the slop applies everything held back, then each move`() {
        val drag = DragSlop(slop = 8f)

        assertNull(drag.add(Offset(3f, 4f)))
        assertEquals(Offset(6f, 8f), drag.add(Offset(3f, 4f)))
        assertEquals(Offset(1f, 0f), drag.add(Offset(1f, 0f)))
    }

    @Test
    fun `after a pinch one finger pans at once`() {
        val drag = DragSlop(slop = 8f)

        drag.accept()

        assertEquals(Offset(1f, 1f), drag.add(Offset(1f, 1f)))
    }
}
