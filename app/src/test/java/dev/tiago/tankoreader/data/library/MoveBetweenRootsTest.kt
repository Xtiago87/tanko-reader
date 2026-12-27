package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Issue #83: a move is only a move when a single place, in all the roots read together, could be the new one. */
class MoveBetweenRootsTest {

    private data class Place(val root: Long, val folder: String)

    private val chapters = mapOf("1.pdf" to "one", "2.pdf" to "second", "3.pdf" to "another")

    /** Every root also has a series of its own, unless it is [emptied]. */
    private fun others(roots: Int, emptied: Long? = null) =
        (1L..roots).filter { it != emptied }.associate { Place(it, "own$it") to mapOf("own.pdf" to "own of root number $it".padEnd(40 + it.toInt())) }

    private fun match(before: Map<Place, Map<String, String>>, after: Map<Place, Map<String, String>>): Continuations {
        val folders = before.keys.mapIndexed { i, place ->
            Folder(i + 1L, place.root, null, uri(place), place.folder, FolderKind.SERIES, place.folder, 1)
        }
        var id = 100L
        val documents = before.entries.flatMapIndexed { i, (place, files) ->
            files.map { (name, content) ->
                Document(id++, i + 1L, "${uri(place)}/$name", name, "application/pdf", name, content.length.toLong(), 1, fingerprint = content)
            }
        }
        val found = after.map { (place, files) ->
            FoundSeries(
                place.root, uri(place),
                files.map { (name, content) -> FoundFile("${uri(place)}/$name", ScanEntry(name, name, "application/pdf", content.length.toLong(), 1)) },
            )
        }
        val contents = after.flatMap { (place, files) -> files.map { "${uri(place)}/${it.key}" to it.value } }.toMap()
        val matcher = RenameMatcher(found, folders, documents)
        return matcher.match(matcher.filesToRead().associate { it.documentUri to contents.getValue(it.documentUri) })
    }

    private fun uri(place: Place) = "root${place.root}/${place.folder}"

    private fun Continuations.moved() = documents.filter { (uri, row) -> uri != row.documentUri }.keys

    private fun forEachPair(check: (roots: Int, a: Long, b: Long) -> Unit) {
        for (roots in 2..3) for (a in 1L..roots) for (b in 1L..roots) check(roots, a, b)
    }

    @Test
    fun `series moved to any root goes on, also when its old root is left empty`() = forEachPair { roots, from, to ->
        for (emptied in listOf(null, from)) {
            val others = others(roots, emptied)
            val result = match(others + (Place(from, "S") to chapters), others + (Place(to, "T") to chapters))

            assertEquals("$roots roots, $from to $to", setOf("root$to/T"), result.movedSeries.keys)
            assertEquals(3, result.moved().size)
        }
    }

    @Test
    fun `series copied and moved goes on nowhere`() = forEachPair { roots, copy, move ->
        val others = others(roots)
        val result = match(others + (Place(1, "S") to chapters), others + (Place(copy, "Copy") to chapters) + (Place(move, "Moved") to chapters))

        assertEquals("$roots roots, copy in $copy, moved to $move", emptySet<String>(), result.movedSeries.keys)
        assertEquals(emptySet<String>(), result.moved())
    }

    @Test
    fun `file moved to a series of any root goes on`() = forEachPair { roots, from, to ->
        val others = others(roots)
        val result = match(others.with(from, "x.pdf"), others.with(to, "y.pdf"))

        assertEquals("$roots roots, $from to $to", setOf("root$to/own$to/y.pdf"), result.moved())
        assertEquals(emptySet<String>(), result.movedSeries.keys)
    }

    /** Also when the copy is in the folder the file left (#66 would call it renamed). */
    @Test
    fun `file copied and moved goes on nowhere`() = forEachPair { roots, copy, move ->
        if (copy == move) return@forEachPair
        val others = others(roots)
        val result = match(others.with(1, "x.pdf"), others.with(copy, "copy.pdf").with(move, "moved.pdf"))

        assertEquals("$roots roots, copy in $copy, moved to $move", emptySet<String>(), result.moved())
    }

    @Test
    fun `identical files renamed each in its own folder go on`() {
        val others = others(2)
        val result = match(others.with(1, "a.pdf").with(2, "a.pdf"), others.with(1, "b.pdf").with(2, "b.pdf"))

        assertEquals("root1/own1/a.pdf", result.documents["root1/own1/b.pdf"]?.documentUri)
        assertEquals("root2/own2/a.pdf", result.documents["root2/own2/b.pdf"]?.documentUri)
    }

    private fun Map<Place, Map<String, String>>.with(root: Long, name: String) =
        mapValues { (place, files) -> if (place.root == root) files + (name to "the file") else files }
}
