package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HeldWhileTest {

    @Test
    fun `values wait while held and only the latest passes`() = runTest {
        val values = MutableStateFlow("a")
        val hold = MutableStateFlow(false)
        val seen = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { values.heldWhile(hold, canWait = { it != "gone" }).collect { seen += it } }

        values.value = "b"
        hold.value = true
        values.value = "c"
        values.value = "d"
        assertEquals(listOf("a", "b"), seen)

        hold.value = false
        hold.value = true
        hold.value = false
        assertEquals(listOf("a", "b", "d"), seen)
    }

    @Test
    fun `a value that cannot wait passes while held`() = runTest {
        val values = MutableStateFlow("a")
        val seen = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            values.heldWhile(MutableStateFlow(true), canWait = { it != "gone" }).collect { seen += it }
        }

        values.value = "gone"
        values.value = "b"

        assertEquals(listOf("gone"), seen)
    }
}
