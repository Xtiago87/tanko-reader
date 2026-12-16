package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NextChapterTimerTest {

    @Test
    fun `staying on the card opens the next chapter after the delay`() = runTest {
        val onCard = MutableStateFlow(false)
        var opened = 0
        backgroundScope.launch { openNextWhenSettledOnCard(onCard) { opened++ } }
        runCurrent()

        onCard.value = true
        runCurrent()
        advanceTimeBy(NEXT_CHAPTER_DELAY_MS - 1)
        runCurrent()
        assertEquals(0, opened)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, opened)
    }

    @Test
    fun `going back to the last page before the delay cancels the opening`() = runTest {
        val onCard = MutableStateFlow(false)
        var opened = 0
        backgroundScope.launch { openNextWhenSettledOnCard(onCard) { opened++ } }
        runCurrent()

        onCard.value = true
        runCurrent()
        advanceTimeBy(NEXT_CHAPTER_DELAY_MS / 2)
        onCard.value = false
        runCurrent()
        advanceTimeBy(NEXT_CHAPTER_DELAY_MS * 2)
        runCurrent()

        assertEquals(0, opened)
    }

    @Test
    fun `coming back to the card starts the wait again`() = runTest {
        val onCard = MutableStateFlow(false)
        var opened = 0
        backgroundScope.launch { openNextWhenSettledOnCard(onCard) { opened++ } }
        runCurrent()

        onCard.value = true
        runCurrent()
        advanceTimeBy(NEXT_CHAPTER_DELAY_MS / 2)
        onCard.value = false
        runCurrent()
        onCard.value = true
        runCurrent()
        advanceTimeBy(NEXT_CHAPTER_DELAY_MS - 1)
        runCurrent()
        assertEquals(0, opened)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, opened)
    }
}
