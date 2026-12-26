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
import dev.tiago.tankoreader.ui.group.GroupUiState
import dev.tiago.tankoreader.ui.series.ChapterOrder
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
        val laminaDoVento = series("Lâmina do Vento", chapters = 4)
        read(laminaDoVento, 0, page = 9, at = 10)
        read(laminaDoVento, 1, page = 3, at = 20)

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
        series("Lâmina do Vento") // only first-scan files (addedAt = 0)

        val items = index().sectionContent().items.associate { it.name to (it as LibraryItem.Series).summary.isNew }

        assertEquals(mapOf("Lâmina do Vento" to false, "Lâmina Azul" to true), items)
    }

    @Test
    fun `NOVO - only files found after the last read count`() {
        val laminaDoVento = series("Lâmina do Vento", chapters = 2)
        doc(laminaDoVento, "Cap 3.pdf", addedAt = 100)
        read(laminaDoVento, 0, page = 9, at = 200)
        assertFalse((index().sectionContent().items.single() as LibraryItem.Series).summary.isNew)

        doc(laminaDoVento, "Cap 4.pdf", addedAt = 300)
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
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco = series("Arco 1", parent = capitaAurora)
        series("Charlie")
        val zeta = series("Zeta")
        read(a, 0, page = 1, at = 100)
        read(arco, 0, page = 1, at = 300)
        read(zeta, 0, page = 1, at = 200)

        assertEquals(listOf("Capitã Aurora", "Zeta", "Alfa", "Beta", "Charlie"), topNames(SeriesSort.RECENTLY_READ))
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
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco1 = series("Arco 1", parent = capitaAurora, chapters = 2, prefix = "Vol")
        val sub = folder("Extras", FolderKind.GROUP, parent = capitaAurora)
        val extra = series("Especiais", parent = sub, chapters = 2, prefix = "Vol")
        val arco2 = series("Arco 2", parent = capitaAurora, chapters = 1, prefix = "Vol")
        read(arco1, 0, page = 9, at = 10)
        read(arco1, 1, page = 9, at = 11)

        val group = index().group(capitaAurora.id)!!

        assertEquals(listOf("Arco 1", "Arco 2", "Extras"), group.children.map { it.name })
        assertEquals(3, group.summary.childCount)
        assertEquals(5, group.summary.documentCount)
        assertEquals(2, group.summary.readCount)
        assertEquals(0.4f, group.summary.fraction)
        assertEquals(SeriesStatus.READING, group.summary.status)
        assertEquals(ChapterUnit.VOLUME, group.summary.unit)
        assertEquals(listOf(arco1.id, arco2.id, extra.id), group.summary.coverSeriesIds)
        assertEquals(listOf(Breadcrumb(null, "HQ"), Breadcrumb(capitaAurora.id, "Capitã Aurora")), group.breadcrumbs)
        assertNull(index().group(arco1.id))
    }

    @Test
    fun `group bar reaches 100 percent only when every chapter is finished`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco1 = series("Arco 1", parent = capitaAurora, chapters = 2, prefix = "Vol")
        read(arco1, 0, page = 9, at = 10)
        read(arco1, 1, page = 4, at = 11)

        val group = index().group(capitaAurora.id)!!

        assertEquals(2, group.summary.readCount)
        assertEquals(0.75f, group.summary.fraction, 0.0001f)
        assertEquals(SeriesStatus.READING, group.summary.status)
    }

    @Test
    fun `group and library show at most 99 percent while a chapter is in progress`() {
        // PR #44 review: 99.6% must not show as 100% before the last page.
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco1 = series("Arco 1", parent = capitaAurora, chapters = 10, prefix = "Vol")
        (0 until 9).forEach { read(arco1, it, page = 24, pageCount = 25, at = it.toLong()) }
        read(arco1, 9, page = 23, pageCount = 25, at = 20)

        val group = index().group(capitaAurora.id)!!.summary
        val series = (index().group(capitaAurora.id)!!.children.single() as LibraryItem.Series).summary

        assertEquals(99, SeriesProgress.percent(group.fraction, group.status))
        assertEquals(99, SeriesProgress.percent(series.fraction, series.status))
    }

    @Test
    fun `group counts leave out the loose series, progress keeps it`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        series("Arco 1", parent = capitaAurora, chapters = 3, prefix = "Vol")
        val loose = folder("Avulsos", FolderKind.SERIES, parent = capitaAurora, uri = LooseSeries.uri("f/Capitã Aurora"))
        doc(loose, "Especial.pdf")
        read(loose, 0, page = 9, at = 10)

        val group = index().group(capitaAurora.id)!!

        assertEquals(listOf("Arco 1", "Avulsos"), group.children.map { it.name })
        assertEquals(1, group.summary.childCount)
        assertEquals(3, group.summary.documentCount)
        assertEquals(1, group.summary.readCount)
        assertEquals(0.25f, group.summary.fraction)
        val tile = index().sectionContent().items.single() as LibraryItem.Group
        assertEquals(1, tile.summary.childCount)
    }

    @Test
    fun `groups and series carry the id of their section, not only its name`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco = series("Arco 1", parent = capitaAurora)

        for (rootId in listOf(1L, 2L)) {
            val index = LibraryIndex(RootSnapshot(root.copy(id = rootId), accessible = true, folders, documents, progress))
            assertEquals(rootId, index.group(capitaAurora.id)!!.rootId)
            assertEquals(rootId, index.series(arco.id)!!.rootId)
        }
    }

    @Test
    fun `a real folder named Avulsos follows the normal order in both directions`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        for (name in listOf("Arco 1", "Arco 2", "Avulsos")) series(name, parent = capitaAurora)

        assertEquals(listOf("Arco 1", "Arco 2", "Avulsos"), childrenOnScreen(capitaAurora, ChapterOrder.ASCENDING))
        assertEquals(listOf("Avulsos", "Arco 2", "Arco 1"), childrenOnScreen(capitaAurora, ChapterOrder.DESCENDING))
    }

    @Test
    fun `only the generated Avulsos stays last when a real folder has the same name`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val real = series("Avulsos", parent = capitaAurora)
        for (name in listOf("Arco 1", "Zênite")) series(name, parent = capitaAurora)
        val generated = folder("Avulsos", FolderKind.SERIES, parent = capitaAurora, uri = LooseSeries.uri("f/Capitã Aurora"))
        doc(generated, "Especial.pdf")

        fun ids(order: ChapterOrder) =
            GroupUiState.Ready(index().group(capitaAurora.id)!!, order).orderedChildren.filter { it.name == "Avulsos" }.map { it.folderId }

        assertEquals(listOf("Arco 1", "Avulsos", "Zênite", "Avulsos"), childrenOnScreen(capitaAurora, ChapterOrder.ASCENDING))
        assertEquals(listOf("Zênite", "Avulsos", "Arco 1", "Avulsos"), childrenOnScreen(capitaAurora, ChapterOrder.DESCENDING))
        for (order in ChapterOrder.entries) assertEquals(listOf(real.id, generated.id), ids(order))
    }

    private fun childrenOnScreen(group: Folder, order: ChapterOrder): List<String> =
        GroupUiState.Ready(index().group(group.id)!!, order).orderedChildren.map { it.name }

    @Test
    fun `chapters with suffixes are listed before the decimal chapter`() {
        val series = folder("Lâmina do Vento", FolderKind.SERIES)
        listOf("Cap 11.pdf", "Cap 10.5.pdf", "Cap 10a.cbz", "Cap 10_extra.pdf", "Cap 10.pdf").forEach { doc(series, it) }

        assertEquals(
            listOf("Cap 10", "Cap 10_extra", "Cap 10a", "Cap 10.5", "Cap 11"),
            index().series(series.id)!!.chapters.map { it.title },
        )
    }

    @Test
    fun `three volumes and a loose file - the header counts three, the progress all four`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco = series("Arco 1", parent = capitaAurora, chapters = 3, prefix = "Vol")
        val loose = folder("Avulsos", FolderKind.SERIES, parent = capitaAurora, uri = LooseSeries.uri("f/Capitã Aurora"))
        doc(loose, "Especial.pdf")
        repeat(3) { read(arco, it, page = 9, at = 10L + it) }

        val volumesRead = index().group(capitaAurora.id)!!
        assertEquals(3, volumesRead.summary.documentCount)
        assertEquals(3, volumesRead.summary.readCount)
        assertEquals(0.75f, volumesRead.summary.fraction)
        assertEquals(SeriesStatus.READING, volumesRead.summary.status)

        read(loose, 0, page = 9, at = 20)

        val allRead = index().group(capitaAurora.id)!!
        assertEquals(1, allRead.summary.childCount)
        assertEquals(3, allRead.summary.documentCount)
        assertEquals(4, allRead.summary.readCount)
        assertEquals(1f, allRead.summary.fraction)
        assertEquals(SeriesStatus.COMPLETED, allRead.summary.status)
        for (child in allRead.children) {
            val summary = (child as LibraryItem.Series).summary
            assertTrue(summary.name, summary.readCount <= summary.chapterCount)
        }
    }

    @Test
    fun `series detail lists chapters with state and total pages`() {
        val capitaAurora = folder("Capitã Aurora", FolderKind.GROUP)
        val arco = folder("Arco 1", FolderKind.SERIES, parent = capitaAurora)
        doc(arco, "Vol 10.pdf", pageCount = 20)
        doc(arco, "Vol 2.pdf", pageCount = 30)
        read(arco, 0, page = 29, pageCount = 30, at = 5) // sorted: Vol 2 first

        val detail = index().series(arco.id)!!

        assertEquals(listOf("Vol 2", "Vol 10"), detail.chapters.map { it.title })
        assertEquals(listOf(ChapterState.Read, ChapterState.Unread), detail.chapters.map { it.state })
        assertEquals(50, detail.totalPages)
        assertEquals(listOf("HQ", "Capitã Aurora", "Arco 1"), detail.breadcrumbs.map { it.name })

        doc(arco, "Vol 11.pdf")
        assertNull(index().series(arco.id)!!.totalPages)
        assertNull(index().series(capitaAurora.id))
    }

    @Test
    fun `section counts series at any depth`() {
        val g = folder("Capitã Aurora", FolderKind.GROUP)
        series("Arco 1", parent = g)
        series("Lâmina do Vento")

        assertEquals(2, index().section.seriesCount)
    }
}
