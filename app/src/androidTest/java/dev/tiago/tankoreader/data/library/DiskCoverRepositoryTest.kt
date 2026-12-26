package dev.tiago.tankoreader.data.library

import android.graphics.Bitmap
import android.net.Uri
import android.system.OsConstants
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.comic.ArchiveFormat
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.testing.Fixtures
import dev.tiago.tankoreader.testing.FullDisk
import dev.tiago.tankoreader.ui.library.LocalCoverLoader
import dev.tiago.tankoreader.ui.library.RepositoryCoverLoader
import dev.tiago.tankoreader.ui.library.SeriesCover
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class DiskCoverRepositoryTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "cover-test")
    private val coverFolder = File(context.cacheDir, "covers")
    private lateinit var db: TankoDatabase

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        folder.deleteRecursively()
        folder.mkdirs()
        db = Room.inMemoryDatabaseBuilder(context, TankoDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
        folder.deleteRecursively()
    }

    /** Opens at once, and holds every document on its first page until [release]. Counts by the kind of the file. */
    private class SlowRenderer : PageRenderer {
        val release = CompletableDeferred<Unit>()
        val comics = AtomicInteger()
        val pdfs = AtomicInteger()
        val maxComics = AtomicInteger()
        val maxPdfs = AtomicInteger()

        override suspend fun open(uri: Uri): RenderedDocument {
            val isPdf = uri.path!!.endsWith(".pdf")
            val open = if (isPdf) pdfs else comics
            val now = open.incrementAndGet()
            (if (isPdf) maxPdfs else maxComics).accumulateAndGet(now, ::maxOf)
            return FakeDocument(beforePage = { release.await() }, onClose = { open.decrementAndGet() })
        }
    }

    private class FakeDocument(private val beforePage: suspend () -> Unit = {}, private val onClose: () -> Unit = {}) : RenderedDocument {
        override val pageCount = 1

        override suspend fun pageSize(index: Int): PageSize {
            beforePage()
            return PageSize(720, 1080)
        }

        override suspend fun renderPage(index: Int, width: Int, height: Int) = createBitmap(width, height)
        override suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: PageRegion): Bitmap {
            // Noise, for a JPEG that takes several writes.
            val random = Random(1)
            val pixels = IntArray(region.width * region.height) { random.nextInt() or (0xFF shl 24) }
            return createBitmap(region.width, region.height).apply { setPixels(pixels, 0, region.width, 0, 0, region.width, region.height) }
        }

        override fun close() = onClose()
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(10_000) { while (!condition()) delay(5) }

    /** Each comic may take a good part of the memory (the dictionary of a 7z); a PDF does not. */
    @Test
    fun comicCoversAreMadeOneAtATimeAndDoNotHoldThePdfOnes() = runBlocking {
        val renderer = SlowRenderer()
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val comics = listOf("1.cbz", "2.CB7", "3.cbt", "4.CBR").map { seriesOf(File(folder, it)) }
        val pdfs = listOf("1.pdf", "2.PDF", "3.pdf").map { seriesOf(File(folder, it.lowercase())) }

        val jobs = comics.map { async { covers.cover(it, 360) } }
        waitUntil { renderer.comics.get() > 0 }
        delay(200) // Time for a second comic to start, if it could.
        // The PDFs asked for after them do not wait for the comics, and are still two at a time.
        val pdfJobs = pdfs.map { async { covers.cover(it, 360) } }
        waitUntil { renderer.pdfs.get() == 2 }
        delay(200)
        assertEquals(1 to 2, renderer.maxComics.get() to renderer.maxPdfs.get())

        renderer.release.complete(Unit)
        withTimeout(10_000) { (jobs + pdfJobs).forEach { assertNotNull(it.await()) } }
        assertEquals(1 to 2, renderer.maxComics.get() to renderer.maxPdfs.get())
    }

    @Test
    fun aCancelledComicCoverGivesItsTurnBack() = runBlocking {
        val renderer = SlowRenderer()
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val (first, second, third) = listOf("1.cbz", "2.cbr", "3.cbt").map { seriesOf(File(folder, it)) }

        val drawing = async { covers.cover(first, 360) }
        waitUntil { renderer.comics.get() == 1 }
        val waiting = async { covers.cover(second, 360) }
        delay(200)
        assertEquals(1, renderer.maxComics.get())
        withTimeout(5_000) { waiting.cancelAndJoin() } // still in the queue
        withTimeout(5_000) { drawing.cancelAndJoin() } // in the middle of its turn
        assertEquals(0, renderer.comics.get())

        renderer.release.complete(Unit)
        for (series in listOf(third, second, first)) assertNotNull(withTimeout(5_000) { covers.cover(series, 360) })
    }

    /** Fails with [error] while it is set. */
    private class FailingRenderer(@Volatile var error: PageRendererException?) : PageRenderer {
        val opened = AtomicInteger()

        override suspend fun open(uri: Uri): RenderedDocument {
            opened.incrementAndGet()
            error?.let { throw it }
            return FakeDocument()
        }
    }

    @Test
    fun aCoverThatRanOutOfMemoryIsMadeLater() = runBlocking {
        val renderer = FailingRenderer(PageRendererException.OutOfMemory())
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        for (series in listOf(seriesOf(File(folder, "1.pdf")), seriesOf(File(folder, "1.cb7")))) {
            renderer.error = PageRendererException.OutOfMemory()
            assertNull(covers.cover(series, 360))
            renderer.error = null
            assertNotNull(covers.cover(series, 360))
        }
    }

    @Test
    fun aBrokenFileIsStillNotTriedAgain() = runBlocking {
        val renderer = FailingRenderer(PageRendererException.Corrupted())
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val series = seriesOf(File(folder, "1.cb7"))
        repeat(3) { assertNull(covers.cover(series, 360)) }
        assertEquals(1, renderer.opened.get())
    }

    /** On Android 8 the check of a PDF may fail for a reason that is not the file (#93). */
    @Test
    fun aCoverWhoseFileCouldNotBeReadForNowIsMadeLater() = runBlocking {
        val renderer = FailingRenderer(PageRendererException.Unreadable())
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val series = seriesOf(File(folder, "1.pdf"))
        assertNull(covers.cover(series, 360))
        renderer.error = null
        assertNotNull(covers.cover(series, 360))
    }

    /** The same answer may also be the file: one that kills the check every time, or that is gone. */
    @Test
    fun aFileThatIsNeverReadIsTriedOnlyAFewTimes() = runBlocking {
        val renderer = FailingRenderer(PageRendererException.Unreadable())
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val series = seriesOf(File(folder, "1.pdf"))
        repeat(10) { assertNull(covers.cover(series, 360)) }
        assertEquals(3, renderer.opened.get())
    }

    /** A screen left open asks once; coming back to it asks again. */
    @Test
    fun aCoverWithoutMemoryIsNotTriedInALoopWhileOnScreen() {
        val renderer = FailingRenderer(PageRendererException.OutOfMemory())
        val loader = RepositoryCoverLoader(DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve()))
        val series = runBlocking { seriesOf(File(folder, "1.cb7")) }
        var shown by mutableStateOf(true)
        var other by mutableIntStateOf(0)
        compose.setContent {
            CompositionLocalProvider(LocalCoverLoader provides loader) {
                Text("$other") // Something else on the screen changes.
                if (shown) SeriesCover(series, Modifier.width(100.dp))
            }
        }
        compose.waitUntil(5_000) { renderer.opened.get() == 1 }
        repeat(20) {
            compose.runOnIdle { other++ }
            Thread.sleep(50)
        }
        compose.waitForIdle()
        assertEquals(1, renderer.opened.get())

        compose.runOnIdle { shown = false }
        compose.waitForIdle()
        compose.runOnIdle { shown = true }
        compose.waitUntil(5_000) { renderer.opened.get() == 2 }
    }

    // The device is full: the system refuses with ENOSPC, for the cover of any format.

    private fun assertMadeLater(full: FullDisk) = runBlocking {
        for (name in listOf("1.pdf", "1.cb7", "1.cbr")) {
            full.isFull = true
            val renderer = FailingRenderer(null)
            // A new one each time: its folder is made on the first cover.
            val covers = DiskCoverRepository(context, db.documentDao(), renderer, full.disk)
            val series = seriesOf(File(folder, name))
            val before = coverFiles()
            assertNull(covers.cover(series, 360))
            assertEquals("nothing half done is left", before, coverFiles())
            full.isFull = false
            assertNotNull(name, covers.cover(series, 360))
            assertEquals(2, renderer.opened.get())
            assertTrue(coverFiles().none { it.endsWith(".tmp") })
        }
    }

    private fun coverFiles() = coverFolder.list().orEmpty().toSet()

    @Test
    fun aCoverWhoseFolderDidNotFitIsMadeLater() = assertMadeLater(FullDisk(FullDisk.At.FOLDER))

    @Test
    fun aCoverWhoseFileDidNotFitIsMadeLater() = assertMadeLater(FullDisk(FullDisk.At.CREATE))

    @Test
    fun aCoverThatStoppedHalfwayIsMadeLater() = assertMadeLater(FullDisk(FullDisk.At.WRITE))

    @Test
    fun aCoverThatCouldNotBeClosedIsMadeLater() = assertMadeLater(FullDisk(FullDisk.At.CLOSE))

    /** Compress may flush or not: what matters is that no cover is made of a refused one. */
    @Test
    fun aCoverRefusedForAnotherReasonLeavesNothingBehind() = runBlocking {
        for (at in listOf(FullDisk.At.FOLDER, FullDisk.At.CREATE, FullDisk.At.CLOSE)) {
            val renderer = FailingRenderer(null)
            val covers = DiskCoverRepository(context, db.documentDao(), renderer, FullDisk(at, errno = OsConstants.EACCES).disk)
            val series = seriesOf(File(folder, "$at.cbr"))
            val before = coverFiles()
            assertNull(covers.cover(series, 360))
            assertEquals("$at", before, coverFiles())
        }
    }

    /** renameTo only answers false: here the temporary file is gone when its turn comes. */
    @Test
    fun aCoverThatCouldNotBeRenamedIsMadeLater() = assertMadeLater(FullDisk(FullDisk.At.RENAME))

    @Test
    fun aReallyBrokenComicIsTriedOnlyOnce() = runBlocking {
        val whole = Fixtures.copy("Quadrinhos/Maré de Papel/Cap 02.cb7", File(folder, "Cap 02.cb7")).readBytes()
        val broken = File(folder, "quebrado.cb7").apply { writeBytes(whole.copyOf(whole.size / 2)) }
        val comics = ComicPageRenderer(context, DiskReserve())
        val opened = AtomicInteger()
        val renderer = object : PageRenderer {
            override suspend fun open(uri: Uri): RenderedDocument {
                opened.incrementAndGet()
                return comics.open(uri, ArchiveFormat.SEVEN_Z)
            }
        }
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val series = seriesOf(broken)
        repeat(3) { assertNull(covers.cover(series, 360)) }
        assertEquals(1, opened.get())
    }

    /** The other failures are kept until the app restarts, because the file itself is broken. */
    @Test
    fun aCoverThatDidNotFitOnTheDeviceIsMadeLater() = runBlocking {
        var free = 0L
        val comics = ComicPageRenderer(context, DiskReserve(minFreeBytes = 1_000) { free })
        val renderer = object : PageRenderer {
            override suspend fun open(uri: Uri): RenderedDocument = comics.open(uri, ArchiveFormat.SEVEN_Z)
        }
        val covers = DiskCoverRepository(context, db.documentDao(), renderer, DiskReserve())
        val series = seriesOf(Fixtures.copy("Quadrinhos/Maré de Papel/Cap 02.cb7", File(folder, "Cap 02.cb7")))

        assertNull(covers.cover(series, 360))
        free = Long.MAX_VALUE
        assertNotNull(covers.cover(series, 360))
    }

    // Issue #57: covers no series uses any more.

    @Test
    fun onlyCoversOfTheFirstFileOfASeriesAreKept() = runBlocking {
        val covers = DiskCoverRepository(context, db.documentDao(), FailingRenderer(null), DiskReserve())
        coverFolder.deleteRecursively()
        covers.deleteUnused(emptyList()) // No covers yet: nothing to do.

        val kept = seriesOf(File(folder, "1.pdf"))
        assertNotNull(covers.cover(kept, 360))
        val keptFiles = coverFiles()
        val replaced = seriesOf(File(folder, "2.pdf"))
        assertNotNull(covers.cover(replaced, 360))
        addDocument(replaced, File(folder, "0.pdf")) // Now the first one.
        File(coverFolder, "${"0".repeat(40)}.tmp").writeText("left by a process that died")
        assertEquals(3, coverFiles().size)

        covers.deleteUnused(db.documentDao().getByFolder(kept) + db.documentDao().getByFolder(replaced))

        assertEquals(keptFiles, coverFiles())
    }

    @Test
    fun aCoverBeingWrittenIsNotDeleted() = runBlocking {
        lateinit var covers: DiskCoverRepository
        var seen = emptySet<String>()
        val disk = DiskReserve(
            minFreeBytes = 0,
            openFile = { file ->
                object : FilterOutputStream(FileOutputStream(file)) {
                    override fun close() {
                        runBlocking { covers.deleteUnused(emptyList()) }
                        seen = coverFiles()
                        super.close()
                    }
                }
            },
            usableSpace = { Long.MAX_VALUE },
        )
        coverFolder.deleteRecursively()
        covers = DiskCoverRepository(context, db.documentDao(), FailingRenderer(null), disk)

        assertNotNull(covers.cover(seriesOf(File(folder, "1.pdf")), 360))
        assertTrue("$seen", seen.single().endsWith(".tmp"))
        assertEquals(1, coverFiles().size)

        covers.deleteUnused(emptyList()) // Nobody uses it now.
        assertEquals(emptySet<String>(), coverFiles())
    }

    /** The file may go at any moment between being saved and being read back. */
    @Test
    fun aCoverBeingReadIsNotDeleted() = runBlocking {
        val covers = DiskCoverRepository(context, db.documentDao(), FailingRenderer(null), DiskReserve())
        val cleaning = launch(Dispatchers.Default) {
            while (isActive) covers.deleteUnused(emptyList())
        }
        try {
            repeat(20) { assertNotNull("cover $it", covers.cover(seriesOf(File(folder, "$it.pdf")), 360)) }
        } finally {
            cleaning.cancelAndJoin()
        }
    }

    private suspend fun seriesOf(file: File): Long {
        val root = db.libraryRootDao().insert(LibraryRoot(treeUri = "content://teste/${file.name}", displayName = "Teste", position = 0))
        val series = db.folderDao().upsert(
            Folder(rootId = root, parentId = null, documentUri = "content://teste/serie/${file.name}", name = "Série", kind = FolderKind.SERIES, sortKey = "serie", lastModified = 0),
        )
        addDocument(series, file)
        return series
    }

    private suspend fun addDocument(series: Long, file: File) {
        db.documentDao().upsert(
            Document(
                // Never the same key as another run: covers stay in the cache of the app.
                folderId = series, documentUri = Uri.fromFile(file).toString(), name = file.name, mimeType = "", sortKey = file.name,
                sizeBytes = file.length(), lastModified = System.nanoTime(),
            ),
        )
    }
}
