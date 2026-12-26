package dev.tiago.tankoreader.data.library

import android.database.sqlite.SQLiteDiskIOException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.cancelAndWait
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/** Issue #55: the database fails when a scan asks which roots to read, before any root is scanned. */
@RunWith(AndroidJUnit4::class)
class ScanDatabaseFailureTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val disk = FolderDocumentsProvider.folder(context)

    /** What escaped from a scan. In the app there is no handler, so any of these ends the process. */
    private val escaped = CopyOnWriteArrayList<Throwable>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> escaped += e })

    private lateinit var db: TankoDatabase
    private lateinit var scanner: RoomLibraryScanner
    private var rootId = 0L

    /** Runs in place of the next read of the roots, only once. */
    @Volatile private var onNextRead: (suspend () -> Unit)? = null

    private inner class InterruptedRootDao(private val dao: LibraryRootDao) : LibraryRootDao by dao {
        override suspend fun getAll(): List<LibraryRoot> = interrupted { dao.getAll() }

        override suspend fun getById(id: Long): LibraryRoot? = interrupted { dao.getById(id) }

        private suspend fun <T> interrupted(read: suspend () -> T): T {
            onNextRead?.let { interrupt ->
                onNextRead = null
                interrupt()
            }
            return read()
        }
    }

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        addFile("Cap 01.pdf")
        db = Room.inMemoryDatabaseBuilder(context, TankoDatabase::class.java).build()
        scanner = RoomLibraryScanner(
            context, scope, db, InterruptedRootDao(db.libraryRootDao()), db.folderDao(), db.documentDao(), db.readingProgressDao(),
            SafDocumentTreeSource(context), RootAccess(context), SafDocumentFingerprinter(context),
            DiskCoverRepository(context, db.documentDao(), SystemPdfPageRenderer(context), DiskReserve()),
        )
        runBlocking {
            rootId = db.libraryRootDao().insert(
                LibraryRoot(treeUri = FolderDocumentsProvider.treeUri(context, "Mangá").toString(), displayName = "Mangá", position = 0),
            )
            scan(null)
            assertEquals(listOf("Cap 01.pdf"), indexed())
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
    fun aFailureListingTheRootsKeepsTheIndexAndTheNextScanWorks() = assertRecovers(target = null)

    @Test
    fun aFailureReadingTheRootKeepsTheIndexAndTheNextScanWorks() = assertRecovers(target = rootId)

    private fun assertRecovers(target: Long?) = runBlocking<Unit> {
        addFile("Cap 02.pdf")
        onNextRead = { throw SQLiteDiskIOException("disk I/O error") }
        scan(target)

        assertEquals("the scan did fail", null, onNextRead)
        assertEquals(emptyList<Throwable>(), escaped)
        assertEquals(listOf("Cap 01.pdf"), indexed())

        scan(target)
        assertEquals(listOf("Cap 01.pdf", "Cap 02.pdf"), indexed())
    }

    /** A scan that could not read the roots listed no folder: coming back to the app still finds the file. */
    @Test
    fun comingBackAfterAFailedScanScansAgain() = runBlocking<Unit> {
        addFile("Cap 02.pdf")
        onNextRead = { throw SQLiteDiskIOException("disk I/O error") }
        scan(null)
        assertEquals(emptyList<Throwable>(), escaped)

        scanner.onAppBackground()
        scanner.onAppForeground()
        waitUntil(ReturnScan.MIN_INTERVAL_MS + 10_000) { indexed().size == 2 }
        waitUntil { scanner.state.value == ScanState.Idle }
    }

    /** The scope ending in the middle of the read is not a failure to be swallowed: nothing runs after it. */
    @Test
    fun cancellingDuringTheReadStopsTheScan() = runBlocking<Unit> {
        for (target in listOf(null, rootId)) {
            val reading = CompletableDeferred<Unit>()
            onNextRead = {
                reading.complete(Unit)
                awaitCancellation()
            }
            scanner.requestScan(target)
            withTimeout(5_000) { reading.await() }
            scope.coroutineContext.job.children.forEach { it.cancel() }
            waitUntil { scanner.state.value == ScanState.Idle && isQuiet() }
            assertEquals(emptyList<Throwable>(), escaped)

            addFile("Depois de $target.pdf")
            scan(target)
            assertTrue("Depois de $target.pdf" in indexed())
        }
    }

    private suspend fun scan(target: Long?) {
        scanner.requestScan(target)
        waitUntil { scanner.state.value == ScanState.Idle && isQuiet() }
    }

    /** The queue and the background pass that follows a scan are done. */
    private fun isQuiet() = scope.coroutineContext.job.children.none()

    private suspend fun indexed() = db.documentDao().getByRoot(rootId).map { it.name }.sorted()

    private fun addFile(name: String) = File(disk, "Mangá/Lâmina").run {
        mkdirs()
        File(this, name).writeText(name)
    }

    private suspend fun waitUntil(timeoutMs: Long = 10_000, condition: suspend () -> Boolean) = withTimeout(timeoutMs) {
        while (!condition()) delay(10)
    }
}
