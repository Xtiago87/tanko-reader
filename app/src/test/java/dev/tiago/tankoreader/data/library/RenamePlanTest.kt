package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #66: which file keeps which identity (row, progress) when names change between scans. */
class RenamePlanTest {

    private val planner = IndexPlanner(
        folderUri = { key -> if (key.loose) LooseSeries.uri("uri/${key.documentId}") else "uri/${key.documentId}" },
        documentUri = { id -> "uri/$id" },
    )

    /** A file on disk; [content] stands for its bytes and decides its size and fingerprint. */
    private data class Pdf(val name: String, val content: String, val modified: Long = 100)

    private val Pdf.size get() = content.substringBefore('#').length.toLong()

    private fun series(folder: String, vararg files: Pdf, loose: Boolean = false) = ClassifiedFolder(
        key = FolderKey(folder, loose),
        name = folder,
        lastModified = 1,
        kind = FolderKind.SERIES,
        documents = files.map { ScanEntry("$folder/${it.name}", it.name, "application/pdf", it.size, it.modified) },
    )

    private fun folders(vararg names: String) = names.mapIndexed { index, name ->
        Folder(index + 1L, 1, null, "uri/$name", name, FolderKind.SERIES, NaturalOrder.sortKey(name), 1, 500)
    }

    private fun indexed(id: Long, folder: Folder, file: Pdf, fingerprint: String? = file.content) = Document(
        id = id, folderId = folder.id, documentUri = "uri/${folder.name}/${file.name}", name = file.name,
        mimeType = "application/pdf", sortKey = NaturalOrder.sortKey(file.name), sizeBytes = file.size,
        lastModified = file.modified, pageCount = 30, fingerprint = fingerprint,
    )

    /** Plans like the scanner: reads only the files the planner asks for. */
    private fun plan(folders: List<Folder>, documents: List<Document>, found: List<ClassifiedFolder>, vararg disk: Pdf): IndexPlan {
        val contents = disk.associateBy { it.name }
        val read = planner.filesToRead(found, folders, documents)
            .associate { it.documentUri to contents.getValue(it.documentUri.substringAfterLast('/')).content }
        return planner.plan(1, found, folders, documents, firstScan = false, now = 900, fingerprints = read)
    }

    /** One series "S": [before] indexed with ids 1, 2..., then [after] found on disk. */
    private fun rescan(before: List<Pdf>, vararg after: Pdf): IndexPlan {
        val folder = folders("S")
        return plan(folder, before.mapIndexed { i, file -> indexed(i + 1L, folder[0], file) }, listOf(series("S", *after)), *after)
    }

    private val IndexPlan.moves get() = renames.associate { it.fromUri.substringAfterLast('/') to it.toUri.substringAfterLast('/') }

    @Test
    fun `renamed file keeps its row, page count and date`() {
        val plan = rescan(listOf(Pdf("cap 1.pdf", "one"), Pdf("cap 2.pdf", "second")), Pdf("Cap 01.pdf", "one"), Pdf("cap 2.pdf", "second"))

        assertEquals(listOf(DocumentRename(1, "uri/S/cap 1.pdf", "uri/S/Cap 01.pdf", "uri/S")), plan.renames)
        val row = plan.documentWrites.single().row
        assertEquals(1L, row.id)
        assertEquals("Cap 01.pdf", row.name)
        assertEquals(30, row.pageCount)
        assertEquals(0L, row.addedAt) // not "NOVO"
        assertEquals("one", row.fingerprint)
        assertTrue(plan.documentIdsToDelete.isEmpty() && plan.removedDocumentUris.isEmpty())
    }

    @Test
    fun `renamed and edited file is a new file`() {
        val plan = rescan(listOf(Pdf("a.pdf", "one")), Pdf("b.pdf", "one, edited"))

        assertTrue(plan.renames.isEmpty())
        assertEquals(0L, plan.documentWrites.single().row.id)
        assertEquals(listOf("uri/S/a.pdf"), plan.removedDocumentUris)
    }

    @Test
    fun `another file of the same size does not inherit the progress`() {
        val plan = rescan(listOf(Pdf("a.pdf", "one#x")), Pdf("b.pdf", "one#y"))

        assertTrue(plan.renames.isEmpty())
        assertEquals(listOf("uri/S/a.pdf"), plan.removedDocumentUris)
    }

    @Test
    fun `renaming one of two identical files leaves the other alone`() {
        val plan = rescan(listOf(Pdf("a.pdf", "same"), Pdf("b.pdf", "same")), Pdf("a.pdf", "same"), Pdf("c.pdf", "same"))

        assertEquals(mapOf("b.pdf" to "c.pdf"), plan.moves)
        assertEquals(listOf(2L), plan.documentWrites.map { it.row.id })
    }

    @Test
    fun `identical files renamed together are paired in natural order`() {
        val plan = rescan(
            listOf(Pdf("cap 10.pdf", "same"), Pdf("cap 2.pdf", "same")),
            Pdf("vol 10.pdf", "same"), Pdf("vol 2.pdf", "same"),
        )

        assertEquals(mapOf("cap 2.pdf" to "vol 2.pdf", "cap 10.pdf" to "vol 10.pdf"), plan.moves)
    }

    /** The first scan after v0.2.0, whose stored keys put 10.5 before 10a (issue #59). */
    @Test
    fun `identical files are paired by name, not by the key an older version stored`() {
        val folder = folders("S")
        val decimal = indexed(1, folder[0], Pdf("10.5.pdf", "same")).copy(sortKey = "0210.015")
        val suffix = indexed(2, folder[0], Pdf("10a.pdf", "same")).copy(sortKey = "0210a")
        val renamed = arrayOf(Pdf("X10.5.pdf", "same"), Pdf("X10a.pdf", "same"))

        val plan = plan(folder, listOf(decimal, suffix), listOf(series("S", *renamed)), *renamed)

        assertEquals(mapOf("10.5.pdf" to "X10.5.pdf", "10a.pdf" to "X10a.pdf"), plan.moves)
    }

    @Test
    fun `identical files left over are new or removed`() {
        val more = rescan(listOf(Pdf("a.pdf", "same")), Pdf("c.pdf", "same"), Pdf("d.pdf", "same"))
        assertEquals(mapOf("a.pdf" to "c.pdf"), more.moves)
        assertEquals(mapOf("c.pdf" to 1L, "d.pdf" to 0L), more.documentWrites.associate { it.row.name to it.row.id })

        val fewer = rescan(listOf(Pdf("a.pdf", "same"), Pdf("b.pdf", "same")), Pdf("c.pdf", "same"))
        assertEquals(mapOf("a.pdf" to "c.pdf"), fewer.moves)
        assertEquals(listOf("uri/S/b.pdf"), fewer.removedDocumentUris)
        assertEquals(listOf(2L), fewer.documentIdsToDelete)
    }

    @Test
    fun `renumbered chapters keep their own progress even when names are reused`() {
        val plan = rescan(
            listOf(Pdf("1.pdf", "first", 10), Pdf("2.pdf", "second", 20)),
            Pdf("2.pdf", "first", 10), Pdf("3.pdf", "second", 20),
        )

        assertEquals(mapOf("1.pdf" to "2.pdf", "2.pdf" to "3.pdf"), plan.moves)
        assertEquals(mapOf("2.pdf" to 1L, "3.pdf" to 2L), plan.documentWrites.associate { it.row.name to it.row.id })
        assertTrue(plan.removedDocumentUris.isEmpty())
    }

    @Test
    fun `swapped names swap the rows`() {
        val plan = rescan(
            listOf(Pdf("1.pdf", "first", 10), Pdf("2.pdf", "second", 20)),
            Pdf("1.pdf", "second", 20), Pdf("2.pdf", "first", 10),
        )

        assertEquals(mapOf("1.pdf" to "2.pdf", "2.pdf" to "1.pdf"), plan.moves)
    }

    /** The content of the one that had the name is not needed to know that this is another file. */
    @Test
    fun `renamed file goes on in the name of one that was never read`() {
        val folder = folders("S")
        val documents = listOf(indexed(1, folder[0], Pdf("1.pdf", "first", 10), fingerprint = null), indexed(2, folder[0], Pdf("2.pdf", "second", 20)))
        val disk = arrayOf(Pdf("1.pdf", "second", 20), Pdf("3.pdf", "first", 10))

        assertEquals(mapOf("2.pdf" to "1.pdf"), plan(folder, documents, listOf(series("S", *disk)), *disk).moves)
    }

    @Test
    fun `file renamed over another one replaces it`() {
        val plan = rescan(listOf(Pdf("1.pdf", "first", 10), Pdf("2.pdf", "second", 20)), Pdf("2.pdf", "first", 10))

        assertEquals(mapOf("1.pdf" to "2.pdf"), plan.moves)
        assertEquals(listOf(2L), plan.documentIdsToDelete)
    }

    /** On disk, the same as a new file in the name of one that was renamed (issue #83). */
    @Test
    fun `progress goes with the old content when another file has its name`() {
        val plan = rescan(listOf(Pdf("a.pdf", "one", 10)), Pdf("a.pdf", "one, edited", 20), Pdf("backup.pdf", "one", 10))

        assertEquals(mapOf("a.pdf" to "backup.pdf"), plan.moves)
        assertEquals(mapOf("a.pdf" to 0L, "backup.pdf" to 1L), plan.documentWrites.associate { it.row.name to it.row.id })
    }

    @Test
    fun `edited file keeps its progress next to a copy that was already there`() {
        val plan = rescan(listOf(Pdf("a.pdf", "one", 10), Pdf("backup.pdf", "one", 10)), Pdf("a.pdf", "one, edited", 20), Pdf("backup.pdf", "one", 10))

        assertTrue(plan.renames.isEmpty() && plan.removedDocumentUris.isEmpty())
        assertEquals(1L, plan.documentWrites.single().row.id)
    }

    @Test
    fun `file moved to another folder keeps its row there`() {
        val folders = folders("S", "T")
        val moved = Pdf("a.pdf", "one")
        val other = Pdf("b.pdf", "other")
        val documents = listOf(indexed(1, folders[0], moved), indexed(2, folders[0], other), indexed(3, folders[1], other))

        val plan = plan(folders, documents, listOf(series("S", other), series("T", moved, other)), moved, other)

        assertEquals(listOf(DocumentRename(1, "uri/S/a.pdf", "uri/T/a.pdf", "uri/T")), plan.renames)
        assertEquals(1L, plan.documentWrites.single().row.id)
        assertTrue(plan.removedDocumentUris.isEmpty())
    }

    @Test
    fun `file moved by a provider that keeps its uri keeps its row`() {
        val folders = folders("S", "T")
        val document = indexed(1, folders[0], Pdf("a.pdf", "one")).copy(documentUri = "uri/T/a.pdf")

        val plan = plan(folders, listOf(document), listOf(series("T", Pdf("a.pdf", "one"))))

        assertEquals(1L, plan.documentWrites.single().row.id)
        assertEquals("uri/T", plan.documentWrites.single().folderUri)
        assertTrue(plan.renames.isEmpty() && plan.removedDocumentUris.isEmpty())
    }

    @Test
    fun `renamed while the folder becomes Avulsos is still the same folder`() {
        val folders = folders("S")
        val renamed = Pdf("b.pdf", "one")

        val plan = plan(folders, listOf(indexed(1, folders[0], Pdf("a.pdf", "one"))), listOf(series("S", renamed, loose = true)), renamed)

        assertEquals(DocumentRename(1, "uri/S/a.pdf", "uri/S/b.pdf", LooseSeries.uri("uri/S")), plan.renames.single())
    }

    @Test
    fun `file never fingerprinted or empty is not recognized`() {
        val folders = folders("S")
        val renamed = Pdf("b.pdf", "one")
        val unknown = plan(folders, listOf(indexed(1, folders[0], Pdf("a.pdf", "one"), fingerprint = null)), listOf(series("S", renamed)), renamed)
        assertTrue(unknown.renames.isEmpty())

        assertTrue(rescan(listOf(Pdf("a.pdf", "")), Pdf("b.pdf", "")).renames.isEmpty())
    }

    @Test
    fun `failed read is remembered until size or date changes`() {
        val folder = folders("S")
        val old = Pdf("a.pdf", "one", 10)
        val new = Pdf("b.pdf", "one", 10)
        fun plan(documents: List<Document>, file: Pdf, fingerprints: Map<String, String?> = emptyMap()) =
            planner.plan(1, listOf(series("S", file)), folder, documents, firstScan = false, now = 900, fingerprints = fingerprints)

        val failed = plan(listOf(indexed(1, folder[0], old)), new, mapOf("uri/S/b.pdf" to null)).documentWrites.single().row
        assertTrue(failed.fingerprintFailed)

        val row = failed.copy(id = 2, folderId = folder[0].id)
        assertTrue(plan(listOf(row), new).isEmpty)
        assertFalse(plan(listOf(row), new.copy(modified = 20)).documentWrites.single().row.fingerprintFailed)
        assertFalse(plan(listOf(row), new.copy(content = "other size")).documentWrites.single().row.fingerprintFailed)
    }

    @Test
    fun `only files that can be a renamed one are read`() {
        val folders = folders("S")
        val documents = listOf(indexed(1, folders[0], Pdf("a.pdf", "one")), indexed(2, folders[0], Pdf("b.pdf", "second")))
        fun reads(vararg files: Pdf) = planner.filesToRead(listOf(series("S", *files)), folders, documents).map { it.documentUri }

        assertEquals(emptyList<String>(), reads(Pdf("a.pdf", "one"), Pdf("b.pdf", "second"))) // nothing changed
        assertEquals(emptyList<String>(), reads(Pdf("a.pdf", "one"), Pdf("b.pdf", "second"), Pdf("c.pdf", "one"))) // only additions
        assertEquals(emptyList<String>(), reads(Pdf("a.pdf", "one"))) // only removals
        assertEquals(listOf("uri/S/c.pdf"), reads(Pdf("b.pdf", "second"), Pdf("c.pdf", "one"), Pdf("d.pdf", "another size")))
    }
}
