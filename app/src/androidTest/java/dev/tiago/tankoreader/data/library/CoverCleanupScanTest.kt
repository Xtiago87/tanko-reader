package dev.tiago.tankoreader.data.library

import android.database.sqlite.SQLiteDiskIOException
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.cancelAndWait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Issue #57: a finished scan deletes the covers no series uses any more, and only those. */
@RunWith(AndroidJUnit4::class)
class CoverCleanupScanTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val disk = FolderDocumentsProvider.folder(context)
    private val coverFolder = File(context.cacheDir, "covers")

    private lateinit var db: TankoDatabase
    private lateinit var covers: DiskCoverRepository
    private lateinit var scanner: RoomLibraryScanner
    private var manga = 0L
    private var comics = 0L

    /** The database fails to read the files of this root. */
    @Volatile private var brokenRoot: Long? = null

    /** Cover file of each series, by the name of its folder. */
    private lateinit var coverOf: Map<String, String>

    private object BlankPages : PageRenderer, RenderedDocument {
        override val pageCount = 1
        override suspend fun open(uri: Uri) = this
        override suspend fun pageSize(index: Int) = PageSize(720, 1080)
        override suspend fun renderPage(index: Int, width: Int, height: Int) = createBitmap(width, height)
        override suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: PageRegion): Bitmap =
            createBitmap(region.width, region.height)
        override fun close() = Unit
    }

    @Before
    fun setUp() {
        disk.deleteRecursively()
        coverFolder.deleteRecursively()
        FolderDocumentsProvider.reset()
        listOf("Mangá/A", "Mangá/B", "HQ/C").forEach { addFile("$it/Cap 01.pdf") }
        db = Room.inMemoryDatabaseBuilder(context, TankoDatabase::class.java).build()
        covers = DiskCoverRepository(context, db.documentDao(), BlankPages, DiskReserve())
        val documentDao = object : DocumentDao by db.documentDao() {
            override suspend fun getByRoot(rootId: Long): List<Document> {
                if (rootId == brokenRoot) throw SQLiteDiskIOException("disk I/O error")
                return db.documentDao().getByRoot(rootId)
            }
        }
        scanner = RoomLibraryScanner(
            context, scope, db, db.libraryRootDao(), db.folderDao(), documentDao, db.readingProgressDao(),
            SafDocumentTreeSource(context), RootAccess(context), SafDocumentFingerprinter(context), covers,
        )
        runBlocking {
            manga = addRoot("Mangá", 0)
            comics = addRoot("HQ", 1)
            scan(null)
            coverOf = listOf("A", "B", "C").associateWith { name ->
                val before = coverFiles()
                makeCover(name)
                (coverFiles() - before).single()
            }
        }
    }

    @After
    fun tearDown() {
        scope.cancelAndWait()
        db.close()
        disk.deleteRecursively()
        coverFolder.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    @Test
    fun theCoverOfARemovedSeriesGoes() = runBlocking<Unit> {
        assertTrue(File(disk, "Mangá/A").deleteRecursively())
        scan(manga)
        assertCovers("B", "C")
    }

    @Test
    fun theCoverOfAReplacedFirstFileGoes() = runBlocking<Unit> {
        addFile("Mangá/A/Cap 00.pdf")
        addFile("Mangá/B/Cap 02.pdf")
        scan(null)
        assertCovers("B", "C")
        makeCover("A")
        scan(null)
        assertEquals(3, coverFiles().size)
    }

    @Test
    fun theCoversOfARemovedRootGoOnTheNextScan() = runBlocking<Unit> {
        db.libraryRootDao().delete(db.libraryRootDao().getById(comics)!!)
        scan(null)
        assertCovers("A", "B")
    }

    /** The card with HQ was removed, and a series of the other root was deleted. */
    @Test
    fun theCoversOfAnUnreadableRootStay() = runBlocking<Unit> {
        assertTrue(File(disk, "HQ").renameTo(File(disk, "Fora")))
        assertTrue(File(disk, "Mangá/A").deleteRecursively())
        scan(null)
        assertCovers("B", "C")

        FolderDocumentsProvider.offline = true
        assertTrue(File(disk, "Mangá/B").deleteRecursively())
        scan(null)
        assertCovers("B", "C")
    }

    @Test
    fun nothingIsDeletedWhenTheDatabaseCannotBeRead() = runBlocking<Unit> {
        assertTrue(File(disk, "Mangá/A").deleteRecursively())
        brokenRoot = comics
        for (target in listOf(manga, null)) {
            scan(target)
            assertCovers("A", "B", "C")
        }

        brokenRoot = null
        scan(manga)
        assertCovers("B", "C")
    }

    private fun assertCovers(vararg series: String) = assertEquals(series.map(coverOf::getValue).toSet(), coverFiles())

    private fun coverFiles() = coverFolder.list().orEmpty().toSet()

    private suspend fun makeCover(series: String) {
        val folder = listOf(manga, comics).flatMap { db.folderDao().getByRoot(it) }.single { it.name == series }
        assertNotNull(covers.cover(folder.id, 360))
    }

    private suspend fun addRoot(name: String, position: Int) = db.libraryRootDao().insert(
        LibraryRoot(treeUri = FolderDocumentsProvider.treeUri(context, name).toString(), displayName = name, position = position),
    )

    private fun addFile(path: String) = File(disk, path).run {
        parentFile!!.mkdirs()
        writeText(path)
    }

    private suspend fun scan(target: Long?) {
        scanner.requestScan(target)
        // The scan, and the background pass that follows it.
        withTimeout(10_000) {
            while (scanner.state.value != ScanState.Idle || !scope.coroutineContext.job.children.none()) delay(10)
        }
    }
}
