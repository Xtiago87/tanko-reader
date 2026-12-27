package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.library.DocumentTreeSource
import dev.tiago.tankoreader.data.library.ScanEntry
import dev.tiago.tankoreader.data.library.TreeUnreadableException
import dev.tiago.tankoreader.domain.model.ChapterNeighbours
import dev.tiago.tankoreader.domain.model.FileVersion
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #108. The real scanner, provider and database: ReaderDuringScanTest. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChapterLoaderTest {

    private var inLibrary: ReaderDocument? = document("cap 1", size = 100, date = 10)

    /** By URI; the ones missing cannot be seen. */
    private val disk = mutableMapOf("cap 1" to entry(size = 100, date = 10))

    /** What each scan does, in order: the first ones are already waiting when the chapter is opened. */
    private val pending = ArrayDeque<suspend () -> Unit>()
    private val onRequest = ArrayDeque<suspend () -> Unit>()
    private var requests = 0

    private val file = MutableStateFlow(FileVersion("cap 1", 100, 10))

    private val repository = object : ReaderRepository {
        override suspend fun loadDocument(documentId: Long) = inLibrary
        override fun observeNeighbours(documentId: Long): Flow<ChapterNeighbours> = emptyFlow()
        override fun observeFile(documentId: Long): Flow<FileVersion> = file
        override fun observeInLibrary(documentId: Long): Flow<Boolean> = emptyFlow()
        override suspend fun saveProgress(documentId: Long, page: Int, pageCount: Int) = Unit
    }
    private val scanner = object : LibraryScanner {
        override val state = MutableStateFlow(ScanState.Idle)
        override fun observeLastScanAt(): Flow<Long?> = emptyFlow()
        override fun requestScan(rootId: Long?) {
            requests++
            pending += onRequest.removeFirstOrNull() ?: {}
        }
        override suspend fun awaitPendingScan(): Boolean {
            if (pending.isEmpty()) return false
            while (pending.isNotEmpty()) pending.removeFirst()()
            return true
        }
        override fun onAppBackground() = Unit
        override fun onAppForeground() = Unit
    }
    private val source = object : DocumentTreeSource {
        override fun treeRoot(treeUri: String) = error("not used")
        override fun listChildren(treeUri: String, parentDocumentId: String) = error("not used")
        override fun document(documentUri: String) = disk[documentUri] ?: throw TreeUnreadableException("gone")
    }

    private val TestScope.loader get() = ChapterLoader(repository, scanner, source, StandardTestDispatcher(testScheduler))

    private suspend fun TestScope.load() = loader.load(1)

    @Test
    fun `an unchanged file opens at once during a scan`() = runTest {
        pending += { awaitCancellation() }

        assertTrue(load()!!.isConfirmed)
        assertEquals(0, currentTime)
        assertEquals(0, requests)
    }

    @Test
    fun `a renumbered chapter waits for the running scan and opens where its file is now`() = runTest {
        disk["cap 1"] = entry(size = 300, date = 30)
        disk["cap 2"] = entry(size = 100, date = 10)
        pending += {
            delay(700)
            inLibrary = document("cap 2", size = 100, date = 10)
        }

        val chapter = load()!!

        assertEquals("cap 2", chapter.document.uri)
        assertTrue(chapter.isConfirmed)
        assertEquals(700, currentTime)
        assertEquals("the running scan was enough", 0, requests)
    }

    @Test
    fun `a file edited in its place is confirmed by a scan asked for now`() = runTest {
        disk["cap 1"] = entry(size = 120, date = 20)
        onRequest += { inLibrary = document("cap 1", size = 120, date = 20) }

        assertTrue(load()!!.isConfirmed)
        assertEquals(1, requests)
    }

    @Test
    fun `a file changed after the running scan listed it gets another scan`() = runTest {
        disk["cap 1"] = entry(size = 120, date = 20)
        pending += { delay(100) }
        onRequest += { inLibrary = document("cap 1", size = 120, date = 20) }

        assertTrue(load()!!.isConfirmed)
        assertEquals(1, requests)
    }

    @Test
    fun `scans that fail leave the file readable and not confirmed`() = runTest {
        disk["cap 1"] = entry(size = 120, date = 20)
        pending += {}

        val chapter = load()!!

        assertFalse(chapter.isConfirmed)
        assertEquals(FileVersion("cap 1", 120, 20), chapter.onDisk)
        assertEquals(1, requests)
    }

    @Test
    fun `a scan that never ends does not hold the reader`() = runTest {
        disk["cap 1"] = entry(size = 120, date = 20)
        pending += { awaitCancellation() }

        assertFalse(load()!!.isConfirmed)
        assertEquals(ChapterLoader.MAX_WAIT_MS, currentTime)
    }

    @Test
    fun `a missing file waits for a pending scan, which says that it is gone`() = runTest {
        disk.clear()
        pending += { inLibrary = null }

        val chapter = load()!!

        assertTrue(chapter.isGone)
        assertEquals("kept for the error screen", "cap 1", chapter.document.uri)
    }

    /** #104: the error screen comes at once, with the next chapter to skip to. */
    @Test
    fun `a missing file with no scan to wait for does not start one`() = runTest {
        disk.clear()

        val chapter = load()!!

        assertNull(chapter.onDisk)
        assertFalse(chapter.isGone || chapter.isConfirmed)
        assertEquals(0, requests)
    }

    @Test
    fun `an unchanged file is confirmed as soon as the provider answers`() = runTest {
        disk.clear()
        val opened = load()!!
        launch {
            delay(5_200)
            disk["cap 1"] = entry(size = 100, date = 10)
        }

        val identified = loader.identify(opened)
        loader.awaitConfirmed(identified)

        assertTrue(identified.isConfirmed)
        assertEquals("tried after 0.5, 1, 2 and 4 s", 7_500, currentTime)
        assertEquals(0, requests)
    }

    @Test
    fun `another file found late asks for a scan and is confirmed only if it says so`() = runTest {
        disk.clear()
        val opened = load()!!
        disk["cap 1"] = entry(size = 120, date = 20)

        val identified = loader.identify(opened)
        val confirmed = launch { loader.awaitConfirmed(identified) }
        runCurrent()
        assertEquals(1, requests)
        assertFalse(confirmed.isCompleted)

        file.value = FileVersion("cap 2", 100, 10)
        runCurrent()
        assertFalse("the chapter is in another file", confirmed.isCompleted)
        file.value = FileVersion("cap 1", 120, 20)
        runCurrent()
        assertTrue("it was edited", confirmed.isCompleted)
    }

    @Test
    fun `what the provider does not say is not a difference`() = runTest {
        for ((size, date) in listOf(0L to 10L, 100L to 0L, 0L to 0L)) {
            disk["cap 1"] = entry(size, date)
            inLibrary = document("cap 1", size = 100, date = 10)
            assertTrue(load()!!.isConfirmed)
            disk["cap 1"] = entry(size = 100, date = 10)
            inLibrary = document("cap 1", size, date)
            assertTrue(load()!!.isConfirmed)
        }
        // The one it says still counts.
        disk["cap 1"] = entry(size = 120, date = 0)
        inLibrary = document("cap 1", size = 100, date = 0)
        assertFalse(load()!!.isConfirmed)
    }

    private fun entry(size: Long, date: Long) = ScanEntry("id", "name", "application/pdf", size, date)

    private fun document(uri: String, size: Long, date: Long) = ReaderDocument(
        documentId = 1, uri = uri, seriesFolderId = 1, seriesName = "s", chapterTitle = "c", fileName = "f", folderPath = "p",
        sizeBytes = size, startPage = 0, next = null, previous = null, lastModified = date,
    )
}
