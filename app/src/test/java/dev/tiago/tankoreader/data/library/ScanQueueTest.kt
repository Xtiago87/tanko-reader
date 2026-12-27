package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.domain.model.ScanState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class ScanQueueTest {

    /** Each scan blocks until the test releases it, so "running" and "waiting" can be observed. */
    private class Recorder {
        val started = mutableListOf<Long?>()
        val gates = mutableListOf<CompletableDeferred<Unit>>()

        suspend fun scan(rootId: Long?) {
            started += rootId
            val gate = CompletableDeferred<Unit>()
            gates += gate
            gate.await()
        }

        fun finishCurrent(scope: TestScope) {
            gates.last().complete(Unit)
            scope.runCurrent()
        }
    }

    @Test
    fun `folder added while a full scan is running is scanned afterwards`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(null) // startup full scan
        runCurrent()
        assertEquals(listOf<Long?>(null), recorder.started)

        queue.request(7) // addRoot(7) while the full scan runs (it read the root list before 7 existed)
        recorder.finishCurrent(this)

        assertEquals(listOf(null, 7L), recorder.started)
        recorder.finishCurrent(this)
        assertEquals(ScanState.Idle, queue.state.value)
    }

    @Test
    fun `same request while it is running is queued once more`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(3)
        runCurrent()
        queue.request(3) // e.g. folder picked again to renew its permission
        recorder.finishCurrent(this)

        assertEquals(listOf<Long?>(3L, 3L), recorder.started)
        recorder.finishCurrent(this)
    }

    @Test
    fun `repeated requests still waiting are dropped`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(1)
        runCurrent()
        queue.request(2)
        queue.request(2) // duplicate of a waiting request
        queue.request(null)
        queue.request(5) // covered by the waiting full scan
        queue.request(null) // duplicate of a waiting full scan

        recorder.finishCurrent(this)
        recorder.finishCurrent(this)
        recorder.finishCurrent(this)

        assertEquals(listOf(1L, 2L, null), recorder.started)
        assertEquals(ScanState.Idle, queue.state.value)
    }

    @Test
    fun `state shows the running target and goes idle at the end`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(4)
        runCurrent()
        assertEquals(ScanState.Scanning(4), queue.state.value)
        queue.request(null)
        recorder.finishCurrent(this)
        assertEquals(ScanState.Scanning(null), queue.state.value)
        recorder.finishCurrent(this)

        assertEquals(ScanState.Idle, queue.state.value)
    }

    @Test
    fun `an automatic scan shows as soon as the user asks for one`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(null, automatic = true)
        runCurrent()
        assertEquals(ScanState.Scanning(null, automatic = true), queue.state.value)
        queue.request(null)
        assertEquals(ScanState.Scanning(null), queue.state.value)

        recorder.finishCurrent(this)
        assertEquals(ScanState.Scanning(null), queue.state.value)
        recorder.finishCurrent(this)
        assertEquals(ScanState.Idle, queue.state.value)
    }

    @Test
    fun `asking for a waiting automatic scan makes it visible without repeating it`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(1)
        runCurrent()
        queue.request(null, automatic = true)
        queue.request(null)
        recorder.finishCurrent(this)
        assertEquals(ScanState.Scanning(null), queue.state.value)
        recorder.finishCurrent(this)

        assertEquals(listOf(1L, null), recorder.started)
    }

    @Test
    fun `an automatic scan no longer due is skipped, unless somebody asked for it`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)

        queue.request(1)
        runCurrent()
        queue.request(null, automatic = true) { false }
        recorder.finishCurrent(this)
        assertEquals(listOf<Long?>(1L), recorder.started)
        assertEquals(ScanState.Idle, queue.state.value)

        queue.request(1)
        runCurrent()
        queue.request(null, automatic = true) { false }
        queue.request(null)
        recorder.finishCurrent(this)
        assertEquals(listOf(1L, 1L, null), recorder.started)
        recorder.finishCurrent(this)
    }

    @Test
    fun `waiting for the queue includes a request that did not start yet`() = runTest {
        val recorder = Recorder()
        val queue = ScanQueue(this, recorder::scan)
        assertFalse(queue.isBusy)

        queue.request(null)
        assertEquals(ScanState.Idle, queue.state.value)
        assertTrue(queue.isBusy)
        val waiting = launch { queue.awaitIdle() }
        runCurrent()
        queue.request(null)
        recorder.finishCurrent(this)
        assertTrue(waiting.isActive)
        recorder.finishCurrent(this)

        assertTrue(waiting.isCompleted)
        assertFalse(queue.isBusy)
    }
}
