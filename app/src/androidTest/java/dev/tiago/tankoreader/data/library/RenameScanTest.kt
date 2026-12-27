package dev.tiago.tankoreader.data.library

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.reader.ReaderStore
import dev.tiago.tankoreader.data.reader.RoomReaderRepository
import dev.tiago.tankoreader.data.reader.RoomReaderStore
import dev.tiago.tankoreader.domain.model.Chapter
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.cancelAndWait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Issue #66 end to end: real scanner, Room, SAF queries and reader repository over a documents
 * provider whose ids are paths, with the synthetic library of tools/fixtures.
 */
@RunWith(AndroidJUnit4::class)
class RenameScanTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val disk = FolderDocumentsProvider.folder(context)

    private lateinit var db: TankoDatabase
    private lateinit var scanner: RoomLibraryScanner
    private lateinit var library: RoomLibraryRepository
    private lateinit var reader: RoomReaderRepository
    private var rootId = 0L

    /** Runs once, right after the reader has looked its document up and before it does anything with it. */
    private var afterDocumentRead: (suspend () -> Unit)? = null

    private val series get() = series("Lâmina")

    private fun series(prefix: String) = File(disk, "Mangá").listFiles()!!.single { it.name.startsWith(prefix) }

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        copyFixtures("", disk)
        db = Room.inMemoryDatabaseBuilder(context, TankoDatabase::class.java).build()
        val access = RootAccess(context)
        val source = SafDocumentTreeSource(context)
        scanner = RoomLibraryScanner(
            context, scope, db, db.libraryRootDao(), db.folderDao(), db.documentDao(), db.readingProgressDao(), source, access,
            SafDocumentFingerprinter(context),
            DiskCoverRepository(context, db.documentDao(), SystemPdfPageRenderer(context), DiskReserve()),
        )
        library = RoomLibraryRepository(db.libraryRootDao(), db.folderDao(), db.documentDao(), db.readingProgressDao(), access, scanner)
        val store = RoomReaderStore(db, db.documentDao(), db.folderDao(), db.libraryRootDao(), db.readingProgressDao())
        reader = RoomReaderRepository(object : ReaderStore by store {
            override suspend fun document(id: Long): Document? {
                val found = store.document(id)
                afterDocumentRead?.let { pause ->
                    afterDocumentRead = null
                    pause()
                }
                return found
            }
        })
        runBlocking {
            rootId = db.libraryRootDao().insert(
                LibraryRoot(treeUri = FolderDocumentsProvider.treeUri(context, "Mangá").toString(), displayName = "Mangá", position = 0),
            )
            scan()
        }
    }

    @After
    fun tearDown() {
        scope.cancelAndWait()
        db.close()
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    @Test
    fun renamedFileInProgressKeepsItsPageAndContinueReading() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)

        rename("Cap 02.pdf", "Capítulo 2.pdf")
        scan()

        assertEquals(ChapterState.Reading(page = 3, pageCount = PAGES), chapter("Capítulo 2.pdf").state)
        val resume = detail().summary.resume!!
        assertEquals(chapter("Capítulo 2.pdf").documentId, resume.documentId)
        assertEquals(3, resume.page)
        assertEquals(3, detail().chapters.size)
        assertFalse(detail().summary.isNew)
    }

    /** Issue #59: an index from an older version is reordered by a scan, once, and keeps its progress. */
    @Test
    fun anOldIndexGetsTheNewChapterOrderAndKeepsItsProgress() = runBlocking<Unit> {
        rename("Cap 01.pdf", "Cap 10.pdf")
        rename("Cap 02.pdf", "Cap 10a.pdf")
        rename("Cap 03.pdf", "Cap 10.5.pdf")
        scan()
        read("Cap 10.5.pdf", page = 3)
        // The key v0.2.0 wrote.
        val decimal = db.documentDao().getByRoot(rootId).single { it.name == "Cap 10.5.pdf" }
        db.documentDao().upsert(decimal.copy(sortKey = "cap 0210.015"))
        assertEquals(listOf("Cap 10", "Cap 10.5", "Cap 10a"), detail().chapters.map { it.title })

        scan()

        assertEquals(listOf("Cap 10", "Cap 10a", "Cap 10.5"), detail().chapters.map { it.title })
        assertEquals(ChapterState.Reading(page = 3, pageCount = PAGES), chapter("Cap 10.5.pdf").state)
        assertFalse(detail().summary.isNew)
        // Room gives back the key exactly as written, or every scan would rewrite the row.
        for (document in db.documentDao().getByRoot(rootId)) assertEquals(NaturalOrder.sortKey(document.name), document.sortKey)
    }

    @Test
    fun renamedFinishedFileStaysRead() = runBlocking<Unit> {
        read("Cap 01.pdf", page = PAGES - 1)

        rename("Cap 01.pdf", "Lâmina 1.pdf")
        scan()

        assertEquals(ChapterState.Read, chapter("Lâmina 1.pdf").state)
        assertEquals("Cap 02", detail().summary.resume!!.chapterTitle)
    }

    @Test
    fun renamingBackRestoresTheOriginal() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        val original = chapter("Cap 02.pdf")

        rename("Cap 02.pdf", "Outro nome.pdf")
        scan()
        rename("Outro nome.pdf", "Cap 02.pdf")
        scan()

        assertEquals(original, chapter("Cap 02.pdf"))
    }

    @Test
    fun renumberedFilesKeepTheirOwnProgress() = runBlocking<Unit> {
        read("Cap 01.pdf", page = PAGES - 1)
        read("Cap 02.pdf", page = 2)
        read("Cap 03.pdf", page = 4)

        // Every new name but the last one was another file's.
        rename("Cap 03.pdf", "Cap 04.pdf")
        rename("Cap 02.pdf", "Cap 03.pdf")
        rename("Cap 01.pdf", "Cap 02.pdf")
        scan()

        assertEquals(
            listOf(ChapterState.Read, ChapterState.Reading(2, PAGES), ChapterState.Reading(4, PAGES)),
            listOf("Cap 02.pdf", "Cap 03.pdf", "Cap 04.pdf").map { chapter(it).state },
        )
        assertEquals("Cap 04", detail().summary.resume!!.chapterTitle)
    }

    @Test
    fun swappedNamesSwapProgress() = runBlocking<Unit> {
        read("Cap 01.pdf", page = PAGES - 1)
        read("Cap 02.pdf", page = 2)

        rename("Cap 01.pdf", "tmp.pdf")
        rename("Cap 02.pdf", "Cap 01.pdf")
        rename("tmp.pdf", "Cap 02.pdf")
        scan()

        assertEquals(ChapterState.Reading(2, PAGES), chapter("Cap 01.pdf").state)
        assertEquals(ChapterState.Read, chapter("Cap 02.pdf").state)
    }

    @Test
    fun identicalCopiesRenamedTogetherKeepProgressInOrder() = runBlocking<Unit> {
        File(series, "Cap 01.pdf").copyTo(File(series, "Cap 01 copia.pdf"))
        scan()
        read("Cap 01.pdf", page = 1)
        read("Cap 01 copia.pdf", page = 4)
        val before = detail().chapters.map { it.state }

        rename("Cap 01.pdf", "Cap 1a.pdf")
        rename("Cap 01 copia.pdf", "Cap 1b.pdf")
        scan()

        val copies = before.filterIsInstance<ChapterState.Reading>()
        assertEquals(copies, listOf(chapter("Cap 1a.pdf").state, chapter("Cap 1b.pdf").state))
    }

    /** Issue #59: the index of v0.2.0 has another order, and the copies are renamed before the first scan. */
    @Test
    fun identicalCopiesRenamedOnAnOldIndexKeepTheirOwnPage() = runBlocking<Unit> {
        File(series, "Cap 01.pdf").copyTo(File(series, "Cap 10.5.pdf"))
        File(series, "Cap 01.pdf").copyTo(File(series, "Cap 10a.pdf"))
        scan()
        read("Cap 10.5.pdf", page = 1)
        read("Cap 10a.pdf", page = 4)
        val decimal = db.documentDao().getByRoot(rootId).single { it.name == "Cap 10.5.pdf" }
        db.documentDao().upsert(decimal.copy(sortKey = "cap 0210.015"))

        rename("Cap 10.5.pdf", "X10.5.pdf")
        rename("Cap 10a.pdf", "X10a.pdf")
        scan()

        assertEquals(
            listOf(ChapterState.Reading(1, PAGES), ChapterState.Reading(4, PAGES)),
            listOf(chapter("X10.5.pdf").state, chapter("X10a.pdf").state),
        )
    }

    @Test
    fun renamedAndEditedFileStartsOver() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)

        rename("Cap 02.pdf", "Cap 2.pdf")
        File(series, "Cap 2.pdf").appendText("% edited\n")
        scan()

        assertEquals(ChapterState.Unread, chapter("Cap 2.pdf").state)
        assertEquals(0, db.readingProgressDao().observeByRoot(rootId).first().size)
    }

    @Test
    fun fileMovedToAnotherFolderKeepsItsPage() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)

        val other = File(disk, "Mangá/Outra série").apply { mkdirs() }
        assertTrue(File(series("Lâmina"), "Cap 02.pdf").renameTo(File(other, "Cap 02.pdf")))
        scan()

        val moved = db.documentDao().getByRoot(rootId).single { it.name == "Cap 02.pdf" }
        assertEquals(3, db.readingProgressDao().get(moved.documentUri)?.page)
        assertEquals(1, db.readingProgressDao().observeByRoot(rootId).first().size)
    }

    @Test
    fun eachFileIsReadOnceAndAnUnchangedRescanReadsNothing() = runBlocking<Unit> {
        assertEquals(3, FolderDocumentsProvider.opened.size) // the first scan, in setUp

        scan()
        assertEquals(3, FolderDocumentsProvider.opened.size)

        rename("Cap 02.pdf", "Cap 2.pdf")
        scan()
        assertEquals(4, FolderDocumentsProvider.opened.size)
    }

    @Test
    fun fileThatCannotBeReadIsTriedAgainOnlyWhenItChanges() = runBlocking<Unit> {
        FolderDocumentsProvider.onOpen = { if (it == "Cap 04.pdf") throw IOException("read error") }
        val file = File(series, "Cap 01.pdf").copyTo(File(series, "Cap 04.pdf"))
        file.appendText("% another file\n")
        scan()
        assertEquals(1, timesOpened("Cap 04.pdf"))

        scan()
        assertEquals(1, timesOpened("Cap 04.pdf"))

        FolderDocumentsProvider.onOpen = null
        file.appendText("% changed\n")
        scan()
        assertEquals(2, timesOpened("Cap 04.pdf"))

        // Readable again, so a rename is recognized again.
        read("Cap 04.pdf", page = 3)
        rename("Cap 04.pdf", "Cap 4.pdf")
        scan()
        assertEquals(ChapterState.Reading(3, PAGES), chapter("Cap 4.pdf").state)
    }

    @Test
    fun renamedFileThatCannotBeReadIsTriedOnce() = runBlocking<Unit> {
        FolderDocumentsProvider.onOpen = { if (it == "Cap 2.pdf") throw IOException("read error") }
        rename("Cap 02.pdf", "Cap 2.pdf")

        scan()
        scan()

        assertEquals(1, timesOpened("Cap 2.pdf"))
    }

    @Test
    fun storageRemovedDuringTheBackgroundPassIsNotAFailureOfTheFiles() = runBlocking<Unit> {
        File(series, "Cap 01.pdf").copyTo(File(series, "Cap 04.pdf")).appendText("% another file\n")
        FolderDocumentsProvider.onOpen = {
            FolderDocumentsProvider.offline = true
            throw FileNotFoundException("Storage removed")
        }
        scan()

        FolderDocumentsProvider.onOpen = null
        FolderDocumentsProvider.offline = false
        scan()

        assertEquals(2, timesOpened("Cap 04.pdf"))
        assertTrue(db.documentDao().getByRoot(rootId).all { it.fingerprint != null })
    }

    @Test
    fun storageRemovedWhileCheckingARenameKeepsTheProgress() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        rename("Cap 02.pdf", "Cap 2.pdf")
        FolderDocumentsProvider.onOpen = {
            FolderDocumentsProvider.offline = true
            throw FileNotFoundException("Storage removed")
        }
        scanner.requestScan(rootId)
        waitUntil { scope.coroutineContext.job.children.none() }

        FolderDocumentsProvider.onOpen = null
        FolderDocumentsProvider.offline = false
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), chapter("Cap 2.pdf").state)
    }

    @Test
    fun refusedFilesDoNotStopTheBackgroundPass() = runBlocking<Unit> {
        FolderDocumentsProvider.onOpen = { name -> refusals[name]?.let { throw it() } }
        (refusals.keys + "Z.pdf").forEachIndexed { index, name ->
            File(series, "Cap 01.pdf").copyTo(File(series, name)).appendText("%$index\n")
        }

        scan()

        val fingerprints = db.documentDao().getByRoot(rootId).associate { it.name to it.fingerprint }
        assertEquals(refusals.keys, fingerprints.filterValues { it == null }.keys)
    }

    @Test
    fun refusedFilesDoNotStopTheScanNorOtherRenames() = runBlocking<Unit> {
        for ((name, refusal) in refusals) {
            FolderDocumentsProvider.onOpen = { if (it == name) throw refusal() }
            val ok = "ok $name"
            File(series, "Cap 01.pdf").copyTo(File(series, "old $name")).appendText("%1\n")
            File(series, "Cap 01.pdf").copyTo(File(series, "old $ok")).appendText("%22\n")
            scan()
            read("old $name", page = 1)
            read("old $ok", page = 3)

            rename("old $name", name)
            rename("old $ok", ok)
            scan()

            assertEquals(name, ChapterState.Unread, chapter(name).state)
            assertEquals(name, ChapterState.Reading(3, PAGES), chapter(ok).state)
            File(series, name).delete()
            File(series, ok).delete()
            scan()
        }
    }

    // Issue #56: a scan can run while a chapter is open.

    @Test
    fun pageSavedWhileTheScanRenamesTheFileFollowsTheRename() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        val old = document("Cap 02.pdf")
        rename("Cap 02.pdf", "Cap 2.pdf")

        afterDocumentRead = { scanMeanwhile { db.documentDao().getById(old.id)!!.documentUri != old.documentUri } }
        reader.saveProgress(old.id, 4, PAGES)
        waitUntil { document("Cap 2.pdf").id == old.id }

        assertEquals(4, db.readingProgressDao().get(document("Cap 2.pdf").documentUri)?.page)
        assertEquals(null, db.readingProgressDao().get(old.documentUri))
    }

    @Test
    fun lastPageSavedWhileTheScanRenamesTheFileStaysRead() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        val old = document("Cap 02.pdf")
        rename("Cap 02.pdf", "Cap 2.pdf")

        afterDocumentRead = { scanMeanwhile { db.documentDao().getById(old.id)!!.documentUri != old.documentUri } }
        reader.saveProgress(old.id, PAGES - 1, PAGES)
        waitUntil { document("Cap 2.pdf").id == old.id }
        reader.saveProgress(old.id, 1, PAGES)

        assertEquals(PAGES - 1, db.readingProgressDao().get(document("Cap 2.pdf").documentUri)?.page)
        assertEquals(null, db.readingProgressDao().get(old.documentUri))
    }

    @Test
    fun pageSavedWhileTheScanDeletesTheFileDoesNotComeBack() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        val old = document("Cap 02.pdf")
        assertTrue(File(series, "Cap 02.pdf").delete())

        afterDocumentRead = { scanMeanwhile { db.documentDao().getById(old.id) == null } }
        reader.saveProgress(old.id, 4, PAGES)
        waitUntil { db.documentDao().getById(old.id) == null }

        assertEquals(null, db.readingProgressDao().get(old.documentUri))
    }

    @Test
    fun chapterOpenedWhileTheScanRenamesItKeepsItsPage() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        val old = document("Cap 02.pdf")
        rename("Cap 02.pdf", "Cap 2.pdf")

        afterDocumentRead = { scanMeanwhile { db.documentDao().getById(old.id)!!.documentUri != old.documentUri } }

        assertEquals(3, reader.loadDocument(old.id)!!.startPage)
    }

    @Test
    fun deletedFileStillLosesItsProgress() = runBlocking<Unit> {
        read("Cap 02.pdf", page = 3)
        val uri = db.documentDao().getByRoot(rootId).single { it.name == "Cap 02.pdf" }.documentUri

        assertTrue(File(series, "Cap 02.pdf").delete())
        scan()

        assertEquals(listOf("Cap 01.pdf", "Cap 03.pdf"), detail().chapters.map { it.fileName })
        assertEquals(null, db.readingProgressDao().get(uri))
    }

    private suspend fun scan() {
        val before = db.libraryRootDao().getById(rootId)!!.lastScanAt
        delay(5) // last_scan_at has millisecond resolution
        scanner.requestScan(rootId)
        waitUntil { db.libraryRootDao().getById(rootId)!!.lastScanAt != before }
        waitUntil { scope.coroutineContext.job.children.none() } // the background fingerprint pass
    }

    /**
     * Lets a whole scan commit before the reader goes on. When the reader holds the database the
     * scan cannot commit, so this gives up after a while and the scan ends after the reader.
     */
    private suspend fun scanMeanwhile(committed: suspend () -> Boolean) {
        scanner.requestScan(rootId)
        withTimeoutOrNull(1_500) { while (!committed()) delay(10) }
    }

    private suspend fun document(name: String): Document {
        waitUntil { db.documentDao().getByRoot(rootId).any { it.name == name } }
        return db.documentDao().getByRoot(rootId).single { it.name == name }
    }

    private suspend fun waitUntil(condition: suspend () -> Boolean) = withTimeout(10_000) {
        while (!condition()) delay(10)
    }

    private suspend fun read(name: String, page: Int) {
        val id = chapter(name).documentId
        reader.loadDocument(id)
        reader.saveProgress(id, page, PAGES)
    }

    private fun timesOpened(name: String) = FolderDocumentsProvider.opened.count { it.endsWith("/$name") }

    private fun rename(from: String, to: String) = assertTrue(File(series, from).renameTo(File(series, to)))

    private suspend fun detail(): SeriesDetail {
        val folder = db.folderDao().getByRoot(rootId).single()
        return library.observeSeries(folder.id).first()!!
    }

    private suspend fun chapter(name: String): Chapter = detail().chapters.single { it.fileName == name }

    /** Copies tools/fixtures/library, packaged as assets of the test APK. */
    private fun copyFixtures(path: String, target: File) {
        val assets = instrumentation.context.assets
        val children = assets.list(path).orEmpty()
        if (children.isEmpty()) {
            assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
            return
        }
        target.mkdirs()
        for (child in children) {
            val childPath = if (path.isEmpty()) child else "$path/$child"
            // The asset root also lists folders of the platform (images, webkit...).
            if (path.isEmpty() && child != "Mangá" && child != "HQ") continue
            copyFixtures(childPath, File(target, child))
        }
    }

    private companion object {
        const val PAGES = 6

        /** What a provider may answer when asked to open a file, by file name. */
        val refusals: Map<String, () -> Exception> = mapOf(
            "A.pdf" to { UnsupportedOperationException("refused") },
            "B.pdf" to { SecurityException("refused") },
            "C.pdf" to { FileNotFoundException("refused") },
            "D.pdf" to { IOException("refused") },
            "E.pdf" to { IllegalStateException("refused") },
            "F.pdf" to { NullPointerException("refused") },
        )
    }
}
