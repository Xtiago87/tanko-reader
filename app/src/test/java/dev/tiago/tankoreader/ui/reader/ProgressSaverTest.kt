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
        val saver = ProgressSaver(backgroundScope, lastPage = LAST) { saved += it }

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
        val saver = ProgressSaver(backgroundScope, lastPage = LAST) {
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
        val saver = ProgressSaver(backgroundScope, lastPage = LAST) { saved += it }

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
        val saver = ProgressSaver(readerScope, lastPage = LAST) {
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
        val saver = ProgressSaver(readerScope, lastPage = LAST) { saved += it }

        saver.onPage(3)
        runCurrent()
        saver.flush(outlive = this)
        launch { }.join()
        runCurrent()

        assertEquals(listOf(3), saved)
    }

    @Test
    fun `going back from the last page during a slow write still saves the last page`() = runTest {
        val saved = mutableListOf<Int>()
        val gate = CompletableDeferred<Unit>()
        val saver = ProgressSaver(backgroundScope, lastPage = LAST) {
            if (it == LAST - 1) gate.await()
            saved += it
        }

        saver.onPage(LAST - 1)
        runCurrent()
        // While the penultimate page is being written: last page, then quickly back.
        saver.onPage(LAST)
        saver.onPage(LAST - 1)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(LAST - 1, LAST, LAST - 1), saved)
    }

    @Test
    fun `flush saves a last page that was replaced in the queue`() = runTest {
        val saved = mutableListOf<Int>()
        val readerScope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        val saver = ProgressSaver(readerScope, lastPage = LAST) {
            if (it == LAST - 2) gate.await()
            saved += it
        }

        saver.onPage(LAST - 2)
        saver.onPage(LAST)
        saver.onPage(LAST - 1)
        readerScope.cancel()
        saver.flush(outlive = this)
        runCurrent()

        assertEquals(listOf(LAST, LAST - 1), saved)
    }

    @Test
    fun `closing while the last page is being written still finishes the chapter`() = runTest {
        val saved = mutableListOf<Int>()
        val readerScope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        var attempts = 0
        val saver = ProgressSaver(readerScope, lastPage = LAST) {
            // Only the reader's own write of the last page hangs; the one after closing goes through.
            if (it == LAST && attempts++ == 0) gate.await()
            saved += it
        }

        saver.onPage(LAST - 1)
        // The last page starts being written and the write is still running...
        saver.onPage(LAST)
        // ...when the user goes back one page and closes the reader (the write is cancelled).
        saver.onPage(LAST - 1)
        readerScope.cancel()
        saver.flush(outlive = this)
        runCurrent()

        assertEquals(listOf(LAST - 1, LAST, LAST - 1), saved)
    }

    private companion object {
        const val LAST = 9
    }
}
