package dev.tiago.tankoreader.ui.reader

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Taps during a real page-turn animation (visual QA of PR #39): the whole paged reader, with its
 * HorizontalPager animating, not a page on its own. Every edge tap turns one page and a tap in the
 * middle opens the controls, also in the first part of the animation.
 */
@RunWith(AndroidJUnit4::class)
class ReaderPagingInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var settledPage = 0
    private var controlsVisible = false

    private fun setReader(rtl: Boolean = false) {
        val state = ReaderUiState.Ready(
            document = ReaderDocument(
                documentId = 1,
                uri = "content://test/cap.pdf",
                seriesFolderId = 1,
                seriesName = "Kaiju",
                chapterTitle = "Cap 01",
                fileName = "cap 01.pdf",
                folderPath = "Mangá/Kaiju",
                sizeBytes = 1,
                startPage = 0,
                next = null,
                previous = null,
            ),
            pageCount = 30,
            currentPage = 0,
            settings = ReadingSettings(direction = if (rtl) ReadingDirection.RTL else ReadingDirection.LTR),
            lockOrientation = false,
        )
        composeRule.setContent {
            TankoReaderTheme {
                ReaderTheme {
                    ReaderReadyContent(
                        state = state,
                        pages = emptyMap(),
                        failed = emptySet(),
                        overlay = null,
                        sizes = emptyMap(),
                        savedTransform = { null },
                        callbacks = ReaderCallbacks(onPageChanged = { settledPage = it }),
                        modifier = Modifier.testTag("reader"),
                        onControlsVisibleChanged = { controlsVisible = it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** Taps at [x] (fraction of the width) every [intervalMs], on the real clock of the animations. */
    private fun tapInARow(x: Float, times: Int, intervalMs: Long) {
        composeRule.mainClock.autoAdvance = false
        repeat(times) {
            composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(x, 0.5f)) }
            composeRule.mainClock.advanceTimeBy(intervalMs)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun sixEdgeTapsEvery350msTurnSixPages() {
        setReader()

        tapInARow(x = 0.9f, times = 6, intervalMs = 350)

        assertEquals(6, settledPage)
    }

    @Test
    fun sixEdgeTapsEvery100msTurnSixPages() {
        setReader()

        tapInARow(x = 0.9f, times = 6, intervalMs = 100)

        assertEquals(6, settledPage)
    }

    @Test
    fun aDoubleTapOnTheEdgeTurnsTwoPages() {
        setReader()

        composeRule.onNodeWithTag("reader").performTouchInput { doubleClick(percentOffset(0.9f, 0.5f)) }
        composeRule.waitForIdle()

        assertEquals(2, settledPage)
    }

    @Test
    fun inRtlTheLeftEdgeTurnsPagesForwardDuringTheAnimation() {
        setReader(rtl = true)

        tapInARow(x = 0.1f, times = 4, intervalMs = 200)

        assertEquals(4, settledPage)
    }

    @Test
    fun aTapInTheMiddleDuringTheAnimationOpensTheControls() {
        setReader()

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.5f, 0.5f)) }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertEquals(1, settledPage)
        assertTrue(controlsVisible)
    }
}
