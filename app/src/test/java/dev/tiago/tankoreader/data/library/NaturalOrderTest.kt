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
}
