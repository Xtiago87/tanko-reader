package dev.tiago.tankoreader.ui.reader

import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.swipeLeft
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.render.PixelSize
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
    private var pages by mutableStateOf<Map<Int, PageImage>>(emptyMap())
    private val settledTransforms = mutableListOf<Pair<Int, PageTransform>>()
    private val targets = mutableListOf<Int>()
    private val opened = mutableListOf<Long>()

    private fun setReader(rtl: Boolean = false, vertical: Boolean = false, fit: FitMode = FitMode.PAGE, next: ChapterRef? = null, pageCount: Int = 30) {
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
                next = next,
                previous = null,
            ),
            pageCount = pageCount,
            currentPage = 0,
            settings = ReadingSettings(
                direction = if (rtl) ReadingDirection.RTL else ReadingDirection.LTR,
                mode = if (vertical) ReadingMode.VERTICAL else ReadingMode.PAGED,
                fit = fit,
            ),
            lockOrientation = false,
        )
        composeRule.setContent {
            TankoReaderTheme {
                ReaderTheme {
                    ReaderReadyContent(
                        state = state,
                        pages = pages,
                        failed = emptySet(),
                        overlay = null,
                        sizes = emptyMap(),
                        savedTransform = { null },
                        callbacks = ReaderCallbacks(
                            onPageChanged = { settledPage = it },
                            onTargetPage = { targets += it },
                            onTransformSettled = { page, transform -> settledTransforms += page to transform },
                            onOpenChapter = { opened += it },
                        ),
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
    fun tenQuickEdgeTapsPreloadWhereTheAnimationGoesBeforeItSettles() {
        setReader()

        composeRule.mainClock.autoAdvance = false
        repeat(10) {
            composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
            composeRule.mainClock.advanceTimeBy(100)
        }

        // Still animating: the reader has not settled, but the loader already centers on page 10.
        assertEquals(0, settledPage)
        assertEquals(10, targets.last())
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(10, settledPage)
    }

    @Test
    fun aPageNotRenderedYetShowsTheLoadingPlaceholderNotBlack() {
        setReader()

        // The pager also composes the next page (beyondViewportPageCount): the one on screen is the first.
        composeRule.onAllNodesWithContentDescription("Carregando página").onFirst().assertIsDisplayed()
    }

    @Test
    fun anEdgeTouchCancelledByTheSystemBackGestureTurnsNoPage() {
        setReader()

        // The system takes the touch for its back gesture: the app gets the down, maybe a small
        // move, then a cancel (no lift).
        composeRule.onNodeWithTag("reader").performTouchInput {
            down(percentOffset(0.98f, 0.5f))
            moveBy(Offset(-4f, 0f))
            cancel()
        }
        composeRule.waitForIdle()

        assertEquals(0, settledPage)
        assertEquals(listOf(0), targets.distinct())
    }

    @Test
    fun inRtlALeftEdgeTouchCancelledByTheSystemTurnsNoPage() {
        setReader(rtl = true)

        composeRule.onNodeWithTag("reader").performTouchInput {
            down(percentOffset(0.02f, 0.3f))
            cancel()
        }
        composeRule.waitForIdle()

        assertEquals(0, settledPage)
        assertEquals(listOf(0), targets.distinct())
    }

    @Test
    fun aCancelledDragDuringAPageTurnAnimationTurnsNoExtraPage() {
        setReader()

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        composeRule.mainClock.advanceTimeBy(100)
        // Mid-animation the layer owns swipes: a drag from the edge that the system then takes back.
        composeRule.onNodeWithTag("reader").performTouchInput {
            down(percentOffset(0.98f, 0.5f))
            repeat(5) { moveBy(Offset(-40f, 0f)) }
            cancel()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertEquals(1, settledPage)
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

    @Test
    fun aSwipeStillTurnsThePageAndASecondSwipeDuringItsSettleTurnsAnother() {
        setReader()

        // From 90% of the width, as a finger does: a swipe from the very edge pixel is the system's
        // back gesture (gesture navigation) and turns no page.
        val swipe: TouchInjectionScope.() -> Unit = { swipeLeft(startX = width * 0.9f, endX = width * 0.1f) }
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("reader").performTouchInput(swipe)
        composeRule.mainClock.advanceTimeBy(80)
        composeRule.onNodeWithTag("reader").performTouchInput(swipe)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertEquals(2, settledPage)
    }

    @Test
    fun inVerticalModeQuickEdgeTapsAddUp() {
        setReader(vertical = true)
        val size = composeRule.onNodeWithTag("reader").fetchSemanticsNode().size

        tapInARow(x = 0.9f, times = 3, intervalMs = 100)

        // Each tap scrolls 85% of the screen; pages are laid out at the fallback A-series height
        // (no page rendered). The current page is the one crossing the middle of the screen.
        val pageHeight = (size.width * 1.414f).toInt()
        val scrolled = 3 * size.height * 0.85f
        assertEquals(((scrolled + size.height / 2f) / pageHeight).toInt(), settledPage)
    }

    @Test
    fun aDragThatPansAWidePageInHeightFitDoesNotTurnAnotherPage() {
        setReader(fit = FitMode.HEIGHT)
        // "Altura": every page twice as wide as the screen, opening at its left edge (LTR).
        val size = composeRule.onNodeWithTag("reader").fetchSemanticsNode().size
        val layout = PixelSize(size.width * 2, size.height)
        val bitmap = createBitmap(layout.width / 4, layout.height / 4).apply { eraseColor(Color.WHITE) }
        pages = (0 until 30).associateWith { PageImage(bitmap, layout) }
        composeRule.waitForIdle()

        composeRule.mainClock.autoAdvance = false
        // Turn to page 1 with an edge tap; touch the middle of the incoming page before the
        // animation ends, hold until it stops, then drag left: there is page left to the right.
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithTag("reader").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.onNodeWithTag("reader").performTouchInput {
            repeat(10) {
                moveBy(Offset(-30f, 0f))
                advanceEventTime(16)
            }
            up()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // The drag moved the image of page 1 and did not turn another page.
        assertEquals(1, settledPage)
        val (page, transform) = settledTransforms.last()
        assertEquals(1, page)
        assertTrue("page 1 was panned: $transform", transform.centerX > PageTransform.initial(layout, PixelSize(size.width, size.height), rtl = false).centerX)
    }

    @Test
    fun inVerticalModeZoomedTheEndOfTheChapterShowsTheNextCardBeforeOpeningIt() {
        // Issue #43, bug 2: zoomed in (double tap, 2.5x), the end of the chapter stayed black and the
        // next chapter opened without the "Próximo" card ever showing.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        val reader = composeRule.onNodeWithTag("reader")
        reader.performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()

        // Zoomed pans down to the very end of the strip, frame by frame like a finger (the reader
        // sees the strip moving), until the card counts as reached (its text is composed). No drag
        // after that: at 1x, pulling past the end runs the system stretch effect, which never idles.
        for (swipe in 0 until 60) {
            if (composeRule.onAllNodesWithText("Próximo: cap. 02").fetchSemanticsNodes().isNotEmpty()) break
            reader.performTouchInput { down(percentOffset(0.5f, 0.8f)) }
            repeat(6) {
                reader.performTouchInput { moveBy(Offset(0f, -height * 0.1f)) }
                composeRule.mainClock.advanceTimeByFrame()
            }
            reader.performTouchInput { up() }
            composeRule.waitForIdle()
        }
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()

        assertEquals(listOf(2L), opened)
        val screen = reader.fetchSemanticsNode().boundsInRoot
        // Clipped to the screen: an empty rectangle is a text that is not on screen at all.
        val card = composeRule.onNodeWithText("Próximo: cap. 02").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "the card's text is on screen, whole: $card in $screen",
            card.width > 0f && card.height > 0f && screen.contains(card.topLeft) && card.bottom <= screen.bottom && card.right <= screen.right,
        )
    }

    /**
     * Zoomed (double tap in the middle, 2.5x), finger drags up the strip by the whole height of its
     * [pageCount] pages (width × 1.414: the A-series fallback, also the size of [whitePages]) at 2.5x,
     * plus [past] screens: 0.2 goes just past the end of the list and moves the zoomed layer only part
     * of the way down; a negative [past] stops before the end, with the card on part of the screen.
     *
     * At 2.5x the screen shows the middle 40% of the list rows, so the card comes on screen 1.75
     * screens of finger before the list end. Drags of 60% of the screen stop short of that (a strip
     * stopped with the card on screen does not stay there); then one last drag, in [movesPerDrag]
     * frames and past the top of the screen if need be, goes the rest of the way, holds the finger
     * still for [holdMs] and lifts it. Nothing touches the screen afterwards.
     */
    private fun zoomedDragsToTheEndOfTheList(pageCount: Int, movesPerDrag: Int, holdMs: Long, past: Float = 0.2f) {
        val reader = composeRule.onNodeWithTag("reader")
        reader.performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        val size = reader.fetchSemanticsNode().size
        val pageHeight = (size.width * 1.414f).toInt()
        val total = pageCount * pageHeight * 2.5f + size.height * past
        var left = pageCount * pageHeight * 2.5f - size.height * 2.05f
        fun drag(distance: Float, hold: Long) {
            reader.performTouchInput { down(percentOffset(0.5f, 0.95f)) }
            repeat(movesPerDrag) {
                reader.performTouchInput { moveBy(Offset(0f, -distance / movesPerDrag)) }
                composeRule.mainClock.advanceTimeByFrame()
            }
            composeRule.mainClock.advanceTimeBy(hold)
            reader.performTouchInput { up() }
            composeRule.waitForIdle()
        }
        while (left > 0f) {
            val step = minOf(left, size.height * 0.6f)
            left -= step
            drag(step, hold = 0)
        }
        drag(total - (pageCount * pageHeight * 2.5f - size.height * 2.05f), holdMs)
    }

    /** The "Próximo" card's text is on screen, whole (bounds are clipped: off screen is an empty rectangle). */
    private fun assertTheNextCardIsOnScreen() {
        val screen = composeRule.onNodeWithTag("reader").fetchSemanticsNode().boundsInRoot
        val texts = composeRule.onAllNodesWithText("Próximo: cap. 02").fetchSemanticsNodes()
        assertTrue("the card's text is composed", texts.isNotEmpty())
        val card = texts.first().boundsInRoot
        assertTrue(
            "the card's text is on screen, whole: $card in $screen",
            card.width > 0f && card.height > 0f && screen.contains(card.topLeft) && card.bottom <= screen.bottom && card.right <= screen.right,
        )
    }

    @Test
    fun inVerticalModeZoomedASlowDragToTheEndShowsTheNextCardOnceTheFingerLifts() {
        // Visual QA of PR #44: zoomed, a slow drag that stops at the end of the list (finger still
        // 0.6 s, then lifted) left the screen black, with no card, until more drags.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        zoomedDragsToTheEndOfTheList(pageCount = 3, movesPerDrag = 12, holdMs = 600)

        // Like at 1x: the card shows within a moment of the list stopping, before the next chapter opens.
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertTheNextCardIsOnScreen()
        assertEquals(emptyList<Long>(), opened)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals(listOf(2L), opened)
    }

    @Test
    fun inVerticalModeZoomedQuickSwipesToTheEndShowTheNextCardWhenTheStripStops() {
        // Visual QA of PR #44: zoomed, quick swipes (flings) to the end and then nothing: black for
        // 13 s on the tablet, until one more swipe.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        zoomedDragsToTheEndOfTheList(pageCount = 3, movesPerDrag = 3, holdMs = 0)

        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertTheNextCardIsOnScreen()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals(listOf(2L), opened)
    }

    /** Pages rendered white, laid out like the fallback (width × 1.414), so black on screen is the card. */
    private fun whitePages(pageCount: Int) {
        val size = composeRule.onNodeWithTag("reader").fetchSemanticsNode().size
        val layout = PixelSize(size.width, (size.width * 1.414f).toInt())
        val bitmap = createBitmap(layout.width / 4, layout.height / 4).apply { eraseColor(Color.WHITE) }
        pages = (0 until pageCount).associateWith { PageImage(bitmap, layout) }
        composeRule.waitForIdle()
    }

    /** Rows of the reader, down its middle column, that are black (the card with its text not shown). */
    private fun blackRows(): Int {
        val image = composeRule.onNodeWithTag("reader").captureToImage().toPixelMap()
        val x = image.width / 2
        return (0 until image.height).count { y -> image[x, y].let { it.red + it.green + it.blue < 0.3f } }
    }

    @Test
    fun inVerticalModeZoomedAStripStoppedMostlyOnTheCardGoesToTheCard() {
        // Visual QA of PR #44: zoomed, drags that stop before the end of the list with the card on
        // most of the screen (at 2.5x, the card fills it well before the list end) left it black.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        whitePages(3)
        // At 2.5x the screen shows the middle 40% of the list rows: 1.05 screens before the end the
        // card fills 70% of the screen.
        zoomedDragsToTheEndOfTheList(pageCount = 3, movesPerDrag = 12, holdMs = 600, past = -1.05f)

        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertTheNextCardIsOnScreen()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals(listOf(2L), opened)
    }

    @Test
    fun inVerticalModeZoomedAStripStoppedJustPastTheLastPageLeavesNoBlackOnScreen() {
        // The card on a fifth of the zoomed screen: the user is still at the bottom of the last page,
        // so the strip goes back to it (zoom kept) instead of leaving black under it or opening the next chapter.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        whitePages(3)
        zoomedDragsToTheEndOfTheList(pageCount = 3, movesPerDrag = 12, holdMs = 600, past = -1.55f)

        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals("black rows on screen", 0, blackRows())
        assertEquals(emptyList<Long>(), opened)
    }

    /** One white page as tall as [heightOfScreen] screens, so black on screen is the card. */
    private fun oneShortWhitePage(heightOfScreen: Float) {
        val size = composeRule.onNodeWithTag("reader").fetchSemanticsNode().size
        val layout = PixelSize(size.width, (size.height * heightOfScreen).toInt())
        val bitmap = createBitmap(layout.width / 4, layout.height / 4).apply { eraseColor(Color.WHITE) }
        pages = mapOf(0 to PageImage(bitmap, layout))
        composeRule.waitForIdle()
    }

    @Test
    fun inAOnePageChapterZoomedTheStripStoppedWithTheCardOnScreenKeepsTheZoomAndLeavesNoBlack() {
        // Codex review of PR #44: a page of 60% of the screen, zoomed 2.5x in the middle (rows 30% to
        // 70% on screen), scrolled a little: the card fills 40% of the screen, more than the list can
        // scroll back (it is almost at its top), so a quarter of the screen stayed black.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 1)
        oneShortWhitePage(0.6f)
        val reader = composeRule.onNodeWithTag("reader")
        reader.performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        reader.performTouchInput { down(percentOffset(0.5f, 0.6f)) }
        repeat(6) {
            reader.performTouchInput { moveBy(Offset(0f, -height * 0.025f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        reader.performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        // At 1x the card would fill the bottom 40% of the screen: no black also means the zoom is kept.
        assertEquals("black rows on screen", 0, blackRows())
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun inAOnePageChapterADoubleTapNearTheBottomZoomsWithoutOpeningTheNextChapter() {
        // Zooming in at the bottom of a short page (45% of the screen, double tap just above the card)
        // puts the card on 53% of the screen: that is not the user going past the end of the
        // chapter, so the zoom stays, the strip goes back to the page and nothing opens.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 1)
        oneShortWhitePage(0.45f)
        composeRule.onNodeWithTag("reader").performTouchInput { doubleClick(percentOffset(0.5f, 0.44f)) }
        composeRule.waitForIdle()

        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals("black rows on screen", 0, blackRows())
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun inAOnePageChapterADoubleTapAfterAnEarlierScrollAt1xKeepsTheZoomAndOpensNothing() {
        // Codex review of PR #44: a scroll at 1x that had already stopped still counted as the user
        // moving the strip, so the double tap that put the card on 53.5% of the screen went to it.
        // Page of 60% of the screen, scrolled by 15% at 1x, double tap at 44% (over the page).
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 1)
        oneShortWhitePage(0.6f)
        val reader = composeRule.onNodeWithTag("reader")
        // Slow, then held still: the list stops where the finger left it (no fling).
        reader.performTouchInput { down(percentOffset(0.5f, 0.8f)) }
        repeat(10) {
            reader.performTouchInput { moveBy(Offset(0f, -height * 0.015f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.mainClock.advanceTimeBy(300)
        reader.performTouchInput { up() }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        reader.performTouchInput { doubleClick(percentOffset(0.5f, 0.44f)) }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        // At 1x the card would fill the bottom of the screen: no black also means the zoom is kept.
        assertEquals("black rows on screen", 0, blackRows())
        assertEquals(emptyList<Long>(), opened)
    }
}

