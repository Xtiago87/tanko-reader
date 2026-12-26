package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.library.LooseSeries
import dev.tiago.tankoreader.data.library.NaturalOrder
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.progress.ChapterProgressInput
import dev.tiago.tankoreader.domain.progress.ProgressRecord
import dev.tiago.tankoreader.domain.progress.SeriesProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalCoroutinesApi::class)
class RoomReaderRepositoryTest {

    private class FakeStore : ReaderStore {
        val roots = mutableMapOf<Long, LibraryRoot>()
        val folders = mutableMapOf<Long, Folder>()
        val documents = mutableMapOf<Long, Document>()
        val progress = mutableMapOf<String, ReadingProgress>()
        var progressWrites = 0
        var pageCountWrites = 0

        // Against a real scan and a real database: RenameScanTest.
        override suspend fun <T> transaction(block: suspend () -> T): T = block()
        override suspend fun document(id: Long) = documents[id]
        override fun observeDocumentExists(id: Long) = flowOf(id in documents)
        override suspend fun folder(id: Long) = folders[id]
        override suspend fun root(id: Long) = roots[id]
        // Like DocumentDao.getByFolder: no order; the repository sorts.
        override suspend fun documentsOf(folderId: Long) =
            documents.values.filter { it.folderId == folderId }.shuffled(java.util.Random(7))
        /** Stands for Room, which reads again on any write to the table. */
        val writes = MutableStateFlow(0)
        override fun observeSeriesOf(id: Long) =
            writes.map { documents[id]?.let { documentsOf(it.folderId) }.orEmpty() }
        override suspend fun progress(documentUri: String) = progress[documentUri]
        override suspend fun saveProgress(progress: ReadingProgress) {
            progressWrites++
            this.progress[progress.documentUri] = progress
        }
        override suspend fun setPageCount(documentId: Long, pageCount: Int) {
            pageCountWrites++
            documents[documentId] = documents.getValue(documentId).copy(pageCount = pageCount)
        }
    }

    private var clock = 1_000L
    private val store = FakeStore().apply {
        roots[1] = LibraryRoot(id = 1, treeUri = "tree://hq", displayName = "HQ", position = 0)
        folders[10] = folder(id = 10, parent = null, name = "Capitã Aurora", kind = FolderKind.GROUP)
        folders[11] = folder(id = 11, parent = 10, name = "Arco 1", kind = FolderKind.SERIES)
        // Natural order comes from the scanner's sort_key: "vol 2" before "vol 10".
        documents[100] = document(id = 100, name = "vol 1.pdf")
        documents[102] = document(id = 102, name = "vol 10.pdf")
        documents[101] = document(id = 101, name = "vol 2.pdf", pageCount = 24)
    }
    private val repository = RoomReaderRepository(store) { clock }

    private fun folder(id: Long, parent: Long?, name: String, kind: FolderKind) = Folder(
        id = id, rootId = 1, parentId = parent, documentUri = "doc://$name", name = name, kind = kind,
        sortKey = name.lowercase(), lastModified = 0,
    )

    private fun document(id: Long, name: String, pageCount: Int? = null, folderId: Long = 11) = Document(
        id = id, folderId = folderId, documentUri = "doc://$name", name = name, mimeType = "application/pdf",
        sortKey = NaturalOrder.sortKey(name), sizeBytes = 2_000_000, lastModified = 0, pageCount = pageCount,
    )

    @Test
    fun `loads the chapter with its neighbours in natural order and the folder path`() = runTest {
        val document = repository.loadDocument(101)!!

        assertEquals("vol 2", document.chapterTitle)
        assertEquals("vol 2.pdf", document.fileName)
        assertEquals("Arco 1", document.seriesName)
        assertEquals(11L, document.seriesFolderId)
        assertEquals("HQ/Capitã Aurora/Arco 1", document.folderPath)
        assertEquals(ChapterRef(100, "vol 1"), document.previous)
        assertEquals(ChapterRef(102, "vol 10"), document.next)
        assertEquals(0, document.startPage)
    }

    @Test
    fun `next chapter follows the natural order of the series, decimals included`() = runTest {
        store.documents[103] = document(id = 103, name = "vol 10.5.pdf")
        store.documents[104] = document(id = 104, name = "Vol 3.pdf")

        assertEquals(ChapterRef(104, "Vol 3"), repository.loadDocument(101)!!.next)
        assertEquals(ChapterRef(103, "vol 10.5"), repository.loadDocument(102)!!.next)
        assertNull(repository.loadDocument(103)!!.next)
    }

    @Test
    fun `next chapter goes through the suffixes before the decimal`() = runTest {
        store.documents.clear()
        val names = listOf("Cap 11.pdf", "Cap 10.5.pdf", "Cap 10a.cbz", "Cap 10_extra.pdf", "Cap 10.pdf")
        names.forEachIndexed { i, name -> store.documents[300L + i] = document(id = 300L + i, name = name) }

        val read = mutableListOf<String>()
        var chapter = repository.loadDocument(304)
        while (chapter != null) {
            read += chapter.chapterTitle
            chapter = chapter.next?.let { repository.loadDocument(it.documentId) }
        }

        assertEquals(listOf("Cap 10", "Cap 10_extra", "Cap 10a", "Cap 10.5", "Cap 11"), read)
    }

    @Test
    fun `the series is not sorted on the thread that collects its neighbours`() = runTest {
        val sortedOn = ConcurrentHashMap.newKeySet<Thread>()
        val repository = RoomReaderRepository(
            store,
            chapterOrder = { a, b -> sortedOn += Thread.currentThread(); a.sortKey.compareTo(b.sortKey) },
        ) { clock }

        val around = repository.observeNeighbours(101).first()

        assertEquals("vol 1" to "vol 10", around.previous?.title to around.next?.title)
        assertTrue(sortedOn.isNotEmpty())
        assertFalse(Thread.currentThread() in sortedOn)
    }

    @Test
    fun `the series is sorted again only when a name, a key or its files change`() = runTest {
        var comparisons = 0
        val repository = RoomReaderRepository(
            store,
            compute = UnconfinedTestDispatcher(testScheduler),
            chapterOrder = { a, b -> comparisons++; a.sortKey.compareTo(b.sortKey) },
        ) { clock }
        var next: String? = null
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.observeNeighbours(101).collect { next = it.next?.title }
        }
        fun sorts(change: () -> Unit): Boolean {
            comparisons = 0
            change()
            store.writes.value++
            return comparisons > 0
        }
        fun edit(id: Long, change: Document.() -> Document) {
            store.documents[id] = store.documents.getValue(id).change()
        }

        assertFalse(sorts { edit(102) { copy(fingerprint = "abc") } })
        assertFalse(sorts { edit(100) { copy(pageCount = 9, sizeBytes = 1, lastModified = 5, fingerprintFailed = true) } })
        assertEquals("vol 10", next)

        assertTrue(sorts { edit(102) { copy(name = "vol 10 fim.pdf") } })
        assertEquals("vol 10 fim", next)
        assertTrue(sorts { store.documents[103] = document(id = 103, name = "vol 3.pdf") })
        assertEquals("vol 3", next)
        assertTrue(sorts { edit(103) { copy(sortKey = NaturalOrder.sortKey("vol 30.pdf")) } })
        assertEquals("vol 10 fim", next)
        assertTrue(sorts { store.documents.remove(102) })
        assertEquals("vol 3", next)
    }

    @Test
    fun `neighbours follow a new order, and only it`() = runTest {
        val repository = RoomReaderRepository(store, compute = UnconfinedTestDispatcher(testScheduler)) { clock }
        store.documents.clear()
        // Stored by v0.2.0: 10.5 before 10_extra and 10a.
        store.documents[1] = document(id = 1, name = "Cap 10.5.pdf").copy(sortKey = "cap 0210.015")
        listOf("Cap 10.pdf", "Cap 10_extra.pdf", "Cap 10a.pdf", "Cap 11.pdf")
            .forEachIndexed { i, name -> store.documents[2L + i] = document(id = 2L + i, name = name) }
        val seen = mutableListOf<Pair<String?, String?>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.observeNeighbours(1).collect { seen += it.previous?.title to it.next?.title }
        }

        store.documents[2] = store.documents.getValue(2).copy(pageCount = 9)
        store.writes.value++
        store.documents[1] = document(id = 1, name = "Cap 10.5.pdf")
        store.writes.value++
        store.documents.remove(1)
        store.writes.value++

        assertEquals(listOf("Cap 10" to "Cap 10_extra", "Cap 10a" to "Cap 11"), seen)
    }

    @Test
    fun `loose PDFs are a series of their own, saved under the Avulsos URI`() = runTest {
        // Decision 7: "Avulsos" is a folder row "<parent>#avulsos" inside the group "Capitã Aurora".
        val looseUri = LooseSeries.uri("doc://Capitã Aurora")
        store.folders[12] = Folder(
            id = 12, rootId = 1, parentId = 10, documentUri = looseUri, name = "Avulsos",
            kind = FolderKind.SERIES, sortKey = "avulsos", lastModified = 0,
        )
        store.documents[200] = document(id = 200, name = "especial 2.pdf", folderId = 12)
        store.documents[201] = document(id = 201, name = "especial 1.pdf", folderId = 12)

        val loose = repository.loadDocument(201)!!
        assertEquals("Avulsos", loose.seriesName)
        assertEquals("HQ/Capitã Aurora", loose.folderPath) // where the file really is
        assertEquals(ChapterRef(200, "especial 2"), loose.next)
        assertNull(loose.previous)

        repository.saveProgress(documentId = 201, page = 3, pageCount = 10)
        assertEquals(looseUri, store.progress.getValue("doc://especial 1.pdf").seriesUri)
    }

    @Test
    fun `last chapter has no next one`() = runTest {
        val document = repository.loadDocument(102)!!

        assertEquals(ChapterRef(101, "vol 2"), document.previous)
        assertNull(document.next)
    }

    @Test
    fun `missing document or series gives null`() = runTest {
        assertNull(repository.loadDocument(999))
        store.folders.remove(11)
        assertNull(repository.loadDocument(100))
    }

    @Test
    fun `opens at the saved page, and a finished chapter starts over`() = runTest {
        store.progress["doc://vol 2.pdf"] = ReadingProgress("doc://vol 2.pdf", "doc://Arco 1", page = 11, pageCount = 24, updatedAt = 1)
        assertEquals(11, repository.loadDocument(101)!!.startPage)

        store.progress["doc://vol 2.pdf"] = ReadingProgress("doc://vol 2.pdf", "doc://Arco 1", page = 23, pageCount = 24, updatedAt = 1)
        assertEquals(0, repository.loadDocument(101)!!.startPage)
    }

    @Test
    fun `a finished chapter read again stays read`() = runTest {
        val finished = ReadingProgress("doc://vol 2.pdf", "doc://Arco 1", page = 23, pageCount = 24, updatedAt = 1)
        store.progress["doc://vol 2.pdf"] = finished

        assertEquals(0, repository.loadDocument(101)!!.startPage)
        repository.saveProgress(documentId = 101, page = 1, pageCount = 24)
        repository.saveProgress(documentId = 101, page = 2, pageCount = 24)

        assertEquals(finished, store.progress["doc://vol 2.pdf"])
        assertEquals(ChapterState.Read, seriesStates()[1])
    }

    @Test
    fun `a finished chapter stays read without loading first too`() = runTest {
        store.progress["doc://vol 10.pdf"] = ReadingProgress("doc://vol 10.pdf", "doc://Arco 1", page = 19, pageCount = 20, updatedAt = 1)

        repository.saveProgress(documentId = 102, page = 4, pageCount = 20)

        assertEquals(19, store.progress.getValue("doc://vol 10.pdf").page)
    }

    @Test
    fun `reaching the last page then going back keeps the chapter read`() = runTest {
        repository.loadDocument(101)
        repository.saveProgress(documentId = 101, page = 22, pageCount = 24)
        repository.saveProgress(documentId = 101, page = 23, pageCount = 24)
        repository.saveProgress(documentId = 101, page = 20, pageCount = 24)

        assertEquals(23, store.progress.getValue("doc://vol 2.pdf").page)
        assertEquals(ChapterState.Read, seriesStates()[1])
    }

    @Test
    fun `saving progress writes the page keyed by document and series URI`() = runTest {
        repository.loadDocument(101)
        clock = 5_000L

        repository.saveProgress(documentId = 101, page = 7, pageCount = 24)

        assertEquals(
            ReadingProgress("doc://vol 2.pdf", "doc://Arco 1", page = 7, pageCount = 24, updatedAt = 5_000L),
            store.progress["doc://vol 2.pdf"],
        )
        // Page count already known: no extra write.
        assertEquals(0, store.pageCountWrites)
    }

    @Test
    fun `saving progress records an unknown page count once`() = runTest {
        repository.loadDocument(100)

        repository.saveProgress(documentId = 100, page = 0, pageCount = 30)
        repository.saveProgress(documentId = 100, page = 1, pageCount = 30)
        repository.saveProgress(documentId = 100, page = 2, pageCount = 30)

        assertEquals(30, store.documents.getValue(100).pageCount)
        assertEquals(1, store.pageCountWrites)
        assertEquals(3, store.progressWrites)
    }

    @Test
    fun `saving works without loading first and clamps the page`() = runTest {
        repository.saveProgress(documentId = 102, page = 99, pageCount = 20)

        assertEquals(19, store.progress.getValue("doc://vol 10.pdf").page)
    }

    @Test
    fun `nothing is saved for an unknown document or an empty file`() = runTest {
        repository.saveProgress(documentId = 999, page = 1, pageCount = 10)
        repository.saveProgress(documentId = 100, page = 0, pageCount = 0)

        assertEquals(0, store.progressWrites)
    }

    @Test
    fun `reaching the last page finishes the chapter and the series resumes at the next one`() = runTest {
        repository.loadDocument(100)
        clock = 10L
        repository.saveProgress(documentId = 100, page = 5, pageCount = 30)
        assertEquals(ChapterState.Reading(page = 5, pageCount = 30), seriesStates()[0])
        assertEquals(100L, SeriesProgress.compute(seriesInputs()).resume?.documentId)

        clock = 20L
        repository.saveProgress(documentId = 100, page = 29, pageCount = 30)

        val result = SeriesProgress.compute(seriesInputs())
        assertEquals(ChapterState.Read, seriesStates()[0])
        assertEquals(1, result.readCount)
        // "Continuar" goes to the next chapter, which is also what the reader opens automatically.
        assertEquals(repository.loadDocument(100)!!.next?.documentId, result.resume?.documentId)
        assertEquals(101L, result.resume?.documentId)
        assertTrue(result.lastReadAt == 20L)
    }

    private suspend fun seriesInputs(): List<ChapterProgressInput> = store.documentsOf(11).map { doc ->
        ChapterProgressInput(
            documentId = doc.id,
            title = doc.name,
            pageCount = doc.pageCount,
            progress = store.progress[doc.documentUri]?.let { ProgressRecord(it.page, it.pageCount, it.updatedAt) },
        )
    }

    private suspend fun seriesStates() = seriesInputs().map { SeriesProgress.chapterState(it.progress) }

    @Test
    fun `a chapter renamed while it is open keeps saving under its new URI`() = runTest {
        repository.loadDocument(101)
        repository.saveProgress(documentId = 101, page = 3, pageCount = 24)

        // What a scan does with a renamed file (#66): same row, new URI, progress moved with it.
        store.documents[101] = store.documents.getValue(101).copy(documentUri = "doc://cap 2.pdf", name = "cap 2.pdf")
        store.progress["doc://cap 2.pdf"] = store.progress.remove("doc://vol 2.pdf")!!.copy(documentUri = "doc://cap 2.pdf")
        repository.saveProgress(documentId = 101, page = 4, pageCount = 24)

        assertEquals(mapOf("doc://cap 2.pdf" to 4), store.progress.mapValues { it.value.page })
    }

    @Test
    fun `a chapter deleted while it is open does not get its progress back`() = runTest {
        repository.loadDocument(101)
        repository.saveProgress(documentId = 101, page = 3, pageCount = 24)

        store.documents.remove(101)
        store.progress.clear()
        repository.saveProgress(documentId = 101, page = 4, pageCount = 24)

        assertTrue(store.progress.isEmpty())
    }
}
