package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.domain.model.ScanState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real queue with virtual time; each scan takes [SCAN_MS]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReturnScanTest {

    private class Harness(private val test: TestScope) {
        /** Start time and whether it was automatic, of every full scan. */
        val scans = mutableListOf<Pair<Long, Boolean>>()
        lateinit var returnScan: ReturnScan

        /** The thread stops between deciding to scan and asking for it, as the system may do at any time. */
        var pauseBeforeRequestMs = 0L
        val queue: ScanQueue = ScanQueue(test.backgroundScope) { rootId -> scan(rootId) }

        init {
            returnScan = ReturnScan(test.backgroundScope, queue.state, { test.currentTime }) { stillDue ->
                if (pauseBeforeRequestMs == 0L) {
                    queue.request(null, automatic = true, stillDue)
                } else {
                    test.backgroundScope.launch {
                        delay(pauseBeforeRequestMs)
                        queue.request(null, automatic = true, stillDue)
                    }
                }
            }
        }

        private suspend fun scan(rootId: Long?) {
            if (rootId != null) return delay(SCAN_MS)
            scans += test.currentTime to (queue.state.value as ScanState.Scanning).automatic
            returnScan.trackFullScan { delay(SCAN_MS) }
        }

        val times get() = scans.map { it.first }

        fun leaveAndReturn(awayMs: Long = 0) {
            returnScan.onBackground()
            test.advanceTimeBy(awayMs)
            returnScan.onForeground()
            test.runCurrent()
        }

        /** The scan of opening the app, finished at [SCAN_MS]. */
        fun open() {
            returnScan.onForeground()
            queue.request(null)
            test.advanceTimeBy(SCAN_MS + 1)
        }
    }

    @Test
    fun `opening the app is not a return`() = runTest {
        val h = Harness(this)
        h.returnScan.onForeground()
        advanceTimeBy(60_000)
        assertEquals(emptyList<Long>(), h.times)
    }

    @Test
    fun `returning after the interval scans at once and is marked automatic`() = runTest {
        val h = Harness(this)
        h.open()
        h.leaveAndReturn(awayMs = 60_000)
        assertEquals(listOf(0L to false, SCAN_MS + 1 + 60_000 to true), h.scans)
    }

    @Test
    fun `quick return waits for the interval instead of being lost`() = runTest {
        val h = Harness(this)
        h.open()
        h.leaveAndReturn(awayMs = 2_000)
        assertEquals(listOf(0L), h.times)
        advanceTimeBy(60_000)
        assertEquals(listOf(0L, SCAN_MS + INTERVAL), h.times)
    }

    @Test
    fun `alternating apps quickly makes a single scan`() = runTest {
        val h = Harness(this)
        h.open()
        repeat(8) { h.leaveAndReturn(awayMs = 1_000) }
        advanceTimeBy(60_000)
        assertEquals(listOf(0L, SCAN_MS + INTERVAL), h.times)
    }

    @Test
    fun `returning during a scan never starts a second one beside it`() = runTest {
        val h = Harness(this)
        h.queue.request(null)
        advanceTimeBy(SCAN_MS / 2)
        h.leaveAndReturn()
        h.leaveAndReturn()
        advanceTimeBy(SCAN_MS / 2 + 1)
        // The running scan may have listed the folder before the file was there: one more, later.
        assertEquals(listOf(0L), h.times)
        advanceTimeBy(60_000)
        assertEquals(listOf(0L, SCAN_MS + INTERVAL), h.times)
    }

    @Test
    fun `a scan asked for by the user after the return replaces the waiting one`() = runTest {
        val h = Harness(this)
        h.open()
        h.leaveAndReturn(awayMs = 2_000)
        h.queue.request(null)
        advanceTimeBy(60_000)
        assertEquals(2, h.scans.size)
        assertEquals(false, h.scans.last().second)
    }

    @Test
    fun `a manual scan that slips in before the automatic one is queued replaces it`() = runTest {
        // Asked for while the manual scan runs, and right after it ended.
        for (pause in listOf(SCAN_MS / 2, SCAN_MS + 1)) {
            val h = Harness(this)
            h.pauseBeforeRequestMs = pause
            h.leaveAndReturn(awayMs = 1)
            h.queue.request(null)
            advanceTimeBy(60_000)
            assertEquals("pause $pause", listOf(false), h.scans.map { it.second })
        }
    }

    @Test
    fun `the interval counts from a manual scan too`() = runTest {
        val h = Harness(this)
        h.pauseBeforeRequestMs = SCAN_MS / 2
        h.leaveAndReturn(awayMs = 1)
        h.queue.request(null)
        advanceTimeBy(SCAN_MS + 1)
        h.leaveAndReturn(awayMs = 1_000)
        advanceTimeBy(60_000)

        assertEquals(listOf(false, true), h.scans.map { it.second })
        val gap = h.times[1] - (h.times[0] + SCAN_MS)
        assertTrue("$gap ms after the manual scan", gap >= INTERVAL)
    }

    @Test
    fun `leaving again cancels the waiting scan`() = runTest {
        val h = Harness(this)
        h.open()
        h.leaveAndReturn(awayMs = 2_000)
        h.returnScan.onBackground()
        advanceTimeBy(60_000)
        assertEquals(listOf(0L), h.times)
    }

    @Test
    fun `a return is no longer due once another full scan started`() = runTest {
        val app = Harness(this)
        app.open()
        app.leaveAndReturn()

        app.queue.request(null)
        runCurrent()

        assertFalse(app.returnScan.isDue)
    }

    @Test
    fun `a return is due until its scan is asked for`() = runTest {
        val app = Harness(this)
        app.open()
        assertFalse(app.returnScan.isDue)

        app.leaveAndReturn()
        assertTrue(app.returnScan.isDue)
        advanceTimeBy(ReturnScan.MIN_INTERVAL_MS + 1)
        runCurrent()

        assertFalse(app.returnScan.isDue)
        assertEquals(2, app.scans.size)
    }

    private companion object {
        const val SCAN_MS = 500L
        const val INTERVAL = ReturnScan.MIN_INTERVAL_MS
    }
}
