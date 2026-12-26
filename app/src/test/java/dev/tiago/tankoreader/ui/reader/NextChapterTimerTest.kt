package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NextChapterTimerTest {

    private val onCard = MutableStateFlow(false)
    private val moving = MutableStateFlow(false)
    private val resumed = MutableStateFlow(true)
    private var opened = 0

    private fun TestScope.start() {
        backgroundScope.launch { openNextWhenSettledOnCard(onCard, moving, resumed) { opened++ } }
        runCurrent()
    }

    private fun TestScope.advance(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `staying on the card opens the next chapter after the delay`() = runTest {
        start()

        onCard.value = true
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS - 1)
        assertEquals(0, opened)

        advance(1)
        assertEquals(1, opened)
    }

    @Test
    fun `going back to the last page before the delay cancels the opening`() = runTest {
        start()

        onCard.value = true
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS / 2)
        onCard.value = false
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS * 2)

        assertEquals(0, opened)
    }

    @Test
    fun `a way back that starts before the delay and ends after it does not open the next chapter`() = runTest {
        start()
        onCard.value = true
        runCurrent()

        // Back edge tap at 800 ms: the card is still the settled page while the animation runs.
        advance(800)
        moving.value = true
        runCurrent()
        advance(200)
        assertEquals(0, opened)

        // The animation ends on the last page after the 900 ms.
        onCard.value = false
        moving.value = false
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS * 2)

        assertEquals(0, opened)
    }

    @Test
    fun `a movement that ends back on the card starts the wait again`() = runTest {
        start()
        onCard.value = true
        runCurrent()

        advance(800)
        moving.value = true
        runCurrent()
        advance(300)
        moving.value = false
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS - 1)
        assertEquals(0, opened)

        advance(1)
        assertEquals(1, opened)
    }

    @Test
    fun `arriving on the card does not count the time of the swipe`() = runTest {
        start()

        // The swipe settles on the card only when it stops moving.
        moving.value = true
        onCard.value = true
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS * 2)
        assertEquals(0, opened)

        moving.value = false
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS)
        assertEquals(1, opened)
    }

    @Test
    fun `coming back to the card starts the wait again`() = runTest {
        start()

        onCard.value = true
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS / 2)
        onCard.value = false
        runCurrent()
        onCard.value = true
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS - 1)
        assertEquals(0, opened)

        advance(1)
        assertEquals(1, opened)
    }

    @Test
    fun `leaving the app on the card opens nothing until the user comes back, and then once`() = runTest {
        start()
        onCard.value = true
        runCurrent()

        advance(NEXT_CHAPTER_DELAY_MS / 2)
        resumed.value = false
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS * 10)
        assertEquals(0, opened)

        resumed.value = true
        runCurrent()
        advance(NEXT_CHAPTER_DELAY_MS - 1)
        assertEquals(0, opened)
        advance(1)
        assertEquals(1, opened)
        advance(NEXT_CHAPTER_DELAY_MS * 10)
        assertEquals(1, opened)
    }
}
