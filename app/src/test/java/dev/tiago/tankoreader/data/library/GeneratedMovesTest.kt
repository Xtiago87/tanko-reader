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
 * was moved, identical files of one series stand for each other (issue #66), and a new file in the
 * place of a deleted one is that one edited. In the place of one that is still somewhere, it is not.
 *
 * Every scenario is made from its number, so a failure repeats.
 */
class GeneratedMovesTest {

    /** A folder with files; [name] is the path from the root, with the group. */
    private class Dir(val root: Int, val name: String, val row: Long?, val copyOf: Long? = null, val files: MutableList<Item> = mutableListOf()) {
        val path get() = "root$root/$name"
        fun uriOf(file: Item) = "$path/${file.name}"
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
                val root = random.nextInt(roots)
                val name = listOf("d$index", "d$index", "d$index", "g0/d$index", "g0/d$index", "g0").random(random)
                    .takeIf { name -> dirs.none { it.root == root && it.name == name } } ?: "d$index"
                dirs += Dir(root, name, id++, files = files.mapTo(mutableListOf()) { (name, content) -> Item(name, content, time(), id++) })
            }
            folders = dirs.map { Folder(it.row!!, it.root.toLong(), null, it.uri, it.name, FolderKind.SERIES, it.name, 1) }
            // Now and then a file that nobody could read yet.
            val unread = random.nextInt(8) == 0
            rows = dirs.flatMap { dir ->
                dir.files.map {
                    Document(
                        it.row!!, dir.row!!, dir.uriOf(it), it.name, "application/pdf", it.name, size(it.content), it.modified,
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

        /** Files beside folders are the series "Avulsos" of that folder. */
        private val Dir.uri: String
            get() = if (dirs.any { it.root == root && it.name.startsWith("$name/") && it.files.isNotEmpty() }) LooseSeries.uri(path) else path

        /** Different contents may have the same size. */
        private fun size(content: String) = 100L + content.removePrefix("c").toInt() % 7

        private fun content() = if (uniqueContents || random.nextInt(3) > 0) "c${100 + next++}" else "c${random.nextInt(3)}"

        private fun freshName() = "x${next++}"

        /** A name that is free now, maybe one that another file or folder had before this scan. */
        private fun freeName(taken: Collection<String>, prefix: String) =
            (List(5) { "$prefix$it" } - taken.toSet()).randomOrNull(random)?.takeIf { random.nextBoolean() } ?: freshName()

        private fun Dir.freeName() = freeName(files.map { it.name }, "f")

        private fun replace(dir: Dir, to: Dir) {
            dirs[dirs.indexOf(dir)] = to
        }

        private fun Dir.at(root: Int, name: String) = Dir(root, name, row, copyOf, files)

        private fun freeDirName(root: Int): String {
            val taken = dirs.filter { it.root == root }.map { it.name }
            val group = if (random.nextInt(3) == 0) "g0/" else ""
            return group + freeName(taken.map { it.removePrefix(group) }, "d")
        }

        private fun someDirOrNew(): Dir =
            if (random.nextInt(4) > 0) dirs.random(random) else random.nextInt(roots).let { Dir(it, freeDirName(it), null) }.also { dirs += it }

        private fun operate() {
            val dir = dirs.filter { it.files.isNotEmpty() }.randomOrNull(random) ?: return
            val file = dir.files.random(random)
            fun log(what: String) { ops += what }
            when (random.nextInt(17)) {
                0, 1 -> {
                    val to = dir.freeName()
                    log("rename ${dir.uri}/${file.name} -> $to")
                    dir.files[dir.files.indexOf(file)] = file.named(to)
                }
                2, 3 -> {
                    val to = someDirOrNew()
                    if (to === dir) return
                    val moved = file.named(if (to.files.none { it.name == file.name }) file.name else to.freeName())
                    log("move ${dir.uri}/${file.name} -> ${to.uri}/${moved.name}")
                    dir.files -= file
                    to.files += moved
                }
                4 -> {
                    val to = someDirOrNew()
                    val copy = Item(to.freeName(), file.content, if (random.nextBoolean()) file.modified else time(), null, file.origin)
                    log("copy ${dir.uri}/${file.name} -> ${to.uri}/${copy.name}")
                    to.files += copy
                }
                5 -> {
                    log("delete ${dir.uri}/${file.name}")
                    dir.files -= file
                }
                6 -> {
                    val added = Item(dir.freeName(), content(), time(), null)
                    log("add ${dir.uri}/${added.name}=${added.content}")
                    dir.files += added
                }
                7 -> {
                    val other = dirs.filter { it.files.isNotEmpty() }.random(random)
                    val target = other.files.random(random)
                    if (target === file) return
                    log("swap ${dir.uri}/${file.name} <-> ${other.uri}/${target.name}")
                    val (i, j) = dir.files.indexOf(file) to other.files.indexOf(target)
                    dir.files[i] = target.named(file.name)
                    other.files[j] = file.named(target.name)
                }
                8 -> {
                    val to = dir.at(dir.root, freeDirName(dir.root))
                    log("rename ${dir.uri} -> ${to.name}")
                    replace(dir, to)
                }
                9 -> {
                    val root = random.nextInt(roots)
                    val to = dir.at(root, freeDirName(root))
                    log("move ${dir.uri} -> ${to.uri}")
                    replace(dir, to)
                }
                10 -> {
                    val root = random.nextInt(roots)
                    val copy = Dir(root, freeDirName(root), null, dir.row ?: dir.copyOf)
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
                    if (other === dir) return
                    log("swap ${dir.uri} <-> ${other.uri}")
                    val (a, b) = dir.at(other.root, other.name) to other.at(dir.root, dir.name)
                    val (i, j) = dirs.indexOf(dir) to dirs.indexOf(other)
                    dirs[i] = a
                    dirs[j] = b
                }
                13 -> {
                    log("replace ${dir.uri}/${file.name} by a new version")
                    dir.files[dir.files.indexOf(file)] = Item(file.name, content(), time(), file.row, file.copyOf)
                }
                14 -> {
                    // A new first chapter, the others one number up.
                    log("insert ${dir.uri}/f0")
                    dir.files.replaceAll { if (it.name.startsWith("f")) it.named("f${it.name.drop(1).toInt() + 1}") else it }
                    dir.files += Item("f0", content(), time(), null)
                }
                15 -> {
                    // A new first folder, the others beside it one number up.
                    val group = dir.name.substringBeforeLast('/', "").let { if (it.isEmpty()) "d" else "$it/d" }
                    val names = Regex("${group}(\\d+)")
                    val shifted = dirs.filter { it.root == dir.root && names.matches(it.name) }
                    log("insert ${dir.root}/${group}0")
                    for (one in shifted) replace(one, one.at(one.root, group + (names.matchEntire(one.name)!!.groupValues[1].toInt() + 1)))
                    dirs += Dir(dir.root, "${group}0", null, files = MutableList(random.nextInt(1, 4)) { Item("f$it", content(), time(), null) })
                }
                16 -> {
                    val group = dir.name.substringBefore('/')
                    val name = freshName()
                    log("rename the group root${dir.root}/$group -> $name")
                    for (one in dirs.filter { it.root == dir.root && (it.name == group || it.name.startsWith("$group/")) }) {
                        replace(one, one.at(one.root, name + one.name.removePrefix(group)))
                    }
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
            if (path != LooseSeries.physicalUri(folder.documentUri)) return false
            if (rows.any { it.fingerprint == null }) return true
            val left = rows.filter { it.folderId == folder.id }.mapTo(mutableListOf()) { oldContent(it) }
            val shared = files.count { left.remove(it.content) }
            return shared * 2 > files.size && shared * 2 > oldSizes.getValue(folder.id)
        }

        /**
         * Issue #66: on disk, a file of this folder that has another name now. Nothing says otherwise when
         * no other folder lost or gained the content.
         */
        private fun isOnlyRenamed(content: String, row: Document, dir: Dir): Boolean {
            val place = LooseSeries.physicalUri(foldersById.getValue(row.folderId).documentUri)
            if (dir.path != place || oldContent(row) != content) return false
            val before = rows.filter { oldContent(it) == content }.groupingBy { LooseSeries.physicalUri(foldersById.getValue(it.folderId).documentUri) }.eachCount()
            val after = present.flatMap { one -> one.files.filter { it.content == content }.map { one.path } }.groupingBy { it }.eachCount()
            return before - place == after - place
        }

        /** What is wrong with what the matcher answered; null when nothing is. */
        fun problem(): Problem? {
            val now = present
            val found = now.map { dir ->
                FoundSeries(dir.root.toLong(), dir.uri, dir.files.map { FoundFile(dir.uriOf(it), ScanEntry(it.name, it.name, "application/pdf", size(it.content), it.modified)) })
            }
            val contents = now.flatMap { dir -> dir.files.map { dir.uriOf(it) to it.content } }.toMap()
            val matcher = RenameMatcher(found, folders, rows)
            val result = matcher.match(matcher.filesToRead().associate { it.documentUri to contents.getValue(it.documentUri) })
            fun problem(kind: String, detail: String) =
                Problem(kind, ops.size * 100 + rows.size + contents.size, "$kind: $detail\n  before: $before\n  ops:    $ops\n  after:  ${show()}")

            val usedTwice = result.documents.values.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
            if (usedTwice.isNotEmpty()) return problem("row used twice", "$usedTwice")
            if (result.movedSeries.values.distinctBy { it.id }.size != result.movedSeries.size) return problem("series used twice", "")
            val moved = result.movedSeries.values.map { it.id }.toSet()
            for (dir in now.filter { dir -> dir.files.all { isIntact(it, dir) } }) {
                val lost = dir.files.find { result.documents[dir.uriOf(it)]?.documentUri != dir.uriOf(it) }
                if (lost != null) return problem("intact file lost", dir.uriOf(lost))
                val folder = folders.find { it.documentUri == dir.uri } ?: continue
                if (folder.id in moved || folder.id in result.replacedSeries) return problem("intact series lost", dir.uri)
            }
            for (dir in now) {
                for (file in dir.files) {
                    val uri = dir.uriOf(file)
                    val row = result.documents[uri] ?: continue
                    val sameContent = oldContent(row) == file.content
                    // By name: the same content, or edited when what was there is nowhere else. While some file was never read, nobody knows.
                    val untouched = row.documentUri == uri && (sameContent || !isElsewhere(row, uri) || rows.any { it.fingerprint == null })
                    val right = file.continues(row.id) || isOnlyRenamed(file.content, row, dir) ||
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
            if (ops.size == 1 && uniqueContents && rows.all { it.fingerprint != null } && ops[0].substringBefore(' ') in setOf("rename", "move", "swap", "insert")) {
                singleMoves++
                for (dir in now) for (file in dir.files) {
                    if (result.documents[dir.uriOf(file)]?.id != file.row) return problem("single ${ops[0].substringBefore(' ')} lost", dir.uriOf(file))
                }
                val lostSeries = now.filter { it.row != null && it.path != LooseSeries.physicalUri(oldUris.getValue(it.row)) && result.movedSeries[it.uri]?.id != it.row }
                if (lostSeries.isNotEmpty()) return problem("single ${ops[0].substringBefore(' ')} lost", "series ${lostSeries.first().uri}")
            }
            return null
        }

        /** What had the [row] is at another name than [uri], with its content, which that name did not have before. */
        private fun isElsewhere(row: Document, uri: String) = present.any { dir ->
            dir.files.any { file ->
                val now = dir.uriOf(file)
                file.row == row.id && file.content == oldContent(row) && now != uri &&
                    rows.none { it.documentUri == now && oldContent(it) == file.content }
            }
        }

        /** The scan sees no change in it. A folder with only these got nothing, whatever left it. */
        private fun isIntact(file: Item, dir: Dir) =
            rows.any { it.documentUri == dir.uriOf(file) && oldContent(it) == file.content && it.lastModified == file.modified }

        private fun oldContent(row: Document) = contentOfRow.getValue(row.id)

        /** By name, the folder keeps its series: wrong if that one is elsewhere and this is another. */
        private fun checkSeriesThatStays(dir: Dir, moved: Set<Long>, now: List<Dir>): String? {
            val folder = folders.find { it.documentUri == dir.uri }?.takeIf { it.id !in moved } ?: return null
            if (rows.any { it.fingerprint == null }) return null
            // With a file of its own in its place, on disk it is a series that other files came to; with
            // nothing of it elsewhere, one whose files were replaced.
            val hasItsOwn = dir.files.any { file ->
                rows.any { it.folderId == folder.id && (oldContent(it) == file.content || (it.documentUri == dir.uriOf(file) && !isElsewhere(it, it.documentUri))) }
            }
            val isElsewhere = rows.any { it.folderId == folder.id && isElsewhere(it, it.documentUri) }
            val wrong = dir.row != folder.id && !dir.continues(folder.id) && !hasItsOwn && isElsewhere && now.any { it.row == folder.id }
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
        const val EXAMPLES = 4
    }
}
