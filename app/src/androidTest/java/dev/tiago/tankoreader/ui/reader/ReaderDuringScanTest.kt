package dev.tiago.tankoreader.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.library.DiskCoverRepository
import dev.tiago.tankoreader.data.library.RoomLibraryScanner
import dev.tiago.tankoreader.data.library.RootAccess
import dev.tiago.tankoreader.data.library.SafDocumentFingerprinter
import dev.tiago.tankoreader.data.library.SafDocumentTreeSource
import dev.tiago.tankoreader.data.reader.ChapterLoader
import dev.tiago.tankoreader.data.reader.RoomReaderRepository
import dev.tiago.tankoreader.data.reader.RoomReaderStore
import dev.tiago.tankoreader.data.readingsettings.RoomReadingSettingsRepository
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.render.FormatPageRenderer
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import dev.tiago.tankoreader.testing.Fixtures
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.TestEntryPoint
import dev.tiago.tankoreader.testing.cancelAndWait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch

/**
 * Issue #108: a chapter opened before the scan has seen what changed on disk. The real reader, scanner,
 * database and page engines. The files have different page counts, which tells whose pages are open.
 */
@RunWith(AndroidJUnit4::class)
class ReaderDuringScanTest {

    @get:Rule
    val timeout: Timeout = Timeout.seconds(60)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val disk = FolderDocumentsProvider.folder(context)
    private val series = File(disk, "Mangá/Lua de Sal")
    private val screens = ViewModelStore()

    private lateinit var db: TankoDatabase
    private lateinit var scanner: RoomLibraryScanner
    private lateinit var repository: RoomReaderRepository
    private var rootId = 0L
    private var heldScan: CountDownLatch? = null

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        db = Room.inMemoryDatabaseBuilder(context, TankoDatabase::class.java).build()
        scanner = RoomLibraryScanner(
            context, scope, db, db.libraryRootDao(), db.folderDao(), db.documentDao(), db.readingProgressDao(),
            SafDocumentTreeSource(context), RootAccess(context), SafDocumentFingerprinter(context),
            DiskCoverRepository(context, db.documentDao(), SystemPdfPageRenderer(context), DiskReserve()),
        )
        repository = RoomReaderRepository(RoomReaderStore(db, db.documentDao(), db.folderDao(), db.libraryRootDao(), db.readingProgressDao()))
        runBlocking {
            rootId = db.libraryRootDao().insert(
                LibraryRoot(treeUri = FolderDocumentsProvider.treeUri(context, "Mangá").toString(), displayName = "Mangá", position = 0),
            )
        }
    }

    @After
    fun tearDown() {
        heldScan?.countDown()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { screens.clear() }
        scope.cancelAndWait()
        db.close()
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    @Test
    fun aRenumberedPdfSavesItsPageInItsOwnChapter() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        add(FOUR_PAGES, "Cap 02.pdf")
        scan()
        val second = document("Cap 02.pdf").id

        rename("Cap 02.pdf", "Cap 03.pdf")
        rename("Cap 01.pdf", "Cap 02.pdf")
        readOnePageDuringTheScan(second)

        assertEquals(mapOf("Cap 03.pdf" to PageOf(1, 4)), progress())
    }

    @Test
    fun aRenumberedCbrSavesItsPageInItsOwnChapter() = runBlocking {
        add("Quadrinhos/Farol de Sal/Cap 01.cbr", "Cap 01.cbr")
        add("Quadrinhos/Farol de Sal/Cap 02.CBR", "Cap 02.cbr")
        scan()
        val second = document("Cap 02.cbr").id

        rename("Cap 02.cbr", "Cap 03.cbr")
        rename("Cap 01.cbr", "Cap 02.cbr")
        readOnePageDuringTheScan(second)

        assertEquals(mapOf("Cap 03.cbr" to PageOf(1, 6)), progress())
    }

    @Test
    fun aChapterOfARenumberedFolderSavesItsPageInItsOwnSeries() = runBlocking {
        add(SIX_PAGES, "Arco 1/Vol 1.pdf")
        add(FOUR_PAGES, "Arco 2/Vol 1.pdf")
        scan()
        val second = documents().single { "Arco%202" in it.documentUri }.id

        rename("Arco 2", "Arco 3")
        rename("Arco 1", "Arco 2")
        readOnePageDuringTheScan(second)

        assertEquals(mapOf("Arco 3/Vol 1.pdf" to PageOf(1, 4)), progress())
    }

    @Test
    fun anUnchangedChapterOpensAndSavesDuringTheScan() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        add(FOUR_PAGES, "Cap 02.pdf")
        scan()
        rename("Cap 01.pdf", "Cap 03.pdf")

        holdScan()
        val reader = open(document("Cap 02.pdf").id)
        assertEquals(4, reader.ready().pageCount)
        turnTo(reader, 2)
        waitUntil { progress().isNotEmpty() }

        assertTrue(scanner.state.value is ScanState.Scanning)
        assertEquals(mapOf("Cap 02.pdf" to PageOf(2, 4)), progress())
        releaseScan()
        assertEquals(mapOf("Cap 02.pdf" to PageOf(2, 4)), progress())
    }

    /** The scan fails, so the old name still leads to another chapter: it can be read, and nothing is saved. */
    @Test
    fun aRenumberedChapterIsNotSavedWhileTheScansFail() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        add(FOUR_PAGES, "Cap 02.pdf")
        scan()
        val second = document("Cap 02.pdf").id
        rename("Cap 02.pdf", "Cap 03.pdf")
        rename("Cap 01.pdf", "Cap 02.pdf")
        FolderDocumentsProvider.onList = { throw IllegalStateException("Provider failed") }

        val reader = open(second)
        assertEquals(6, reader.ready().pageCount)
        turnTo(reader, 5)
        delay(500)
        assertEquals(emptyMap<String, PageOf>(), progress())

        // Neither when a scan tells that the file is of another chapter, nor when the reader closes.
        FolderDocumentsProvider.onList = null
        scan()
        assertEquals("Cap 03.pdf", documents().single { it.id == second }.name)
        close()
        assertEquals(emptyMap<String, PageOf>(), progress())
    }

    @Test
    fun anEditedChapterOpensAndSavesAfterTheScan() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        scan()
        read("Cap 01.pdf", page = 3)
        edit("Cap 01.pdf")

        val reader = open(document("Cap 01.pdf").id)
        assertEquals(3, reader.ready().currentPage)
        turnTo(reader, 4)

        waitUntil { progress() == mapOf("Cap 01.pdf" to PageOf(4, 6)) }
    }

    /** The pages read before the file is confirmed are not lost. */
    @Test
    fun anEditedChapterStartsSavingWhenALaterScanConfirmsIt() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        scan()
        edit("Cap 01.pdf")
        FolderDocumentsProvider.onList = { throw IllegalStateException("Provider failed") }
        val reader = open(document("Cap 01.pdf").id)
        reader.ready()
        turnTo(reader, 2)
        turnTo(reader, 3)
        delay(500)
        assertEquals(emptyMap<String, PageOf>(), progress())

        FolderDocumentsProvider.onList = null
        scan()

        waitUntil { progress() == mapOf("Cap 01.pdf" to PageOf(3, 6)) }
    }

    @Test
    fun aDeletedChapterShowsTheErrorScreenAfterTheScan() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        add(FOUR_PAGES, "Cap 02.pdf")
        scan()
        val first = document("Cap 01.pdf").id
        assertTrue(File(series, "Cap 01.pdf").delete())

        holdScan()
        val reader = open(first)
        assertNull(withTimeoutOrNull(500) { reader.settled() })
        releaseScan()

        val error = reader.settled() as ReaderUiState.Error
        assertEquals(ReaderError.NOT_FOUND, error.error)
        assertEquals("Cap 01.pdf", error.document?.fileName)
        assertEquals("Cap 02", error.document?.next?.title)
    }

    @Test
    fun aFolderThatCannotBeReadShowsTheErrorScreenAndKeepsTheProgress() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        scan()
        read("Cap 01.pdf", page = 3)
        // As when the SD card is out.
        FolderDocumentsProvider.offline = true
        assertTrue(series.renameTo(File(disk, "fora")))

        scanner.requestScan(null)
        val error = open(document("Cap 01.pdf").id).settled() as ReaderUiState.Error

        assertEquals("Cap 01.pdf", error.document?.fileName)
        assertEquals(mapOf("Cap 01.pdf" to PageOf(3, 6)), progress())
    }

    // The provider does not answer for a moment, but the file opens.

    @Test
    fun anUnchangedChapterSavesAfterAQueryThatFailedOnce() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        scan()
        val reader = openWithAFailingQuery("Cap 01.pdf")
        turnTo(reader, 2)
        FolderDocumentsProvider.offline = false

        waitUntil { progress() == mapOf("Cap 01.pdf" to PageOf(2, 6)) }
        turnTo(reader, 3)
        waitUntil { progress() == mapOf("Cap 01.pdf" to PageOf(3, 6)) }
    }

    @Test
    fun anUnchangedChapterClosedRightAfterAFailedQueryIsSaved() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        scan()
        val reader = openWithAFailingQuery("Cap 01.pdf")
        turnTo(reader, 2)
        FolderDocumentsProvider.offline = false
        close()

        waitUntil { progress() == mapOf("Cap 01.pdf" to PageOf(2, 6)) }
    }

    /** That there is a file at the path does not tell that it is this chapter's. */
    @Test
    fun aRenumberedChapterIsNotSavedAfterAFailedQuery() = runBlocking {
        addTwoAndRenumber()
        val reader = openWithAFailingQuery("Cap 02.pdf")
        assertEquals(6, reader.ready().pageCount)
        turnTo(reader, 5)
        FolderDocumentsProvider.offline = false
        waitUntil { documents().any { it.name == "Cap 03.pdf" } } // it was seen to be another file, and a scan followed
        delay(1_500)
        close()
        assertEquals(emptyMap<String, PageOf>(), progress())
    }

    // The process is killed and the reader restored.

    @Test
    fun thePositionInAnotherChaptersFileIsNotRestored() = runBlocking {
        addTwoAndRenumber()
        val second = document("Cap 02.pdf").id
        FolderDocumentsProvider.onList = { throw IllegalStateException("Provider failed") }
        val state = SavedStateHandle(mapOf("documentId" to second))
        val reader = open(second, state)
        assertEquals(6, reader.ready().pageCount)
        turnTo(reader, 5)
        withContext(Dispatchers.Main) { reader.onTransformSettled(5, ZOOM) }
        assertEquals("kept while the screen lives (rotation)", ZOOM, reader.savedTransform(5))
        close()

        FolderDocumentsProvider.onList = null
        scan()
        val restored = open(second, restored(state))

        val ready = restored.ready()
        assertEquals(4, ready.pageCount)
        assertEquals(0, ready.currentPage)
        assertNull(restored.savedTransform(5))
        close()
        assertEquals(emptyMap<String, PageOf>(), progress())
    }

    @Test
    fun thePositionIsRestoredOnceTheFileIsConfirmed() = runBlocking {
        add(SIX_PAGES, "Cap 01.pdf")
        scan()
        edit("Cap 01.pdf")
        FolderDocumentsProvider.onList = { throw IllegalStateException("Provider failed") }
        val id = document("Cap 01.pdf").id
        val state = SavedStateHandle(mapOf("documentId" to id))
        val reader = open(id, state)
        reader.ready()
        turnTo(reader, 3)
        withContext(Dispatchers.Main) { reader.onTransformSettled(3, ZOOM) }
        FolderDocumentsProvider.onList = null
        scan()
        waitUntil { progress() == mapOf("Cap 01.pdf" to PageOf(3, 6)) }
        val saved = restored(state)
        close()

        val restored = open(id, saved)
        assertEquals(3, restored.ready().currentPage)
        assertEquals(ZOOM, restored.savedTransform(3))
    }

    private fun restored(state: SavedStateHandle) = SavedStateHandle(state.keys().associateWith { state.get<Any>(it) })

    /** Cap 01 (6 pages) is now where Cap 02 (4 pages) was. */
    private suspend fun addTwoAndRenumber() {
        add(SIX_PAGES, "Cap 01.pdf")
        add(FOUR_PAGES, "Cap 02.pdf")
        scan()
        rename("Cap 02.pdf", "Cap 03.pdf")
        rename("Cap 01.pdf", "Cap 02.pdf")
    }

    private suspend fun openWithAFailingQuery(name: String): ReaderViewModel {
        val id = document(name).id
        FolderDocumentsProvider.offline = true
        return open(id).also { it.ready() }
    }

    private suspend fun read(name: String, page: Int) = repository.saveProgress(document(name).id, page, 6)

    private fun edit(name: String) = File(series, name).appendText("% edited\n")

    /** The reader leaves the screen. */
    private suspend fun close() {
        withContext(Dispatchers.Main) { screens.clear() }
        delay(300)
    }

    /** Opens [documentId] with the scan held, reads as soon as it can and lets the scan end. */
    private suspend fun readOnePageDuringTheScan(documentId: Long) {
        holdScan()
        val reader = open(documentId)
        withTimeoutOrNull(2_000) { reader.ready() }?.let { turnTo(reader, 1) }
        delay(300) // a page saved in the wrong place is already there
        releaseScan()
        reader.ready()
        turnTo(reader, 1)
        waitUntil { progress().isNotEmpty() }
        delay(300)
    }

    private suspend fun open(documentId: Long, state: SavedStateHandle = SavedStateHandle(mapOf("documentId" to documentId))): ReaderViewModel = withContext(Dispatchers.Main) {
        val factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    state,
                    repository,
                    ChapterLoader(repository, scanner, SafDocumentTreeSource(context)),
                    RoomReadingSettingsRepository(db.folderDao(), db.libraryRootDao(), db.seriesSettingsDao()),
                    app.preferences(),
                    FormatPageRenderer(context, SystemPdfPageRenderer(context), ComicPageRenderer(context, DiskReserve())),
                    scope,
                )
            }
        }
        ViewModelProvider(screens, factory)["reader $documentId", ReaderViewModel::class.java]
    }

    private suspend fun ReaderViewModel.ready() = settled() as ReaderUiState.Ready

    /** The pages or the error screen. */
    private suspend fun ReaderViewModel.settled() = withTimeout(20_000) { uiState.first { it !is ReaderUiState.Loading } }

    private suspend fun turnTo(reader: ReaderViewModel, page: Int) = withContext(Dispatchers.Main) { reader.onPageChanged(page) }

    /** A scan starts and stops before it lists any folder. */
    private fun holdScan() {
        val latch = CountDownLatch(1).also { heldScan = it }
        FolderDocumentsProvider.onList = { latch.await() }
        scanner.requestScan(null)
    }

    private suspend fun releaseScan() {
        heldScan?.countDown()
        FolderDocumentsProvider.onList = null
        waitUntilQuiet()
    }

    /** Also takes the place of the scan of opening the app, so later none is due. */
    private suspend fun scan() {
        scanner.requestStartupScan()
        scanner.requestScan(null)
        waitUntilQuiet()
    }

    private suspend fun waitUntilQuiet() {
        delay(50)
        waitUntil { scanner.state.value == ScanState.Idle && scope.coroutineContext.job.children.none() }
    }

    private suspend fun waitUntil(condition: suspend () -> Boolean) = withTimeout(20_000) { while (!condition()) delay(10) }

    private fun add(fixture: String, path: String) = Fixtures.copy(fixture, File(series, path))

    private fun rename(from: String, to: String) = assertTrue(File(series, from).renameTo(File(series, to)))

    private suspend fun documents(): List<Document> = db.documentDao().getByRoot(rootId)

    private suspend fun document(name: String) = documents().single { it.name == name }

    private data class PageOf(val page: Int, val pageCount: Int)

    /** By path inside the series folder. */
    private suspend fun progress(): Map<String, PageOf> = db.readingProgressDao().observeByRoot(rootId).first().associate { it.path() to PageOf(it.page, it.pageCount) }

    private fun ReadingProgress.path() = android.net.Uri.decode(documentUri).substringAfterLast("Lua de Sal/")

    private companion object {
        val ZOOM = PageTransform(scale = 2f, centerX = 0.5f, centerY = 0.5f)
        const val SIX_PAGES = "Mangá/Lâmina do Vento/Cap 01.pdf"
        const val FOUR_PAGES = "HQ/Capitã Aurora/Especial.pdf"
    }
}
