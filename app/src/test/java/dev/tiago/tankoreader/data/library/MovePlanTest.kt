package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Issue #83: which series and files keep their identity (row, progress, settings) when folders change between scans. */
class MovePlanTest {

    private val planner = IndexPlanner(
        folderUri = { key -> if (key.loose) LooseSeries.uri("uri/${key.documentId}") else "uri/${key.documentId}" },
        documentUri = { id -> "uri/$id" },
    )

    /**
     * What a scan does to a library of series, given as folder to file names to content; the content
     * stands for the bytes (what is after a '#' does not count for the size). A folder with a '/'
     * is inside a group. Every file is dated by its content, so another content is another version.
     */
    private inner class Rescan(
        before: Map<String, Map<String, String>>,
        after: Map<String, Map<String, String>>,
        neverRead: Set<String> = emptySet(),
        unreadable: Set<String> = emptySet(),
    ) {
        private val oldFolders = mutableListOf<Folder>()
        private val oldFiles = mutableListOf<Document>()
        private val plan: IndexPlan

        init {
            for ((path, files) in before) {
                val group = path.substringBefore('/', "").takeIf { it.isNotEmpty() }
                val parent = group?.let { name -> oldFolders.find { it.name == name } ?: folder(name, null, FolderKind.GROUP) }
                val series = folder(path, parent?.id, FolderKind.SERIES)
                for ((name, content) in files) {
                    oldFiles += Document(
                        id = 100L + oldFiles.size, folderId = series.id, documentUri = "uri/$path/$name", name = name,
                        mimeType = "application/pdf", sortKey = NaturalOrder.sortKey(name), sizeBytes = size(content),
                        lastModified = content.hashCode().toLong(), pageCount = 30, fingerprint = content.takeIf { "$path/$name" !in neverRead },
                    )
                }
            }
            val groups = after.keys.groupBy { it.substringBefore('/', "") }
            val found = groups.flatMap { (group, paths) ->
                val series = paths.map { path -> series(path, after.getValue(path)) }
                if (group.isEmpty()) series else listOf(ClassifiedFolder(FolderKey(group), group, 1, FolderKind.GROUP, children = series))
            }
            val contents = after.flatMap { (path, files) -> files.map { "uri/$path/${it.key}" to it.value } }.toMap()
            val read = planner.filesToRead(found, oldFolders, oldFiles)
                .associate { it.documentUri to contents.getValue(it.documentUri).takeIf { _ -> it.documentUri.removePrefix("uri/") !in unreadable } }
            plan = planner.plan(1, found, oldFolders, oldFiles, firstScan = false, now = 900, fingerprints = read)
        }

        private fun folder(name: String, parentId: Long?, kind: FolderKind) =
            Folder(oldFolders.size + 1L, 1, parentId, "uri/$name", name, kind, NaturalOrder.sortKey(name), 1, 500).also { oldFolders += it }

        private fun series(path: String, files: Map<String, String>) = ClassifiedFolder(
            FolderKey(path), path, 1, FolderKind.SERIES,
            documents = files.map { (name, content) -> ScanEntry("$path/$name", name, "application/pdf", size(content), content.hashCode().toLong()) },
        )

        private fun size(content: String) = content.substringBefore('#').length.toLong()

        /** Files that went on at another place. */
        val files = plan.renames.associate { it.fromUri.removePrefix("uri/") to it.toUri.removePrefix("uri/") }

        /** Series that went on in another folder: the same row at another URI. */
        val series: Map<String, String> = plan.folderWrites.mapNotNull { write ->
            val old = oldFolders.find { it.id == write.row.id && it.kind == FolderKind.SERIES && write.row.kind == FolderKind.SERIES }
            old?.takeIf { it.documentUri != write.row.documentUri }?.let { it.name to write.row.documentUri.removePrefix("uri/") }
        }.toMap()

        /** Folders that had a series and now have another one, new. */
        val startedOver = plan.folderWrites.filter { it.row.id == 0L }.mapNotNull { write ->
            oldFolders.find { it.kind == FolderKind.SERIES && it.documentUri == write.row.documentUri }?.name
        }.toSet()

        val lostProgress = plan.removedDocumentUris.map { it.removePrefix("uri/") }.toSet()
    }

    private fun chapters(count: Int, of: String = "s") = (1..count).associate { "$it.pdf" to "$of$it".padEnd(10 + it, '.') }

    private fun Map<String, String>.only(vararg numbers: Int) = filterKeys { name -> name.removeSuffix(".pdf").toInt() in numbers }

    @Test
    fun `renamed series goes on with every file`() {
        val result = Rescan(mapOf("S" to chapters(3)), mapOf("T" to chapters(3)))

        assertEquals(mapOf("S" to "T"), result.series)
        assertEquals(3, result.files.size)
        assertEquals(emptySet<String>(), result.lostProgress)
    }

    @Test
    fun `series renamed with a chapter less and another more is still the same`() {
        val result = Rescan(mapOf("S" to chapters(4)), mapOf("T" to chapters(4).only(1, 2, 3) + ("new.pdf" to "new")))

        assertEquals(mapOf("S" to "T"), result.series)
        assertEquals(setOf("S/4.pdf"), result.lostProgress)
    }

    @Test
    fun `series split in halves gives its files but its settings to neither`() {
        val result = Rescan(mapOf("S" to chapters(4)), mapOf("A" to chapters(4).only(1, 2), "B" to chapters(4).only(3, 4)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(4, result.files.size)
    }

    @Test
    fun `most files taken to a new folder do not take the series that stays`() {
        val result = Rescan(mapOf("S" to chapters(4)), mapOf("S" to chapters(4).only(4), "T" to chapters(4).only(1, 2, 3)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(3, result.files.size)
    }

    @Test
    fun `a file alone in a new folder is not its series`() {
        val result = Rescan(mapOf("S" to chapters(5)), mapOf("T" to chapters(5).only(2)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(mapOf("S/2.pdf" to "T/2.pdf"), result.files)
    }

    @Test
    fun `series emptied into one that already existed leaves that one alone`() {
        val result = Rescan(
            mapOf("S" to chapters(3), "T" to mapOf("t.pdf" to "t")),
            mapOf("T" to chapters(3)),
        )

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(3, result.files.size)
        assertEquals(setOf("T/t.pdf"), result.lostProgress)
    }

    @Test
    fun `renumbered series go on even when file names repeat`() {
        val result = Rescan(
            mapOf("1" to chapters(3, "a"), "2" to chapters(3, "b")),
            mapOf("2" to chapters(3, "a"), "3" to chapters(3, "b")),
        )

        assertEquals(mapOf("1" to "2", "2" to "3"), result.series)
        assertEquals("2/1.pdf", result.files["1/1.pdf"])
        assertEquals("3/1.pdf", result.files["2/1.pdf"])
        assertEquals(emptySet<String>(), result.lostProgress)
    }

    /** Most of each folder is shared, at the same names, so only the folders tell which file is which. */
    @Test
    fun `files shared by renumbered series follow each one`() {
        val shared = chapters(1, "shared") + mapOf("x.pdf" to "extra", "y.pdf" to "extras")
        val result = Rescan(
            mapOf("1" to mapOf("a.pdf" to "a", "b.pdf" to "bb", "c.pdf" to "ccc", "d.pdf" to "dddd") + shared, "2" to mapOf("e.pdf" to "eeeee", "f.pdf" to "ffffff", "g.pdf" to "ggggggg", "h.pdf" to "hhhhhhhh") + shared),
            mapOf("2" to mapOf("a.pdf" to "a", "b.pdf" to "bb", "c.pdf" to "ccc", "d.pdf" to "dddd") + shared, "3" to mapOf("e.pdf" to "eeeee", "f.pdf" to "ffffff", "g.pdf" to "ggggggg", "h.pdf" to "hhhhhhhh") + shared),
        )

        assertEquals(mapOf("1" to "2", "2" to "3"), result.series)
        for (name in shared.keys) {
            assertEquals("2/$name", result.files["1/$name"])
            assertEquals("3/$name", result.files["2/$name"])
        }
    }

    @Test
    fun `series that swap names swap back their identity`() {
        val result = Rescan(
            mapOf("A" to chapters(2, "a"), "B" to chapters(2, "b")),
            mapOf("A" to chapters(2, "b"), "B" to chapters(2, "a")),
        )

        assertEquals(mapOf("A" to "B", "B" to "A"), result.series)
        assertEquals(4, result.files.size)
    }

    @Test
    fun `series moved into a folder of its old name goes on inside it`() {
        val result = Rescan(mapOf("S" to chapters(3)), mapOf("S/Season 1" to chapters(3), "S/Season 2" to chapters(2, "other")))

        assertEquals(mapOf("S" to "S/Season 1"), result.series)
        assertEquals(3, result.files.size)
    }

    @Test
    fun `series moved up takes the place of its group`() {
        val result = Rescan(mapOf("G/S" to chapters(3)), mapOf("G" to chapters(3)))

        assertEquals(mapOf("G/S" to "G"), result.series)
        assertEquals(3, result.files.size)
    }

    /** Codex, PR #107: the one that stays has a copy in another series, and that is no reason to doubt it. */
    @Test
    fun `chapter that stays while the others leave keeps its series`() {
        val extra = mapOf("extra.pdf" to chapters(3).getValue("1.pdf"))
        val other = chapters(5, "other").mapKeys { "other ${it.key}" }
        val stays = chapters(3).only(1)
        val left = chapters(3).only(2, 3)
        for ((place, files) in listOf("Other" to other + left, "New" to left)) {
            val result = Rescan(mapOf("S" to chapters(3), "Copies" to extra, "Other" to other), mapOf("S" to stays, "Copies" to extra, "Other" to other, place to files))

            assertEquals(emptyMap<String, String>(), result.series)
            assertEquals(emptySet<String>(), result.startedOver)
            assertEquals(emptySet<String>(), result.lostProgress)
            assertEquals(setOf("S/2.pdf", "S/3.pdf"), result.files.keys)
        }
    }

    @Test
    fun `chapter replaced by a new version goes on when one of another series arrives`() {
        val result = Rescan(
            mapOf("S" to mapOf("1.pdf" to "old"), "Other" to chapters(3)),
            mapOf("S" to mapOf("1.pdf" to "new version", "2.pdf" to chapters(3).getValue("2.pdf")), "Other" to chapters(3).only(1, 3)),
        )

        assertEquals(emptySet<String>(), result.startedOver)
        assertEquals(emptySet<String>(), result.lostProgress)
        assertEquals(mapOf("Other/2.pdf" to "S/2.pdf"), result.files)
    }

    /** Which file goes on, nobody can tell, but the folder still has what only this series had. */
    @Test
    fun `series whose files were renamed and copied elsewhere is the same`() {
        val renamed = chapters(3).mapKeys { "new ${it.key}" }
        val result = Rescan(mapOf("S" to chapters(3)), mapOf("S" to renamed, "Backup" to renamed))

        assertEquals(emptySet<String>(), result.startedOver)
        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(emptyMap<String, String>(), result.files)
    }

    // A name that something else took

    @Test
    fun `new folder before the others leaves each one its own`() {
        val result = Rescan(
            mapOf("1" to chapters(3, "a"), "2" to chapters(3, "b")),
            mapOf("1" to chapters(2, "new"), "2" to chapters(3, "a"), "3" to chapters(3, "b")),
        )

        assertEquals(mapOf("1" to "2", "2" to "3"), result.series)
        assertEquals(setOf("1"), result.startedOver)
        assertEquals(6, result.files.size)
    }

    /** The copy has other names and sizes, so nobody reads it. */
    @Test
    fun `renamed series goes on when a copy of another one took its name`() {
        val other = mapOf("vol.pdf" to "a volume of another size")
        val result = Rescan(mapOf("S" to chapters(3), "Other" to other), mapOf("T" to chapters(3), "S" to other, "Other" to other))

        assertEquals(mapOf("S" to "T"), result.series)
        assertEquals(setOf("S"), result.startedOver)
    }

    /** The contents that the seeds 852451, 1100942 and 51579 of the first generated test had (Codex, PR #107). */
    @Test
    fun `cases found among a million generated ones`() {
        val seed852451 = Rescan(mapOf("0" to mapOf("f0" to "c1"), "1" to mapOf("f0" to "c101", "f1" to "c1")), mapOf("1" to mapOf("f0" to "c1")))
        val seed1100942 = Rescan(
            mapOf("0" to mapOf("f0" to "c0"), "1" to mapOf("f0" to "c101", "f1" to "c0", "f2" to "c102#", "f3" to "c103##")),
            mapOf("1" to mapOf("f0" to "c0")),
        )
        for (result in listOf(seed852451, seed1100942)) {
            assertEquals(emptyMap<String, String>(), result.files)
            assertEquals(emptyMap<String, String>(), result.series)
            assertEquals(setOf("1"), result.startedOver)
        }

        val stays = mapOf("f0" to "one", "f1" to "more")
        val seed51579 = Rescan(
            mapOf("0" to mapOf("f0" to "a", "f1" to "bb"), "1" to stays, "3" to mapOf("f0" to "deleted")),
            mapOf("3" to mapOf("f0" to "a", "f1" to "bb"), "1" to stays, "0" to mapOf("x18" to "more")),
        )
        assertEquals(mapOf("0/f0" to "3/f0", "0/f1" to "3/f1"), seed51579.files)
        assertEquals(setOf("0", "3"), seed51579.startedOver)
    }

    // Identical content

    @Test
    fun `identical series renamed together transfer nothing`() {
        val result = Rescan(mapOf("A" to chapters(3), "B" to chapters(3)), mapOf("C" to chapters(3), "D" to chapters(3)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(emptyMap<String, String>(), result.files)
        assertEquals(6, result.lostProgress.size)
    }

    @Test
    fun `only one of two identical series left under another name transfers nothing`() {
        val result = Rescan(mapOf("A" to chapters(3), "B" to chapters(3)), mapOf("C" to chapters(3)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(emptyMap<String, String>(), result.files)
    }

    @Test
    fun `series found in two new places transfers nothing`() {
        val result = Rescan(mapOf("A" to chapters(3)), mapOf("B" to chapters(3), "C" to chapters(3)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(emptyMap<String, String>(), result.files)
    }

    /** C may as well be a copy of B, with A deleted. */
    @Test
    fun `series renamed while an identical one stays starts over`() {
        val result = Rescan(mapOf("A" to chapters(3), "B" to chapters(3)), mapOf("B" to chapters(3), "C" to chapters(3)))

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(emptyMap<String, String>(), result.files)
    }

    /** Codex, PR #107: neither left its folder, which still has most of it. */
    @Test
    fun `identical series with a file renamed in each stay where they are`() {
        for (count in listOf(1, 2, 5)) {
            val after = chapters(count) - "1.pdf" + ("first.pdf" to chapters(count).getValue("1.pdf"))
            val result = Rescan(mapOf("A" to chapters(count), "B" to chapters(count)), mapOf("A" to after, "B" to after))

            assertEquals(emptyMap<String, String>(), result.series)
            assertEquals(mapOf("A/1.pdf" to "A/first.pdf", "B/1.pdf" to "B/first.pdf"), result.files)
        }
    }

    /** Codex, PR #107: the original may be any of the two, also when one of them is in a series that was there. */
    @Test
    fun `copied series whose original went into another one goes on nowhere`() {
        for (count in listOf(1, 3)) {
            val arc = chapters(5, "arc").mapKeys { "arc ${it.key}" }
            val result = Rescan(mapOf("S" to chapters(count), "Arc" to arc), mapOf("Backup" to chapters(count), "Arc" to arc + chapters(count)))

            assertEquals(emptyMap<String, String>(), result.series)
            assertEquals(emptyMap<String, String>(), result.files)
        }
    }

    /** One chapter is in two places; the others say which folder is the series. */
    @Test
    fun `file of a renamed series that is also elsewhere goes on nowhere`() {
        val result = Rescan(
            mapOf("S" to chapters(4), "Arc" to chapters(3, "arc")),
            mapOf("T" to chapters(4), "Arc" to chapters(3, "arc") + ("x.pdf" to chapters(4).getValue("1.pdf"))),
        )

        assertEquals(mapOf("S" to "T"), result.series)
        assertEquals(setOf("S/2.pdf", "S/3.pdf", "S/4.pdf"), result.files.keys)
    }

    /** Which of the two it is, nobody can tell: the settings of the folder stay with neither. */
    @Test
    fun `folder left with files of another series only is a new series`() {
        val result = Rescan(
            mapOf("S" to chapters(4), "T" to mapOf("t.pdf" to "t")),
            mapOf("T" to chapters(4).only(1, 2), "U" to chapters(4).only(3, 4)),
        )

        assertEquals(emptyMap<String, String>(), result.series)
        assertEquals(setOf("T"), result.startedOver)
        assertEquals(4, result.files.size)
    }

    @Test
    fun `folder whose files were all replaced by new ones is the same series`() {
        val result = Rescan(mapOf("S" to chapters(3)), mapOf("S" to chapters(3, "better")))

        assertEquals(emptySet<String>(), result.startedOver)
    }

    @Test
    fun `file shared by two renamed series follows each one`() {
        val credits = mapOf("credits.pdf" to "credits")
        val result = Rescan(
            mapOf("A" to chapters(3, "a") + credits, "B" to chapters(3, "b") + credits),
            mapOf("C" to chapters(3, "a") + credits, "D" to chapters(3, "b") + credits),
        )

        assertEquals(mapOf("A" to "C", "B" to "D"), result.series)
        assertEquals("C/credits.pdf", result.files["A/credits.pdf"])
        assertEquals("D/credits.pdf", result.files["B/credits.pdf"])
    }

    @Test
    fun `identical files inside a renamed series are paired in natural order`() {
        val result = Rescan(
            mapOf("S" to mapOf("10.pdf" to "same", "2.pdf" to "same")),
            mapOf("T" to mapOf("vol 10.pdf" to "same", "vol 2.pdf" to "same")),
        )

        assertEquals(mapOf("S/2.pdf" to "T/vol 2.pdf", "S/10.pdf" to "T/vol 10.pdf"), result.files)
    }

    @Test
    fun `file that shows up elsewhere while an identical one stays may be a copy of that one`() {
        val result = Rescan(
            mapOf("A" to chapters(2, "a") + ("x.pdf" to "same"), "B" to mapOf("x.pdf" to "same"), "C" to chapters(2, "c")),
            mapOf("A" to chapters(2, "a"), "B" to mapOf("x.pdf" to "same"), "C" to chapters(2, "c") + ("x.pdf" to "same")),
        )

        assertEquals(emptyMap<String, String>(), result.files)
        assertEquals(setOf("A/x.pdf"), result.lostProgress)
    }

    @Test
    fun `moved file is not recognized while one of the same size is unknown`() {
        val before = mapOf("A" to chapters(2, "a") + ("x.pdf" to "one#x"), "B" to chapters(2, "b") + ("y.pdf" to "one#y"))
        val after = mapOf("A" to chapters(2, "a"), "B" to chapters(2, "b") + ("y.pdf" to "one#y") + ("x.pdf" to "one#x"))

        assertEquals(mapOf("A/x.pdf" to "B/x.pdf"), Rescan(before, after).files)
        assertEquals(emptyMap<String, String>(), Rescan(before, after, neverRead = setOf("B/y.pdf")).files)
        assertEquals(emptyMap<String, String>(), Rescan(before, after, unreadable = setOf("B/x.pdf")).files)
    }

    @Test
    fun `file moved over another one replaces it`() {
        val result = Rescan(
            mapOf("A" to chapters(2, "a") + ("x.pdf" to "moved"), "B" to chapters(2, "b")),
            mapOf("A" to chapters(2, "a"), "B" to chapters(2, "b") + ("1.pdf" to "moved")),
        )

        assertEquals(mapOf("A/x.pdf" to "B/1.pdf"), result.files)
        assertEquals(setOf("B/1.pdf"), result.lostProgress)
    }
}
