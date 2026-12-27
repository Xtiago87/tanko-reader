package dev.tiago.tankoreader.render

import android.app.ActivityManager
import android.content.ContextWrapper
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.DeadObjectException
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.Os
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.TankoReaderApp
import dev.tiago.tankoreader.render.pdf.PdfCheckProvider
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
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

    /** Covers are generated while the reader opens chapters: a bad file must not spoil the others. */
    @Test
    fun goodAndBadFilesCanBeOpenedAtTheSameTime() = runBlocking {
        val good = SyntheticPdf.create(File(context.cacheDir, "parallel-good.pdf"), pages = 1)
        val bad = File(context.cacheDir, "parallel-bad.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        val failures = List(12) { index ->
            async(Dispatchers.Default) { openFailure(if (index % 2 == 0) bad else good) }
        }.awaitAll()
        failures.forEachIndexed { index, failure ->
            if (index % 2 == 0) assertTrue(failure is PageRendererException.Corrupted) else assertNull(failure)
        }
    }

    /** Without a valid answer nobody knows if the file is good: it must not reach the engine of the app. */
    @Test
    fun aCheckWithoutAValidAnswerKeepsTheFileAwayFromTheEngine() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        val bad = File(context.cacheDir, "corrupted-unchecked.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        for (check in listOf("noanswer", "unknownanswer")) {
            assertUnreadable(check, openFailure(bad, rendererCheckedBy(check)))
            assertGoodFileOpens()
        }
    }

    /** Here nobody else gets rid of the process a bad file spoiled: it must not judge the next file. */
    @Test
    fun aSpoiledCheckProcessDoesNotRefuseTheNextFile() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        val bad = File(context.cacheDir, "corrupted-spoils.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        // The process may still have to end itself because of the file of another test.
        val answer = (1..3).firstNotNullOf { askTheCheck(bad).getOrNull() }
        assertTrue("The file must be refused", answer.getInt("result") > 0)
        assertGoodFileOpens()
    }

    @Test
    fun goodFileOpensAfterThreeBadOnesInARow() = runBlocking {
        val bad = File(context.cacheDir, "corrupted-row.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        repeat(3) {
            val failure = openFailure(bad)
            assertTrue("$failure", failure is PageRendererException.Corrupted)
        }
        assertGoodFileOpens()
    }

    /** An Error that escaped the check would hold it for minutes on Android 8.1, behind a crash dialog. */
    @Test
    fun theCheckEndsItsOwnProcessOnAnUnexpectedFailure() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        assertGoodFileOpens() // The process is not a spoiled one, which would end anyway.
        val failure = askTheCheck(null).exceptionOrNull()
        assertTrue("$failure", failure is DeadObjectException)
        assertGoodFileOpens()
    }

    /** Calls PdfCheckProvider as the app does, without its retries. */
    private fun askTheCheck(file: File?): Result<Bundle?> {
        val uri = Uri.parse("content://${context.packageName}.pdfcheck")
        val fd = file?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
        return fd.use {
            context.contentResolver.acquireUnstableContentProviderClient(uri)!!.use { check ->
                runCatching { check.call("check", null, Bundle().apply { putParcelable("file", fd) }) }
            }
        }
    }

    /** A check that fails says nothing about the file: a good one is not reported as corrupted or locked. */
    @Test
    fun aGoodFileIsNotBlamedWhenTheCheckFails() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        val good = SyntheticPdf.create(File(context.cacheDir, "good-unchecked.pdf"), pages = 1)
        for (check in listOf("dies", "refuses", "missing")) {
            assertUnreadable(check, openFailure(good, rendererCheckedBy(check)))
            assertEquals(check, 0, openDescriptors(good))
        }
        assertNull(openFailure(good))
    }

    @Test
    fun runningOutOfMemoryInTheCheckIsReportedAsOutOfMemory() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        val good = SyntheticPdf.create(File(context.cacheDir, "good-no-memory.pdf"), pages = 1)
        val failure = openFailure(good, rendererCheckedBy("outofmemory"))
        assertTrue("$failure", failure is PageRendererException.OutOfMemory)
        assertEquals(0, openDescriptors(good))
    }

    /** Issue #105: a file that hung the engine held every PDF opened after it, forever. */
    @Test
    fun aFileThatHangsTheCheckIsRefusedAndTheNextOneOpens() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        val hung = async(Dispatchers.Default) {
            val start = System.nanoTime()
            val failure = runCatching { renderer.open(Uri.parse("content://slowfiles/endless")).close() }.exceptionOrNull()
            failure to (System.nanoTime() - start) / 1_000_000
        }
        delay(2_000) // Lets the hung file reach the check first.
        assertTrue("The file must still be in the check", hung.isActive)
        // Not in this thread: a check cannot be cancelled, and the test must fail instead of hanging.
        val next = async(Dispatchers.Default) { assertGoodFileOpens() }
        val finished = withTimeoutOrNull(2 * PdfCheckProvider.TIME_LIMIT_MILLIS) { hung.await().also { next.await() } }
        // Less than two limits for both files: the hung one was not tried again.
        while (finished == null && !hung.isCompleted) { // Without this the failure would hang the suite.
            checkProcess()?.let(Process::killProcess)
            delay(500)
        }
        assertTrue("The check did not end", finished != null)
        assertUnreadable("hung after ${finished!!.second} ms", finished.first)
        assertTrue("${finished.second} ms", finished.second >= PdfCheckProvider.TIME_LIMIT_MILLIS)
    }

    /** The time limit is of one file: it must not end the process after the answer, nor during the next file. */
    @Test
    fun theTimeLimitOfAFileDoesNotReachTheNextOne() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        assertGoodFileOpens() // Leaves a process that no bad file spoiled.
        val process = checkProcess()
        assertNotNull(process)
        val hung = async(Dispatchers.Default) {
            delay(PdfCheckProvider.TIME_LIMIT_MILLIS / 4)
            runCatching { renderer.open(Uri.parse("content://slowfiles/endless")).close() }
        }
        delay(PdfCheckProvider.TIME_LIMIT_MILLIS + 5_000) // Past the limit of the first file, before the one of the second.
        assertEquals(process, checkProcess())
        assertTrue(hung.await().exceptionOrNull() is PageRendererException.Unreadable)
    }

    private fun checkProcess(): Int? = context.getSystemService(ActivityManager::class.java).runningAppProcesses
        .orEmpty()
        .singleOrNull { it.processName.endsWith(":pdfcheck") }?.pid

    /** A renderer whose PDFs are checked by one of [dev.tiago.tankoreader.testing.FailingPdfChecks]. */
    private fun rendererCheckedBy(name: String) = SystemPdfPageRenderer(
        object : ContextWrapper(context) {
            override fun getPackageName() = name
        },
    )

    private fun assertUnreadable(check: String, failure: Throwable?) =
        assertTrue("$check: $failure", failure is PageRendererException.Unreadable)

    private fun openDescriptors(file: File) = File("/proc/self/fd").listFiles().orEmpty()
        .count { runCatching { Os.readlink(it.path) }.getOrNull() == file.canonicalPath }

    /** On Android 8 PDFs are checked in another process, which also runs TankoReaderApp.onCreate. */
    @Test
    fun checkingAPdfKeepsTheTemporaryPagesOfAnOpenComic() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
        val bad = File(context.cacheDir, "corrupted-comic.pdf").apply { writeText("%PDF-1.7 this is not a pdf") }
        // This process also deletes leftovers when it starts: wait for it to finish.
        (context.applicationContext as TankoReaderApp).scope.coroutineContext.job.children.toList().joinAll()
        val page = File(context.cacheDir, "comics/open-comic/page").apply {
            parentFile!!.mkdirs()
            writeText("page")
        }
        try {
            openFailure(bad) // Ends the current check process, so the next file starts a new one.
            assertGoodFileOpens()
            delay(1_000) // Nothing signals a deletion that must not happen: give it time to show up.
            assertTrue(page.exists())
        } finally {
            page.parentFile!!.deleteRecursively()
        }
    }

    private suspend fun openFailure(file: File, renderer: PageRenderer = this.renderer): Throwable? =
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
