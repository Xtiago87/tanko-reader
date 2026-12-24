package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexPlannerTest {

    private val planner = IndexPlanner(
        folderUri = { key -> if (key.loose) LooseSeries.uri("uri/${key.documentId}") else "uri/${key.documentId}" },
        documentUri = { id -> "uri/$id" },
    )

    private fun file(id: String, size: Long = 10, modified: Long = 100) =
        ScanEntry(documentId = id, name = "$id.pdf", mimeType = "application/pdf", sizeBytes = size, lastModified = modified)

    private fun series(id: String, vararg files: ScanEntry, loose: Boolean = false) = ClassifiedFolder(
        key = FolderKey(id, loose), name = id, lastModified = 1, kind = FolderKind.SERIES, documents = files.toList(),
    )

    private fun group(id: String, vararg children: ClassifiedFolder) = ClassifiedFolder(
        key = FolderKey(id), name = id, lastModified = 1, kind = FolderKind.GROUP, children = children.toList(),
    )

    /** Simulates applying a plan: assigns ids like Room would. */
    private fun apply(plan: IndexPlan, folders: List<Folder>, documents: List<Document>): Pair<List<Folder>, List<Document>> {
        var nextId = (folders.map { it.id } + documents.map { it.id }).maxOrNull()?.plus(1) ?: 1000L
        val folderByUri = folders.associateBy { it.documentUri }.toMutableMap()
        for (write in plan.folderWrites) {
            val parentId = write.parentUri?.let { folderByUri.getValue(it).id }
            val id = if (write.row.id == 0L) nextId++ else write.row.id
            folderByUri[write.row.documentUri] = write.row.copy(id = id, parentId = parentId)
        }
        val docByUri = documents.associateBy { it.documentUri }.toMutableMap()
        for (write in plan.documentWrites) {
            val id = if (write.row.id == 0L) nextId++ else write.row.id
            docByUri[write.row.documentUri] = write.row.copy(id = id, folderId = folderByUri.getValue(write.folderUri).id)
        }
        plan.documentIdsToDelete.forEach { id -> docByUri.values.removeAll { it.id == id } }
        plan.folderIdsToDelete.forEach { id -> folderByUri.values.removeAll { it.id == id } }
        return folderByUri.values.toList() to docByUri.values.toList()
    }

    @Test
    fun `first scan inserts everything, folders dated and files not marked new`() {
        val found = listOf(group("Capitã Aurora", series("Arco 1", file("v1"), file("v2"))))

        val plan = planner.plan(rootId = 1, found = found, existingFolders = emptyList(), existingDocuments = emptyList(), firstScan = true, now = 500)

        assertEquals(listOf("uri/Capitã Aurora", "uri/Arco 1"), plan.folderWrites.map { it.row.documentUri })
        assertEquals(listOf(null, "uri/Capitã Aurora"), plan.folderWrites.map { it.parentUri })
        assertTrue(plan.folderWrites.all { it.row.addedAt == 500L && it.row.id == 0L })
        assertEquals(listOf(0L, 0L), plan.documentWrites.map { it.row.addedAt })
        assertEquals("uri/Arco 1", plan.documentWrites.first().folderUri)
    }

    @Test
    fun `rescan without changes writes nothing`() {
        val found = listOf(group("Capitã Aurora", series("Arco 1", file("v1"))), series("Lâmina do Vento", file("c1")))
        val first = planner.plan(1, found, emptyList(), emptyList(), firstScan = true, now = 500)
        val (folders, documents) = apply(first, emptyList(), emptyList())

        val second = planner.plan(1, found, folders, documents, firstScan = false, now = 900)

        assertTrue(second.isEmpty)
    }

    @Test
    fun `rescan marks new files and new folders with the scan time`() {
        val (folders, documents) = apply(planner.plan(1, listOf(series("Lâmina do Vento", file("c1"))), emptyList(), emptyList(), true, 500), emptyList(), emptyList())

        val plan = planner.plan(
            rootId = 1,
            found = listOf(series("Lâmina do Vento", file("c1"), file("c2")), series("Lâmina", file("l1"))),
            existingFolders = folders,
            existingDocuments = documents,
            firstScan = false,
            now = 900,
        )

        assertEquals(listOf("uri/Lâmina"), plan.folderWrites.map { it.row.documentUri })
        assertEquals(900L, plan.folderWrites.single().row.addedAt)
        assertEquals(mapOf("uri/c2" to 900L, "uri/l1" to 900L), plan.documentWrites.associate { it.row.documentUri to it.row.addedAt })
    }

    @Test
    fun `changed file is rewritten and loses its page count`() {
        val (folders, documents) = apply(planner.plan(1, listOf(series("Lâmina do Vento", file("c1"))), emptyList(), emptyList(), true, 500), emptyList(), emptyList())
        val withPages = documents.map { it.copy(pageCount = 30) }

        val same = planner.plan(1, listOf(series("Lâmina do Vento", file("c1"))), folders, withPages, false, 900)
        val changed = planner.plan(1, listOf(series("Lâmina do Vento", file("c1", size = 99))), folders, withPages, false, 900)

        assertTrue(same.isEmpty)
        val write = changed.documentWrites.single().row
        assertEquals(99L, write.sizeBytes)
        assertNull(write.pageCount)
        assertEquals(0L, write.addedAt) // still the file of the first scan: not "NOVO"
        assertEquals(withPages.single().id, write.id)
    }

    @Test
    fun `removed files and folders are deleted and their uris reported`() {
        val found = listOf(group("Capitã Aurora", series("Arco 1", file("v1")), series("Arco 2", file("y1"))), series("Lâmina do Vento", file("c1"), file("c2")))
        val (folders, documents) = apply(planner.plan(1, found, emptyList(), emptyList(), true, 500), emptyList(), emptyList())

        val plan = planner.plan(
            rootId = 1,
            found = listOf(group("Capitã Aurora", series("Arco 1", file("v1"))), series("Lâmina do Vento", file("c1"))),
            existingFolders = folders,
            existingDocuments = documents,
            firstScan = false,
            now = 900,
        )

        assertEquals(listOf(folders.single { it.documentUri == "uri/Arco 2" }.id), plan.folderIdsToDelete)
        assertEquals(setOf("uri/y1", "uri/c2"), plan.removedDocumentUris.toSet())
        assertEquals(2, plan.documentIdsToDelete.size)
        assertTrue(plan.folderWrites.isEmpty() && plan.documentWrites.isEmpty())
    }

    @Test
    fun `root series that gains subfolders moves its files to Avulsos`() {
        val (folders, documents) = apply(planner.plan(1, listOf(series("Mangá", file("oneshot"))), emptyList(), emptyList(), true, 500), emptyList(), emptyList())

        val plan = planner.plan(
            rootId = 1,
            found = listOf(series("Lâmina do Vento", file("c1")), series("Mangá", file("oneshot"), loose = true)),
            existingFolders = folders,
            existingDocuments = documents,
            firstScan = false,
            now = 900,
        )
        val (newFolders, newDocuments) = apply(plan, folders, documents)

        assertEquals(setOf("uri/Lâmina do Vento", LooseSeries.uri("uri/Mangá")), newFolders.map { it.documentUri }.toSet())
        val oneshot = newDocuments.single { it.documentUri == "uri/oneshot" }
        assertEquals(newFolders.single { LooseSeries.isLoose(it.documentUri) }.id, oneshot.folderId)
        assertEquals(documents.single().id, oneshot.id) // same row: progress and "NOVO" state are kept
        assertEquals(0L, oneshot.addedAt)
        assertTrue(plan.removedDocumentUris.isEmpty())
    }

    @Test
    fun `stale sort key is rewritten without removing files or losing progress`() {
        val (folders, documents) = apply(planner.plan(1, listOf(series("Lâmina do Vento", file("c1"))), emptyList(), emptyList(), true, 500), emptyList(), emptyList())
        // An index written before the key ignored ".pdf" (issue #41).
        val stale = documents.map { it.copy(sortKey = "c01.pdf", pageCount = 30) }

        val plan = planner.plan(1, listOf(series("Lâmina do Vento", file("c1"))), folders, stale, false, 900)
        val write = plan.documentWrites.single().row

        assertEquals(NaturalOrder.sortKey("c1"), write.sortKey)
        assertEquals(stale.single().copy(sortKey = write.sortKey), write) // only the key changes
        assertEquals(30, write.pageCount)
        assertEquals(0L, write.addedAt) // and it does not become "NOVO"
        // Nothing is removed or deleted, so the reading progress (keyed by document URI) stays intact.
        assertTrue(plan.folderWrites.isEmpty())
        assertTrue(plan.folderIdsToDelete.isEmpty())
        assertTrue(plan.documentIdsToDelete.isEmpty())
        assertTrue(plan.removedDocumentUris.isEmpty())
        assertEquals(stale.single().documentUri, write.documentUri)
        val (_, afterRescan) = apply(plan, folders, stale)
        assertEquals(listOf(write), afterRescan)
    }
}
