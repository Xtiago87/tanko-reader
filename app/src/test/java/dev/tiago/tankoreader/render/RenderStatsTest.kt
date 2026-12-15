package dev.tiago.tankoreader.render

import org.junit.Assert.assertEquals
import org.junit.Test

class RenderStatsTest {

    @Test
    fun `average, last and max follow the recorded renders`() {
        val stats = RenderStats()
        assertEquals(0.0, stats.averageMs, 0.0)
        stats.record(10.0)
        stats.record(30.0)
        stats.record(20.0)
        assertEquals(3, stats.count)
        assertEquals(20.0, stats.averageMs, 0.001)
        assertEquals(20.0, stats.lastMs, 0.001)
        assertEquals(30.0, stats.maxMs, 0.001)
    }

    @Test
    fun `reset clears everything`() {
        val stats = RenderStats()
        stats.record(42.0)
        stats.reset()
        assertEquals(0, stats.count)
        assertEquals(0.0, stats.averageMs, 0.0)
        assertEquals(0.0, stats.maxMs, 0.0)
    }
}
