package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.domain.model.Breadcrumb
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.domain.progress.SeriesProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryIndexTest {

    private val root = LibraryRoot(id = 1, treeUri = "tree", displayName = "HQ", position = 0)
    private val folders = mutableListOf<Folder>()
    private val documents = mutableListOf<Document>()
    private val progress = mutableListOf<ReadingProgress>()
    private var nextId = 1L

    private fun folder(name: String, kind: FolderKind, parent: Folder? = null, addedAt: Long = 0, uri: String = "f/$name") =
        Folder(
            id = nextId++, rootId = 1, parentId = parent?.id, documentUri = uri, name = name, kind = kind,
            sortKey = NaturalOrder.sortKey(name), lastModified = 0, addedAt = addedAt,
        ).also { folders += it }

    private fun series(name: String, parent: Folder? = null, chapters: Int = 3, prefix: String = "Cap", addedAt: Long = 0): Folder {
        val folder = folder(name, FolderKind.SERIES, parent, addedAt)
        repeat(chapters) { doc(folder, "$prefix ${it + 1}.pdf") }
        return folder
    }

    private fun doc(folder: Folder, name: String, addedAt: Long = 0, pageCount: Int? = null) = Document(
        id = nextId++, folderId = folder.id, documentUri = "${folder.documentUri}/$name", name = name,
        mimeType = "application/pdf", sortKey = NaturalOrder.sortKey(name), sizeBytes = 1, lastModified = 0,
        pageCount = pageCount, addedAt = addedAt,
    ).also { documents += it }

    private fun read(folder: Folder, index: Int, page: Int, pageCount: Int = 10, at: Long) {
        val doc = documents.filter { it.folderId == folder.id }.sortedBy { it.sortKey }[index]
        progress += ReadingProgress(doc.documentUri, folder.documentUri, page, pageCount, at)
    }

    private fun index(sort: SeriesSort = SeriesSort.NAME) =
        LibraryIndex(RootSnapshot(root.copy(seriesSort = sort), accessible = true, folders, documents, progress))

    private fun topNames(sort: SeriesSort) = index(sort).sectionContent().items.map { it.name }

    @Test
    fun `series summary uses the shared progress rule`() {
        val kaiju = series("Kaiju", chapters = 4)
        read(kaiju, 0, page = 9, at = 10)
        read(kaiju, 1, page = 3, at = 20)

        val summary = (index().sectionContent().items.single() as LibraryItem.Series).summary

        assertEquals(4, summary.chapterCount)
        assertEquals(2, summary.readCount)
        // Cap 1 read, Cap 2 on page 4 of 10 (decision 10): (1 + 0.4) / 4.
        assertEquals(0.35f, summary.fraction, 0.0001f)
        assertEquals(SeriesStatus.READING, summary.status)
        assertEquals("Cap 2", summary.resume?.chapterTitle)
        assertEquals(3, summary.resume?.page)
    }

    @Test
    fun `NOVO - never read series with a file found by a rescan`() {
        val lamina = series("Lâmina Azul", chapters = 0)
        doc(lamina, "Cap 1.pdf", addedAt = 50)
        series("Kaiju") // only first-scan files (addedAt = 0)

        val items = index().sectionContent().items.associate { it.name to (it as LibraryItem.Series).summary.isNew }

        assertEquals(mapOf("Kaiju" to false, "Lâmina Azul" to true), items)
    }

    @Test
    fun `NOVO - only files found after the last read count`() {
        val kaiju = series("Kaiju", chapters = 2)
        doc(kaiju, "Cap 3.pdf", addedAt = 100)
        read(kaiju, 0, page = 9, at = 200)
        assertFalse((index().sectionContent().items.single() as LibraryItem.Series).summary.isNew)

        doc(kaiju, "Cap 4.pdf", addedAt = 300)
        assertTrue((index().sectionContent().items.single() as LibraryItem.Series).summary.isNew)
    }

    @Test
    fun `chapter unit is VOLUME when most files start with vol`() {
        assertEquals(ChapterUnit.VOLUME, ChapterUnits.detect(listOf("Vol 1.pdf", "vol. 2.pdf", "Extra.pdf")))
        assertEquals(ChapterUnit.VOLUME, ChapterUnits.detect(listOf("Volume 1.pdf", "VÓL 2.pdf")))
        assertEquals(ChapterUnit.CHAPTER, ChapterUnits.detect(listOf("Vol 1.pdf", "Cap 2.pdf")))
        assertEquals(ChapterUnit.CHAPTER, ChapterUnits.detect(listOf("Cap 1.pdf", "Capítulo 2.pdf")))
        assertEquals(ChapterUnit.CHAPTER, ChapterUnits.detect(emptyList()))
    }

    @Test
    fun `sort by name is natural and keeps Avulsos last`() {
        series("Zeta")
        series("Arco 10")
        folder("Avulsos", FolderKind.SERIES, uri = LooseSeries.uri("f/root")).also { doc(it, "a.pdf") }
        series("arco 2")

        assertEquals(listOf("arco 2", "Arco 10", "Zeta", "Avulsos"), topNames(SeriesSort.NAME))
    }

    @Test
    fun `sort by recently read puts never read last in A-Z and groups count their latest series`() {
        val a = series("Alfa")
        series("Beta")
        val demolidor = folder("Demolidor", FolderKind.GROUP)
        val arco = series("Arco X", parent = demolidor)
        series("Charlie")
        val zeta = series("Zeta")
        read(a, 0, page = 1, at = 100)
        read(arco, 0, page = 1, at = 300)
        read(zeta, 0, page = 1, at = 200)

        assertEquals(listOf("Demolidor", "Zeta", "Alfa", "Beta", "Charlie"), topNames(SeriesSort.RECENTLY_READ))
    }

    @Test
    fun `sort by recently added is newest first with ties in A-Z`() {
        series("Beta", addedAt = 10)
        series("Alfa", addedAt = 10)
        series("Novo", addedAt = 50)
        folder("Avulsos", FolderKind.SERIES, addedAt = 99, uri = LooseSeries.uri("f/root")).also { doc(it, "a.pdf") }

        assertEquals(listOf("Novo", "Alfa", "Beta", "Avulsos"), topNames(SeriesSort.RECENTLY_ADDED))
    }

    @Test
    fun `continue reading lists series in progress, most recent first, not completed ones`() {
        val a = series("Alfa", chapters = 2)
        val b = series("Beta", chapters = 2)
        val done = series("Feita", chapters = 1)
        series("Nunca")
        read(a, 0, page = 2, at = 100)
        read(b, 0, page = 9, at = 300) // chapter finished: resumes at the next one
        read(done, 0, page = 9, at = 500)

        val continueReading = index().sectionContent().continueReading

        assertEquals(listOf("Beta", "Alfa"), continueReading.map { it.series.name })
        assertEquals("Cap 2", continueReading.first().resume.chapterTitle)
        assertEquals(300L, continueReading.first().lastReadAt)
    }

    @Test
    fun `group detail aggregates series at any depth`() {
        val demolidor = folder("Demolidor", FolderKind.GROUP)
        val arcoX = series("Arco X", parent = demolidor, chapters = 2, prefix = "Vol")
        val sub = folder("Extras", FolderKind.GROUP, parent = demolidor)
        val extra = series("Especiais", parent = sub, chapters = 2, prefix = "Vol")
        val arcoY = series("Arco Y", parent = demolidor, chapters = 1, prefix = "Vol")
        read(arcoX, 0, page = 9, at = 10)
        read(arcoX, 1, page = 9, at = 11)

        val group = index().group(demolidor.id)!!

        assertEquals(listOf("Arco X", "Arco Y", "Extras"), group.children.map { it.name })
        assertEquals(3, group.summary.childCount)
        assertEquals(5, group.summary.documentCount)
        assertEquals(2, group.summary.readCount)
        assertEquals(0.4f, group.summary.fraction)
        assertEquals(SeriesStatus.READING, group.summary.status)
        assertEquals(ChapterUnit.VOLUME, group.summary.unit)
        assertEquals(listOf(arcoX.id, arcoY.id, extra.id), group.summary.coverSeriesIds)
        assertEquals(listOf(Breadcrumb(null, "HQ"), Breadcrumb(demolidor.id, "Demolidor")), group.breadcrumbs)
        assertNull(index().group(arcoX.id))
    }

    @Test
    fun `group bar reaches 100 percent only when every chapter is finished`() {
        val demolidor = folder("Demolidor", FolderKind.GROUP)
        val arcoX = series("Arco X", parent = demolidor, chapters = 2, prefix = "Vol")
        read(arcoX, 0, page = 9, at = 10)
        read(arcoX, 1, page = 4, at = 11)

        val group = index().group(demolidor.id)!!

        assertEquals(2, group.summary.readCount)
        assertEquals(0.75f, group.summary.fraction, 0.0001f)
        assertEquals(SeriesStatus.READING, group.summary.status)
    }

    @Test
    fun `group and library show at most 99 percent while a chapter is in progress`() {
        // PR #44 review: 99.6% must not show as 100% before the last page.
        val demolidor = folder("Demolidor", FolderKind.GROUP)
        val arcoX = series("Arco X", parent = demolidor, chapters = 10, prefix = "Vol")
        (0 until 9).forEach { read(arcoX, it, page = 24, pageCount = 25, at = it.toLong()) }
        read(arcoX, 9, page = 23, pageCount = 25, at = 20)

        val group = index().group(demolidor.id)!!.summary
        val series = (index().group(demolidor.id)!!.children.single() as LibraryItem.Series).summary

        assertEquals(99, SeriesProgress.percent(group.fraction, group.status))
        assertEquals(99, SeriesProgress.percent(series.fraction, series.status))
    }

    @Test
    fun `group counts leave out the loose series, progress keeps it`() {
        val demolidor = folder("Demolidor", FolderKind.GROUP)
        series("Arco X", parent = demolidor, chapters = 3, prefix = "Vol")
        val loose = folder("Avulsos", FolderKind.SERIES, parent = demolidor, uri = LooseSeries.uri("f/Demolidor"))
        doc(loose, "Especial.pdf")
        read(loose, 0, page = 9, at = 10)

        val group = index().group(demolidor.id)!!

        assertEquals(listOf("Arco X", "Avulsos"), group.children.map { it.name })
        assertEquals(1, group.summary.childCount)
        assertEquals(3, group.summary.documentCount)
        assertEquals(1, group.summary.readCount)
        assertEquals(0.25f, group.summary.fraction)
        val tile = index().sectionContent().items.single() as LibraryItem.Group
        assertEquals(1, tile.summary.childCount)
    }

    @Test
    fun `series detail lists chapters with state and total pages`() {
        val demolidor = folder("Demolidor", FolderKind.GROUP)
        val arco = folder("Arco X", FolderKind.SERIES, parent = demolidor)
        doc(arco, "Vol 10.pdf", pageCount = 20)
        doc(arco, "Vol 2.pdf", pageCount = 30)
        read(arco, 0, page = 29, pageCount = 30, at = 5) // sorted: Vol 2 first

        val detail = index().series(arco.id)!!

        assertEquals(listOf("Vol 2", "Vol 10"), detail.chapters.map { it.title })
        assertEquals(listOf(ChapterState.Read, ChapterState.Unread), detail.chapters.map { it.state })
        assertEquals(50, detail.totalPages)
        assertEquals(listOf("HQ", "Demolidor", "Arco X"), detail.breadcrumbs.map { it.name })

        doc(arco, "Vol 11.pdf")
        assertNull(index().series(arco.id)!!.totalPages)
        assertNull(index().series(demolidor.id))
    }

    @Test
    fun `section counts series at any depth`() {
        val g = folder("Demolidor", FolderKind.GROUP)
        series("Arco X", parent = g)
        series("Kaiju")

        assertEquals(2, index().section.seriesCount)
    }
}
