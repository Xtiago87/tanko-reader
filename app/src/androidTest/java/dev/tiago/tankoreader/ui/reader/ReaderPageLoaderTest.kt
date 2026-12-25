package dev.tiago.tankoreader.ui.reader

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.PixelSize
import dev.tiago.tankoreader.render.RenderedDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The pre-load window during quick taps (visual QA of PR #39): it follows the page the animation
 * goes to, and a render of a page that was passed over is cancelled so the target comes first.
 */
@RunWith(AndroidJUnit4::class)
class ReaderPageLoaderTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val loader = ReaderPageLoader(scope)
    private val document = FakeDocument(pageCount = 30)

    @After
    fun tearDown() {
        runBlocking(Dispatchers.Main) { loader.close() }
        scope.cancel()
    }

    private fun onMain(block: suspend () -> Unit) = runBlocking {
        withContext(Dispatchers.Main) { withTimeout(TIMEOUT_MS) { block() } }
    }

    private suspend fun open(startPage: Int) {
        loader.setSpec(PageSpec(PixelSize(100, 140), FitMode.PAGE, vertical = false))
        loader.attach(document, startPage)
    }

    private suspend fun awaitPages(expected: Set<Int>) {
        loader.pages.first { it.keys == expected }
    }

    @Test
    fun theWindowFollowsThePageTheAnimationGoesTo() = onMain {
        open(startPage = 0)
        awaitPages(setOf(0, 1, 2))
        document.calls.clear()

        // Ten quick taps: the animation goes to page 10 while page 0 is still the settled one.
        loader.setTargetPage(10)

        awaitPages(setOf(9, 10, 11, 12))
        assertEquals(10, document.calls.first())
        assertTrue("pages passed over are not rendered: ${document.calls}", document.calls.none { it in 3..8 })
    }

    @Test
    fun aRenderOfAPagePassedOverIsCancelledAndTheTargetComesFirst() = onMain {
        val stuck = document.hold(3)
        open(startPage = 1)
        // Page 3 (two ahead) is being rendered when the taps send the animation to page 10.
        stuck.started.await()

        loader.setTargetPage(10)

        awaitPages(setOf(9, 10, 11, 12))
        assertTrue("the render of page 3 was cancelled", stuck.cancelled.isCompleted)
        assertEquals(10, document.calls[document.calls.indexOf(3) + 1])
        assertFalse(3 in loader.pages.value)
    }

    @Test
    fun pagesThePagerStillDrawsKeepTheirBitmapButAreNotRenderedAgain() = onMain {
        open(startPage = 0)
        awaitPages(setOf(0, 1, 2))

        // Mid-animation, the pager still draws pages 0 and 1 while it heads to page 10.
        loader.setShownPages(0..1)
        loader.setTargetPage(10)

        awaitPages(setOf(0, 1, 9, 10, 11, 12))
        loader.setShownPages(9..10)
        awaitPages(setOf(9, 10, 11, 12))
    }

    /** Only opening the chapter has its own message for it: a page without space is a page that failed. */
    @Test
    fun aPageWithoutSpaceFailsAloneAndTheOthersStay() = onMain {
        document.failures[2] = PageRendererException.NoSpace()
        open(startPage = 0)

        loader.failed.first { it == setOf(2) }
        awaitPages(setOf(0, 1))
    }

    private class Hold {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
    }

    /** A document whose renders are instant, except the pages [hold] stops until released or cancelled. */
    private class FakeDocument(override val pageCount: Int) : RenderedDocument {
        val calls = mutableListOf<Int>()
        val failures = mutableMapOf<Int, PageRendererException>()
        private val holds = mutableMapOf<Int, Hold>()

        fun hold(page: Int) = Hold().also { holds[page] = it }

        override suspend fun pageSize(index: Int) = PageSize(100, 140)

        override suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap {
            calls += index
            failures[index]?.let { throw it }
            holds[index]?.let { hold ->
                hold.started.complete(Unit)
                try {
                    hold.release.await()
                } catch (e: CancellationException) {
                    hold.cancelled.complete(Unit)
                    throw e
                }
            }
            return createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
        }

        override suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: PageRegion): Bitmap =
            createBitmap(region.width.coerceAtLeast(1), region.height.coerceAtLeast(1))

        override fun close() = Unit
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
