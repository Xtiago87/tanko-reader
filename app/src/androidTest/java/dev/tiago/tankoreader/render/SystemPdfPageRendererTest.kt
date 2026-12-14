package dev.tiago.tankoreader.render

import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import kotlinx.coroutines.runBlocking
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
}
