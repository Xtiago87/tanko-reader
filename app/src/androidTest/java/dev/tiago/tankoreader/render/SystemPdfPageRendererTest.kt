package dev.tiago.tankoreader.render

import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SystemPdfPageRendererTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val renderer = SystemPdfPageRenderer(context)

    @Test
    fun rendersPagesAndRegionsAtTheRequestedSize() = runBlocking {
        val file = SyntheticPdf.create(File(context.cacheDir, "renderer-test.pdf"), pages = 3)
        renderer.open(Uri.fromFile(file)).use { doc ->
            assertEquals(3, doc.pageCount)
            assertEquals(PageSize(SyntheticPdf.PAGE_WIDTH, SyntheticPdf.PAGE_HEIGHT), doc.pageSize(1))

            val page = doc.renderPage(0, 600, 849)
            assertEquals(600, page.width)
            assertEquals(849, page.height)
            // Margins are not painted by the PDF: the renderer must fill them with white, not transparent.
            assertEquals(Color.WHITE, page.getPixel(2, 2))

            val region = doc.renderRegion(0, 2400, 3396, PageRegion(1200, 1000, 500, 700))
            assertEquals(500, region.width)
            assertEquals(700, region.height)
        }
    }

    @Test
    fun corruptedFileThrowsCorrupted() = runBlocking {
        val file = File(context.cacheDir, "corrupted.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        try {
            renderer.open(Uri.fromFile(file)).close()
            fail("Expected PageRendererException.Corrupted")
        } catch (e: PageRendererException.Corrupted) {
            // expected
        }
    }

    /** Issue #93: on Android 8, one bad PDF made the system engine refuse every PDF opened after it. */
    @Test
    fun goodFileOpensAfterACorruptedOne() = runBlocking {
        val bad = File(context.cacheDir, "corrupted-first.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        repeat(2) {
            assertTrue(openFailure(bad) is PageRendererException.Corrupted)
            assertGoodFileOpens()
        }
    }

    @Test
    fun goodFileOpensAfterAPasswordProtectedOne() = runBlocking {
        val locked = SyntheticPdf.createPasswordProtected(File(context.cacheDir, "locked-first.pdf"))
        repeat(2) {
            assertTrue(openFailure(locked) is PageRendererException.PasswordProtected)
            assertGoodFileOpens()
        }
    }

    /** The reader keeps a chapter open while covers and the next chapter are opened. */
    @Test
    fun openDocumentStillRendersAfterAnotherFileFails() = runBlocking {
        val file = SyntheticPdf.create(File(context.cacheDir, "open-first.pdf"), pages = 2)
        val bad = File(context.cacheDir, "corrupted-second.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        renderer.open(Uri.fromFile(file)).use { doc ->
            assertTrue(openFailure(bad) is PageRendererException.Corrupted)
            assertEquals(100, doc.renderPage(1, 100, 141).width)
            assertGoodFileOpens()
        }
    }

    private suspend fun openFailure(file: File): Throwable? =
        runCatching { renderer.open(Uri.fromFile(file)).close() }.exceptionOrNull()

    private suspend fun assertGoodFileOpens() {
        val file = SyntheticPdf.create(File(context.cacheDir, "good-after-bad.pdf"), pages = 2)
        renderer.open(Uri.fromFile(file)).use { doc ->
            assertEquals(2, doc.pageCount)
            assertEquals(100, doc.renderPage(0, 100, 141).width)
        }
    }

    @Test
    fun missingFileThrowsUnreadable() = runBlocking {
        try {
            renderer.open(Uri.fromFile(File(context.cacheDir, "does-not-exist.pdf"))).close()
            fail("Expected PageRendererException.Unreadable")
        } catch (e: PageRendererException.Unreadable) {
            // expected
        }
    }

    @Test
    fun renderingAfterCloseFailsCleanly() = runBlocking {
        val file = SyntheticPdf.create(File(context.cacheDir, "closed-test.pdf"), pages = 1)
        val doc = renderer.open(Uri.fromFile(file))
        doc.close()
        doc.close() // idempotent
        try {
            doc.renderPage(0, 100, 100)
            fail("Expected PageRendererException")
        } catch (e: PageRendererException) {
            assertTrue(e is PageRendererException.Unreadable)
        }
    }

    @Test
    fun pageOutOfRangeThrowsPageFailed() = runBlocking {
        val file = SyntheticPdf.create(File(context.cacheDir, "range-test.pdf"), pages = 2)
        renderer.open(Uri.fromFile(file)).use { doc ->
            for (index in listOf(-1, 2, 99)) {
                try {
                    doc.renderPage(index, 100, 100)
                    fail("Expected PageFailed for page $index")
                } catch (e: PageRendererException.PageFailed) {
                    // expected
                }
            }
            // The document is still usable after a failed page.
            assertEquals(100, doc.renderPage(1, 100, 141).width)
        }
    }

    @Test
    fun absurdBitmapSizeThrowsPageFailed() = runBlocking {
        val file = SyntheticPdf.create(File(context.cacheDir, "size-test.pdf"), pages = 1)
        renderer.open(Uri.fromFile(file)).use { doc ->
            try {
                doc.renderPage(0, 100_000, 100_000)
                fail("Expected PageFailed")
            } catch (e: PageRendererException.PageFailed) {
                // expected
            }
        }
    }

    /** Issue #14, item 1: an open cancelled mid-way must not leave its render thread (and file) behind. */
    @Test
    fun cancelledOpensDoNotLeakRenderThreads() = runBlocking {
        val file = SyntheticPdf.create(File(context.cacheDir, "cancel-test.pdf"), pages = 3)
        fun renderThreads() = Thread.getAllStackTraces().keys.count { it.name == "pdf-render" && it.isAlive }
        val before = renderThreads()
        repeat(20) { attempt ->
            val job = launch(Dispatchers.Default) { renderer.open(Uri.fromFile(file)).close() }
            if (attempt % 2 == 0) yield()
            job.cancelAndJoin()
        }
        // Executors shut down asynchronously: give the threads a moment to exit.
        withTimeout(5_000) {
            while (renderThreads() > before) delay(50)
        }
        assertEquals(before, renderThreads())
    }
}
