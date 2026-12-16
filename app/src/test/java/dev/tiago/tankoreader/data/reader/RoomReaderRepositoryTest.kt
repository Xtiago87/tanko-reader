package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.progress.ChapterProgressInput
import dev.tiago.tankoreader.domain.progress.ProgressRecord
import dev.tiago.tankoreader.domain.progress.SeriesProgress
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomReaderRepositoryTest {

    private class FakeStore : ReaderStore {
        val roots = mutableMapOf<Long, LibraryRoot>()
        val folders = mutableMapOf<Long, Folder>()
        val documents = mutableMapOf<Long, Document>()
        val progress = mutableMapOf<String, ReadingProgress>()
        var progressWrites = 0
        var pageCountWrites = 0

        override suspend fun document(id: Long) = documents[id]
        override suspend fun folder(id: Long) = folders[id]
        override suspend fun root(id: Long) = roots[id]
        override suspend fun documentsOf(folderId: Long) =
            documents.values.filter { it.folderId == folderId }.sortedBy { it.sortKey }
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
        folders[10] = folder(id = 10, parent = null, name = "Demolidor", kind = FolderKind.GROUP)
        folders[11] = folder(id = 11, parent = 10, name = "Arco X", kind = FolderKind.SERIES)
        // Natural order comes from sort_key: "vol 2" before "vol 10".
        documents[100] = document(id = 100, name = "vol 1.pdf", sortKey = "vol 0000000001")
        documents[102] = document(id = 102, name = "vol 10.pdf", sortKey = "vol 0000000010")
        documents[101] = document(id = 101, name = "vol 2.pdf", sortKey = "vol 0000000002", pageCount = 24)
    }
    private val repository = RoomReaderRepository(store) { clock }

    private fun folder(id: Long, parent: Long?, name: String, kind: FolderKind) = Folder(
        id = id, rootId = 1, parentId = parent, documentUri = "doc://$name", name = name, kind = kind,
        sortKey = name.lowercase(), lastModified = 0,
    )

    private fun document(id: Long, name: String, sortKey: String, pageCount: Int? = null) = Document(
        id = id, folderId = 11, documentUri = "doc://$name", name = name, mimeType = "application/pdf",
        sortKey = sortKey, sizeBytes = 2_000_000, lastModified = 0, pageCount = pageCount,
    )

    @Test
    fun `loads the chapter with its neighbours in natural order and the folder path`() = runTest {
        val document = repository.loadDocument(101)!!

        assertEquals("vol 2", document.chapterTitle)
        assertEquals("vol 2.pdf", document.fileName)
        assertEquals("Arco X", document.seriesName)
        assertEquals(11L, document.seriesFolderId)
        assertEquals("HQ/Demolidor/Arco X", document.folderPath)
        assertEquals(ChapterRef(100, "vol 1"), document.previous)
        assertEquals(ChapterRef(102, "vol 10"), document.next)
        assertEquals(0, document.startPage)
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
        store.progress["doc://vol 2.pdf"] = ReadingProgress("doc://vol 2.pdf", "doc://Arco X", page = 11, pageCount = 24, updatedAt = 1)
        assertEquals(11, repository.loadDocument(101)!!.startPage)

        store.progress["doc://vol 2.pdf"] = ReadingProgress("doc://vol 2.pdf", "doc://Arco X", page = 23, pageCount = 24, updatedAt = 1)
        assertEquals(0, repository.loadDocument(101)!!.startPage)
    }

    @Test
    fun `saving progress writes the page keyed by document and series URI`() = runTest {
        repository.loadDocument(101)
        clock = 5_000L

        repository.saveProgress(documentId = 101, page = 7, pageCount = 24)

        assertEquals(
            ReadingProgress("doc://vol 2.pdf", "doc://Arco X", page = 7, pageCount = 24, updatedAt = 5_000L),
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
}
