package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressSaverTest {

    @Test
    fun `every page change is saved`() = runTest {
        val saved = mutableListOf<Int>()
        val saver = ProgressSaver(backgroundScope) { saved += it }

        saver.onPage(1)
        runCurrent()
        saver.onPage(2)
        runCurrent()

        assertEquals(listOf(1, 2), saved)
    }

    @Test
    fun `fast flips while a write is running only save the latest page`() = runTest {
        val saved = mutableListOf<Int>()
        val gate = CompletableDeferred<Unit>()
        val saver = ProgressSaver(backgroundScope) {
            if (it == 1) gate.await()
            saved += it
        }

        saver.onPage(1)
        runCurrent()
        saver.onPage(2)
        saver.onPage(3)
        saver.onPage(4)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(1, 4), saved)
    }

    @Test
    fun `the same page is not written twice in a row`() = runTest {
        val saved = mutableListOf<Int>()
        val saver = ProgressSaver(backgroundScope) { saved += it }

        saver.onPage(5)
        runCurrent()
        saver.onPage(5)
        runCurrent()

        assertEquals(listOf(5), saved)
    }

    @Test
    fun `flush writes the last page after the reader scope is gone`() = runTest {
        val saved = mutableListOf<Int>()
        val readerScope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        val saver = ProgressSaver(readerScope) {
            if (it == 1) gate.await()
            saved += it
        }

        saver.onPage(1)
        saver.onPage(2)
        // The screen closes while page 1 is still being written: page 2 never was.
        readerScope.cancel()
        saver.flush(outlive = this)
        runCurrent()

        assertEquals(listOf(2), saved)
    }

    @Test
    fun `flush does nothing when the last page is already saved`() = runTest {
        val saved = mutableListOf<Int>()
        val readerScope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val saver = ProgressSaver(readerScope) { saved += it }

        saver.onPage(3)
        runCurrent()
        saver.flush(outlive = this)
        launch { }.join()
        runCurrent()

        assertEquals(listOf(3), saved)
    }
}
