package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Issue #83 over thousands of small generated libraries: one to three roots, unique and repeated
 * contents, and one to three operations between two scans. The simulated disk knows where each file
 * and folder really came from; the matcher only sees what a scan would show it.
 *
 * What looks the same on disk is accepted as the same: a file copied whose original is then deleted
 * was moved, and identical files of one series stand for each other (issue #66).
 *
 * A **new or copied** file never takes a name used before. There the app keeps the progress with
 * the name, as for an edited file (issue #66), and nothing on disk tells the two apart.
 *
 * Every scenario is made from its number, so a failure repeats.
 */
class GeneratedMovesTest {

    private class Dir(val root: Int, val name: String, val row: Long?, val copyOf: Long? = null, val files: MutableList<Item> = mutableListOf()) {
        val uri get() = "root$root/$name"
    }

    /** [row]: of the file itself, wherever it went. [copyOf]: the row whose content it was copied from. */
    private class Item(val name: String, val content: String, val modified: Long, val row: Long?, val copyOf: Long? = null) {
        val origin get() = row ?: copyOf
        fun named(name: String) = Item(name, content, modified, row, copyOf)
    }

    private inner class Scenario(seed: Int) {
        private val random = Random(seed)
        private var next = 0
        private val dirs = mutableListOf<Dir>()
        private val ops = mutableListOf<String>()
        private val roots = random.nextInt(1, 4)
        private val uniqueContents = random.nextInt(3) == 0
        private val folders: List<Folder>
        private val rows: List<Document>
        private val before: String

        init {
            var id = 1L
            repeat(random.nextInt(1, 5)) { index ->
                val source = dirs.randomOrNull(random)?.takeIf { !uniqueContents && random.nextInt(3) == 0 }
                val files = source?.files?.map { it.name to it.content }
                    ?: List(random.nextInt(1, 5)) { "f$it" to content() }
                dirs += Dir(random.nextInt(roots), "d$index", id++, files = files.mapTo(mutableListOf()) { (name, content) -> Item(name, content, time(), id++) })
            }
            folders = dirs.map { Folder(it.row!!, it.root.toLong(), null, it.uri, it.name, FolderKind.SERIES, it.name, 1) }
            // Now and then a file that nobody could read yet.
            val unread = random.nextInt(8) == 0
            rows = dirs.flatMap { dir ->
                dir.files.map {
                    Document(
                        it.row!!, dir.row!!, "${dir.uri}/${it.name}", it.name, "application/pdf", it.name, size(it.content), it.modified,
                        fingerprint = it.content.takeUnless { unread && random.nextInt(4) == 0 },
                    )
                }
            }
            before = show()
            repeat(random.nextInt(1, 4)) { operate() }
        }

        private val rowsById = rows.associateBy { it.id }
        private val foldersById = folders.associateBy { it.id }
        private val oldUris = folders.associate { it.id to it.documentUri }
        private val oldSizes = rows.groupingBy { it.folderId }.eachCount()

        private fun time() = 1000L + next++

        /** Different contents may have the same size. */
        private fun size(content: String) = 100L + content.removePrefix("c").toInt() % 7

        private fun content() = if (uniqueContents || random.nextInt(3) > 0) "c${100 + next++}" else "c${random.nextInt(3)}"

        private fun freshName() = "x${next++}"

        /** A name that is free now; when [reused], maybe one that another file or folder had before this scan. */
        private fun freeName(taken: Collection<String>, prefix: String, reused: Boolean) =
            (List(5) { "$prefix$it" } - taken.toSet()).randomOrNull(random)?.takeIf { reused && random.nextBoolean() } ?: freshName()

        private fun Dir.freeName(file: Item) = freeName(files.map { it.name }, "f", reused = file.row != null)

        private fun replace(dir: Dir, to: Dir) {
            dirs[dirs.indexOf(dir)] = to
        }

        private fun Dir.at(root: Int, name: String) = Dir(root, name, row, copyOf, files)

        private fun freeDirName(dir: Dir, root: Int) = freeName(dirs.filter { it.root == root }.map { it.name }, "d", reused = dir.row != null)

        private fun someDirOrNew(): Dir =
            if (random.nextInt(4) > 0) dirs.random(random) else Dir(random.nextInt(roots), freshName(), null).also { dirs += it }

        private fun operate() {
            val dir = dirs.filter { it.files.isNotEmpty() }.randomOrNull(random) ?: return
            val file = dir.files.random(random)
            fun log(what: String) { ops += what }
            when (random.nextInt(13)) {
                0, 1 -> {
                    val to = dir.freeName(file)
                    log("rename ${dir.uri}/${file.name} -> $to")
                    dir.files[dir.files.indexOf(file)] = file.named(to)
                }
                2, 3 -> {
                    val to = someDirOrNew()
                    if (to === dir) return
                    val moved = file.named(if (file.row != null && to.files.none { it.name == file.name }) file.name else to.freeName(file))
                    log("move ${dir.uri}/${file.name} -> ${to.uri}/${moved.name}")
                    dir.files -= file
                    to.files += moved
                }
                4 -> {
                    val to = someDirOrNew()
                    val copy = Item(freshName(), file.content, if (random.nextBoolean()) file.modified else time(), null, file.origin)
                    log("copy ${dir.uri}/${file.name} -> ${to.uri}/${copy.name}")
                    to.files += copy
                }
                5 -> {
                    log("delete ${dir.uri}/${file.name}")
                    dir.files -= file
                }
                6 -> {
                    val added = Item(freshName(), content(), time(), null)
                    log("add ${dir.uri}/${added.name}=${added.content}")
                    dir.files += added
                }
                7 -> {
                    val other = dirs.filter { it.files.isNotEmpty() }.random(random)
                    val target = other.files.random(random)
                    if (target === file || file.row == null || target.row == null) return
                    log("swap ${dir.uri}/${file.name} <-> ${other.uri}/${target.name}")
                    val (i, j) = dir.files.indexOf(file) to other.files.indexOf(target)
                    dir.files[i] = target.named(file.name)
                    other.files[j] = file.named(target.name)
                }
                8 -> {
                    val to = dir.at(dir.root, freeDirName(dir, dir.root))
                    log("rename ${dir.uri} -> ${to.name}")
                    replace(dir, to)
                }
                9 -> {
                    val root = random.nextInt(roots)
                    val to = dir.at(root, freeDirName(dir, root))
                    log("move ${dir.uri} -> ${to.uri}")
                    replace(dir, to)
                }
                10 -> {
                    val copy = Dir(random.nextInt(roots), freshName(), null, dir.row ?: dir.copyOf)
                    dir.files.mapTo(copy.files) { Item(it.name, it.content, it.modified, null, it.origin) }
                    log("copy ${dir.uri} -> ${copy.uri}")
                    dirs += copy
                }
                11 -> {
                    log("delete ${dir.uri}")
                    dirs -= dir
                }
                12 -> {
                    val other = dirs.random(random)
                    if (other === dir || dir.row == null || other.row == null) return
                    log("swap ${dir.uri} <-> ${other.uri}")
                    val (a, b) = dir.at(other.root, other.name) to other.at(dir.root, dir.name)
                    val (i, j) = dirs.indexOf(dir) to dirs.indexOf(other)
                    dirs[i] = a
                    dirs[j] = b
                }
            }
        }

        private fun show() = dirs.filter { it.files.isNotEmpty() }
            .joinToString("; ") { dir -> "${dir.uri}#${dir.row}{${dir.files.joinToString { "${it.name}=${it.content}#${it.row}" }}}" }

        private val present get() = dirs.filter { it.files.isNotEmpty() }

        /** The file really is [row]: itself, or the only thing left of it, or the only one that ever had its content. */
        private fun Item.continues(row: Long): Boolean {
            val now = present.flatMap { it.files }
            return this.row == row || (copyOf == row && now.count { it.origin == row } == 1) ||
                (oldContent(rowsById.getValue(row)) == content && rows.count { oldContent(it) == content } == 1 && now.count { it.content == content } == 1)
        }

        private fun Dir.continues(folder: Long): Boolean =
            row == folder ||
                (copyOf == folder && present.count { (it.row ?: it.copyOf) == folder } == 1) ||
                files.count { file -> rows.any { it.folderId == folder && file.continues(it.id) } }
                    .let { it * 2 > files.size && it * 2 > oldSizes.getValue(folder) }

        /**
         * On disk it is [folder], whatever went on: every name and content of it, or most of its
         * contents in its own place.
         */
        private fun Dir.looksLike(folder: Folder): Boolean {
            val whole = rows.filter { it.folderId == folder.id }.associate { it.name to oldContent(it) }
            if (files.associate { it.name to it.content } == whole) return true
            if (uri != folder.documentUri) return false
            // No file known to be only of this series, so nothing shows that another one took its place.
            if (rows.any { it.fingerprint == null } || whole.values.all { content -> rows.any { it.folderId != folder.id && oldContent(it) == content } }) return true
            val left = rows.filter { it.folderId == folder.id }.mapTo(mutableListOf()) { oldContent(it) }
            val shared = files.count { left.remove(it.content) }
            return shared * 2 > files.size && shared * 2 > oldSizes.getValue(folder.id)
        }

        /** What is wrong with what the matcher answered; null when nothing is. */
        fun problem(): Problem? {
            val now = present
            val found = now.map { dir ->
                FoundSeries(dir.root.toLong(), dir.uri, dir.files.map { FoundFile("${dir.uri}/${it.name}", ScanEntry(it.name, it.name, "application/pdf", size(it.content), it.modified)) })
            }
            val contents = now.flatMap { dir -> dir.files.map { "${dir.uri}/${it.name}" to it.content } }.toMap()
            val matcher = RenameMatcher(found, folders, rows)
            val result = matcher.match(matcher.filesToRead().associate { it.documentUri to contents.getValue(it.documentUri) })
            fun problem(kind: String, detail: String) =
                Problem(kind, ops.size * 100 + rows.size + contents.size, "$kind: $detail\n  before: $before\n  ops:    $ops\n  after:  ${show()}")

            val usedTwice = result.documents.values.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
            if (usedTwice.isNotEmpty()) return problem("row used twice", "$usedTwice")
            if (result.movedSeries.values.distinctBy { it.id }.size != result.movedSeries.size) return problem("series used twice", "")
            val moved = result.movedSeries.values.map { it.id }.toSet()
            for (dir in now) {
                for (file in dir.files) {
                    val uri = "${dir.uri}/${file.name}"
                    val row = result.documents[uri] ?: continue
                    val sameContent = oldContent(row) == file.content
                    // While some file was never read, one that changed may have been edited and keeps its name's row.
                    val untouched = row.documentUri == uri && (sameContent || rows.any { it.fingerprint == null })
                    val right = file.continues(row.id) ||
                        (sameContent && (dir.continues(row.folderId) || dir.looksLike(foldersById.getValue(row.folderId))))
                    val kind = when {
                        file.row == null -> "copy took the row of a file that is still there"
                        rowsById.getValue(file.row).documentUri == uri -> "file that stayed got the row of another"
                        else -> "file of another"
                    }
                    if (!untouched && !right) return problem(kind, "$uri got the row ${row.id} of ${row.documentUri}")
                }
                val arrived = result.movedSeries[dir.uri]
                if (arrived != null && !dir.continues(arrived.id) && !dir.looksLike(arrived)) return problem("series of another", "${dir.uri} got ${arrived.documentUri}")
                if (arrived == null && folders.none { it.documentUri == dir.uri && it.id in result.replacedSeries }) checkSeriesThatStays(dir, moved, now)?.let { return problem("settings of another", it) }
            }
            if (ops.size == 1 && uniqueContents && rows.all { it.fingerprint != null } && ops[0].substringBefore(' ') in setOf("rename", "move")) {
                singleMoves++
                for (dir in now) for (file in dir.files) {
                    if (result.documents["${dir.uri}/${file.name}"]?.id != file.row) return problem("single move lost", "${dir.uri}/${file.name}")
                }
                val lostSeries = now.filter { it.row != null && it.uri != oldUris[it.row] && result.movedSeries[it.uri]?.id != it.row }
                if (lostSeries.isNotEmpty()) return problem("single move lost", "series ${lostSeries.first().uri}")
            }
            return null
        }

        private fun oldContent(row: Document) = contentOfRow.getValue(row.id)

        /** By name, the folder keeps its series: wrong if that one is elsewhere and this is another. */
        private fun checkSeriesThatStays(dir: Dir, moved: Set<Long>, now: List<Dir>): String? {
            val folder = folders.find { it.documentUri == dir.uri }?.takeIf { it.id !in moved } ?: return null
            if (rows.any { it.fingerprint == null }) return null
            // With a file of its own in its place, on disk it is a series that other files came to; with
            // only files never seen, one whose files were replaced.
            val hasItsOwn = dir.files.any { file -> rows.any { it.folderId == folder.id && oldContent(it) == file.content } }
            val onlyNew = dir.files.none { file -> rows.any { oldContent(it) == file.content } }
            val wrong = dir.row != null && !dir.continues(folder.id) && !hasItsOwn && !onlyNew && now.any { it.row == folder.id }
            return if (wrong) "${dir.uri} kept those of the series ${folder.id}, now somewhere else" else null
        }

        private val contentOfRow = Regex("=(c\\d+)#(\\d+)").findAll(before).associate { it.groupValues[2].toLong() to it.groupValues[1] }
    }

    /** Scenarios of one single move or rename, where nothing may be lost either. */
    private var singleMoves = 0

    private class Problem(val kind: String, val size: Int, val text: String)

    @Test
    fun `no generated change gives a file or a series to another`() {
        val problems = (0 until SCENARIOS).mapNotNull { Scenario(it).problem() }
        assertTrue("$singleMoves single moves", singleMoves > 500)
        // The smallest example of each kind says the most.
        val summary = problems.groupBy { it.kind }.values
            .joinToString("\n") { all -> "${all.size} x " + all.sortedBy { it.size }.take(EXAMPLES).joinToString("\n") { it.text } }
        assertTrue("${problems.size} of $SCENARIOS scenarios:\n$summary", problems.isEmpty())
    }

    private companion object {
        const val SCENARIOS = 30_000
        const val EXAMPLES = 2
    }
}
