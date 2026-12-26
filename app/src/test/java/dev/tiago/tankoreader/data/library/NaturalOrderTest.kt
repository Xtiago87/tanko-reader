package dev.tiago.tankoreader.data.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalOrderTest {

    private fun sorted(vararg names: String) = names.sortedWith(NaturalOrder.comparator)

    @Test
    fun `numbers compare by value, not by character`() {
        assertEquals(listOf("Cap 1", "Cap 2", "Cap 10", "Cap 100"), sorted("Cap 10", "Cap 100", "Cap 2", "Cap 1"))
    }

    @Test
    fun `leading zeros do not change the order`() {
        assertEquals(listOf("cap 01", "Cap 2", "cap 003", "Cap 10"), sorted("Cap 10", "cap 003", "Cap 2", "cap 01"))
    }

    @Test
    fun `case is ignored`() {
        assertEquals(listOf("alpha", "Beta", "gamma"), sorted("gamma", "Beta", "alpha"))
    }

    @Test
    fun `accents are ignored`() {
        assertEquals(listOf("Abismo", "Área 51", "Azul"), sorted("Azul", "Área 51", "Abismo"))
        assertEquals(NaturalOrder.sortKey("ÁREA"), NaturalOrder.sortKey("area"))
        assertEquals(NaturalOrder.sortKey("Ação"), NaturalOrder.sortKey("acao"))
    }

    @Test
    fun `decimal chapters fall between their neighbours`() {
        assertEquals(listOf("Cap 10", "Cap 10.5", "Cap 11"), sorted("Cap 11", "Cap 10.5", "Cap 10"))
    }

    @Test
    fun `several numbers in one name`() {
        assertEquals(
            listOf("Vol 1 Cap 2", "Vol 1 Cap 10", "Vol 2 Cap 1"),
            sorted("Vol 2 Cap 1", "Vol 1 Cap 10", "Vol 1 Cap 2"),
        )
    }

    @Test
    fun `numbers sort before letters and a prefix before longer names`() {
        assertEquals(listOf("1984", "Cap", "Cap 1", "Cap 1 extra"), sorted("Cap 1 extra", "Cap", "Cap 1", "1984"))
    }

    @Test
    fun `huge numbers keep their order`() {
        val a = "Cap 99999999999999999999"
        val b = "Cap 100000000000000000000"
        assertEquals(listOf(a, b), sorted(b, a))
    }

    @Test
    fun `equal keys still sort deterministically`() {
        assertEquals(NaturalOrder.sortKey("Cap 2"), NaturalOrder.sortKey("cap 02"))
        assertEquals(sorted("cap 02", "Cap 2"), sorted("Cap 2", "cap 02"))
    }

    @Test
    fun `stored sort key orders like the comparator`() {
        val names = listOf("Cap 10", "cap 9", "Épilogo", "extra", "Cap 9.5", "Volume 1")
        assertEquals(names.sortedWith(NaturalOrder.comparator), names.sortedBy { NaturalOrder.sortKey(it) })
        assertTrue(NaturalOrder.sortKey("cap 9") < NaturalOrder.sortKey("Cap 10"))
    }

    private val expectedChapters = listOf("Cap 1", "Cap 2", "Cap 10", "Cap 10.5", "Cap 11", "Cap 12")

    @Test
    fun `decimal chapter sorts after its integer without extension`() {
        assertEquals(expectedChapters, sorted("Cap 12", "Cap 10.5", "Cap 2", "Cap 11", "Cap 10", "Cap 1"))
    }

    @Test
    fun `decimal chapter sorts after its integer with pdf extension`() {
        val files = expectedChapters.map { "$it.pdf" }
        assertEquals(files, sorted("Cap 12.pdf", "Cap 10.5.pdf", "Cap 2.pdf", "Cap 11.pdf", "Cap 10.pdf", "Cap 1.pdf"))
        assertEquals(files, files.reversed().sortedBy { NaturalOrder.sortKey(it) })
    }

    @Test
    fun `extension is ignored whatever its case`() {
        assertEquals(NaturalOrder.sortKey("Cap 10"), NaturalOrder.sortKey("Cap 10.pdf"))
        assertEquals(NaturalOrder.sortKey("Cap 10.5"), NaturalOrder.sortKey("Cap 10.5.PDF"))
        assertEquals(listOf("Cap 10.PDF", "Cap 10.5.pdf"), sorted("Cap 10.5.pdf", "Cap 10.PDF"))
    }

    @Test
    fun `folder names keep their decimals`() {
        // Folders have no extension: the ".5" is part of the name and must not be dropped.
        assertEquals(listOf("Arco 1", "Arco 1.5", "Arco 2"), sorted("Arco 2", "Arco 1.5", "Arco 1"))
        assertTrue(NaturalOrder.sortKey("Vol 2") < NaturalOrder.sortKey("Vol 2.5"))
        assertTrue(NaturalOrder.sortKey("Vol 2.5") < NaturalOrder.sortKey("Vol 3"))
    }

    @Test
    fun `files and folders with the same name share the key`() {
        assertEquals(NaturalOrder.sortKey("Cap 10.5"), NaturalOrder.sortKey("Cap 10.5.pdf"))
    }

    @Test
    fun `comic extensions are ignored like pdf`() {
        for (extension in listOf("cbz", "cb7", "cbt", "CBZ")) {
            assertEquals(NaturalOrder.sortKey("Cap 10.5"), NaturalOrder.sortKey("Cap 10.5.$extension"))
        }
        assertEquals(listOf("Cap 10.cbz", "Cap 10.5.cb7", "Cap 11.pdf"), sorted("Cap 11.pdf", "Cap 10.5.cb7", "Cap 10.cbz"))
    }

    /** Decided in issue #59: what is attached to chapter 10 comes before the chapter between 10 and 11. */
    private val chaptersWithSuffixes = listOf("Cap 10", "Cap 10_extra", "Cap 10a", "Cap 10.5", "Cap 11")

    @Test
    fun `suffixes of a chapter come before its decimal`() {
        assertEquals(chaptersWithSuffixes, chaptersWithSuffixes.reversed().sortedWith(NaturalOrder.comparator))
        for (extension in listOf("pdf", "cbz", "CBR")) {
            val files = chaptersWithSuffixes.map { "$it.$extension" }
            assertEquals(files, files.reversed().sortedBy { NaturalOrder.sortKey(it) })
        }
    }

    @Test
    fun `suffixes in any script come before the decimal`() {
        assertEquals(listOf("第10話", "第10.5話", "第11話"), sorted("第11話", "第10.5話", "第10話"))
    }

    @Test
    fun `a dot that is not a decimal point keeps its place`() {
        assertEquals(listOf("Cap 10.extra", "Cap 10_extra", "Cap 10a"), sorted("Cap 10a", "Cap 10_extra", "Cap 10.extra"))
        assertEquals(listOf("Vol. 1", "Vol. 2", "Vol. 10"), sorted("Vol. 10", "Vol. 2", "Vol. 1"))
    }
}
