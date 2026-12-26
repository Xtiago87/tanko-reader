package dev.tiago.tankoreader.ui.reader

import android.graphics.Color
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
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
import kotlin.math.abs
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

    private fun setReader(
        rtl: Boolean = false,
        vertical: Boolean = false,
        fit: FitMode = FitMode.PAGE,
        next: ChapterRef? = null,
        pageCount: Int = 30,
        layout: LayoutDirection = LayoutDirection.Ltr,
        /** False for a fling into the end of the list: the system stretch effect never idles in a test. */
        overscroll: Boolean = true,
    ) {
        val state = ReaderUiState.Ready(
            document = ReaderDocument(
                documentId = 1,
                uri = "content://test/cap.pdf",
                seriesFolderId = 1,
                seriesName = "Lâmina do Vento",
                chapterTitle = "Cap 01",
                fileName = "cap 01.pdf",
                folderPath = "Mangá/Lâmina do Vento",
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
            CompositionLocalProvider(
                LocalLayoutDirection provides layout,
                LocalOverscrollFactory provides if (overscroll) LocalOverscrollFactory.current else null,
            ) { TankoReaderTheme {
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
            } }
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

    // Issue #48: the swipe follows the reading direction in any app language (layout × reading).

    private fun swipeForward(rtl: Boolean, layout: LayoutDirection) {
        setReader(rtl = rtl, layout = layout)
        composeRule.onNodeWithTag("reader").performTouchInput {
            // RTL reading advances with the finger going right; LTR with the finger going left.
            if (rtl) swipeRight(startX = width * 0.1f, endX = width * 0.9f) else swipeLeft(startX = width * 0.9f, endX = width * 0.1f)
        }
        composeRule.waitForIdle()
        assertEquals("layout $layout, rtl reading $rtl", 1, settledPage)
    }

    @Test
    fun aSwipeAdvancesInLtrReadingWithAnLtrLayout() = swipeForward(rtl = false, layout = LayoutDirection.Ltr)

    @Test
    fun aSwipeAdvancesInRtlReadingWithAnLtrLayout() = swipeForward(rtl = true, layout = LayoutDirection.Ltr)

    @Test
    fun aSwipeAdvancesInLtrReadingWithAnRtlLayout() = swipeForward(rtl = false, layout = LayoutDirection.Rtl)

    @Test
    fun aSwipeAdvancesInRtlReadingWithAnRtlLayout() = swipeForward(rtl = true, layout = LayoutDirection.Rtl)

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

    /** Pages rendered white, laid out like the fallback (width × 1.414), so black on screen is the card or past the pages. */
    private fun whitePages(pageCount: Int) {
        val size = composeRule.onNodeWithTag("reader").fetchSemanticsNode().size
        val layout = PixelSize(size.width, (size.width * 1.414f).toInt())
        val bitmap = createBitmap(layout.width / 4, layout.height / 4).apply { eraseColor(Color.WHITE) }
        pages = (0 until pageCount).associateWith { PageImage(bitmap, layout) }
        composeRule.waitForIdle()
    }

    /** Rows of the reader, down its middle column, that are black (the card, or nothing past the pages). */
    private fun blackRows(): Int {
        val image = composeRule.onNodeWithTag("reader").captureToImage().toPixelMap()
        val x = image.width / 2
        return (0 until image.height).count { y -> image[x, y].let { it.red + it.green + it.blue < 0.3f } }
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

    private fun theNextCardIsComposed() = composeRule.onAllNodesWithText("Próximo: cap. 02").fetchSemanticsNodes().isNotEmpty()

    /**
     * Zoomed (double tap in the middle, 2.5x), finger drags up the strip by the whole height of its
     * [pageCount] pages (width × 1.414, see [whitePages]) at 2.5x plus a fifth of a screen: past the
     * end of the pages. Each drag moves at most 60% of the screen in [movesPerDrag] frames, holds the
     * finger still for [holdMs] and lifts it. Nothing touches the screen afterwards.
     */
    private fun zoomedDragsToTheEnd(pageCount: Int, movesPerDrag: Int, holdMs: Long) {
        val reader = composeRule.onNodeWithTag("reader")
        reader.performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        val size = reader.fetchSemanticsNode().size
        var left = pageCount * (size.width * 1.414f).toInt() * 2.5f + size.height * 0.2f
        while (left > 0f) {
            val drag = minOf(left, size.height * 0.6f)
            left -= drag
            reader.performTouchInput { down(percentOffset(0.5f, 0.8f)) }
            repeat(movesPerDrag) {
                reader.performTouchInput { moveBy(Offset(0f, -drag / movesPerDrag)) }
                composeRule.mainClock.advanceTimeByFrame()
            }
            composeRule.mainClock.advanceTimeBy(holdMs)
            reader.performTouchInput { up() }
            composeRule.waitForIdle()
        }
    }

    /** The card fills the screen (the end of the list): its texts are in the middle of the screen. */
    private fun theNextCardFillsTheScreen(): Boolean {
        if (!theNextCardIsComposed()) return false
        val screen = composeRule.onNodeWithTag("reader").fetchSemanticsNode().boundsInRoot
        return abs(cardTexts().center.y - screen.center.y) < 2f
    }

    /** Bounds of the card's two lines (next chapter and series name), clipped to the screen. */
    private fun cardTexts(): Rect {
        val next = composeRule.onAllNodesWithText("Próximo: cap. 02").fetchSemanticsNodes()
        assertTrue("the card's text is composed", next.isNotEmpty())
        val series = composeRule.onAllNodesWithText("Lâmina do Vento").fetchSemanticsNodes()
        val top = next.first().boundsInRoot
        val bottom = series.first().boundsInRoot
        return Rect(minOf(top.left, bottom.left), top.top, maxOf(top.right, bottom.right), bottom.bottom)
    }

    /** First black row of the reader at the left edge, where the card has no text: with white pages, the top of the card. */
    private fun cardTop(image: PixelMap = composeRule.onNodeWithTag("reader").captureToImage().toPixelMap()): Int =
        (0 until image.height).firstOrNull { y -> image[2, y].let { it.red + it.green + it.blue < 0.3f } } ?: image.height

    /** Issue #60: the part of the card on screen shows "Próximo: cap. 02", whole and in the middle of that black part. */
    private fun assertTheBlackPartIsCaptioned() {
        val image = composeRule.onNodeWithTag("reader").captureToImage().toPixelMap()
        val top = cardTop(image)
        val texts = cardTexts()
        assertTrue("texts $texts inside the black rows $top..${image.height}", texts.top >= top && texts.bottom <= image.height)
        assertEquals("the texts are in the middle of the black part", (top + image.height) / 2f, texts.center.y, 3f)
        val lit = (texts.top.toInt() until texts.bottom.toInt()).any { y ->
            (texts.left.toInt() until texts.right.toInt()).any { x -> image[x, y].let { it.red + it.green + it.blue > 2f } }
        }
        assertTrue("the texts are drawn, not only laid out", lit)
    }

    /** At 1x, slow drags of 8% of the screen, the finger held still before lifting (no fling), until the card takes [share] of it. */
    private fun slowDragsAt1xUntilTheCardTakes(share: Float) {
        val reader = composeRule.onNodeWithTag("reader")
        val height = reader.fetchSemanticsNode().size.height
        for (drag in 0 until 80) {
            if (height - cardTop() >= height * share) return
            reader.performTouchInput { down(percentOffset(0.5f, 0.8f)) }
            repeat(8) {
                reader.performTouchInput { moveBy(Offset(0f, -this.height * 0.01f)) }
                composeRule.mainClock.advanceTimeByFrame()
            }
            composeRule.mainClock.advanceTimeBy(300)
            reader.performTouchInput { up() }
            composeRule.waitForIdle()
        }
        throw AssertionError("the card never took $share of the screen")
    }

    /** A quick swipe up of 40% of the screen, lifted while moving. The clock must be manual (autoAdvance off). */
    private fun fling() {
        val reader = composeRule.onNodeWithTag("reader")
        reader.performTouchInput { down(percentOffset(0.5f, 0.8f)) }
        repeat(8) {
            reader.performTouchInput { moveBy(Offset(0f, -height * 0.05f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        reader.performTouchInput { up() }
    }

    /**
     * At 1x, flings until the card comes in, and stops the clock with the strip still moving and the
     * card on at least [share] of the screen.
     */
    private fun flingAt1xUntilTheCardTakes(share: Float) {
        val reader = composeRule.onNodeWithTag("reader")
        val height = reader.fetchSemanticsNode().size.height
        composeRule.mainClock.autoAdvance = false
        for (fling in 0 until 20) {
            fling()
            repeat(60) {
                composeRule.mainClock.advanceTimeByFrame()
                if (height - cardTop() >= height * share) return
            }
        }
        throw AssertionError("the card never took $share of the screen")
    }

    /**
     * At 1x, drags up frame by frame like a finger (the reader sees the strip moving) until the card
     * fills the screen. The last drag can pull past the end of the list (it did on the tablet): the
     * reader is set without overscroll, see [setReader].
     */
    private fun dragsAt1xUntilTheCard() {
        val reader = composeRule.onNodeWithTag("reader")
        for (swipe in 0 until 60) {
            if (theNextCardFillsTheScreen()) break
            reader.performTouchInput { down(percentOffset(0.5f, 0.8f)) }
            repeat(6) {
                reader.performTouchInput { moveBy(Offset(0f, -height * 0.1f)) }
                composeRule.mainClock.advanceTimeByFrame()
            }
            reader.performTouchInput { up() }
            composeRule.waitForIdle()
        }
    }

    @Test
    fun inVerticalModeAt1xTheEndOfTheChapterShowsTheNextCardAndOpensIt() {
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3, overscroll = false)
        dragsAt1xUntilTheCard()

        assertTheNextCardIsOnScreen()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals(listOf(2L), opened)
    }

    // Issue #60 (visual QA of PR #44): at 1x, a strip that stopped with the card partly on screen left
    // about 60% of the screen black, with no text, for as long as nobody touched it.

    @Test
    fun inALongChapterAt1xASlowDragThatStopsOnPartOfTheCardShowsTheNextChapterThere() {
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        whitePages(3)
        // From the last page: on a wide window the pages are several screens tall, too far for slow drags (#91).
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(2)
        composeRule.waitForIdle()
        for (share in listOf(0.3f, 0.6f)) {
            slowDragsAt1xUntilTheCardTakes(share)
            composeRule.mainClock.advanceTimeBy(2_000)
            composeRule.waitForIdle()

            assertTheBlackPartIsCaptioned()
            // The card opens the next chapter only at the end of the list.
            assertEquals(emptyList<Long>(), opened)
        }
    }

    @Test
    fun inAShortChapterAt1xThePartOfTheCardOnScreenShowsTheNextChapterFromTheStart() {
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 1)
        oneShortWhitePage(0.6f)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertTheBlackPartIsCaptioned()

        slowDragsAt1xUntilTheCardTakes(0.6f)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertTheBlackPartIsCaptioned()
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun inALongChapterAt1xAFlingToTheEndShowsTheNextChapterWhileTheCardComesInAndOpensIt() = flingToTheEnd {
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3, overscroll = false)
        whitePages(3)
    }

    @Test
    fun inAShortChapterAt1xAFlingToTheEndShowsTheNextChapterWhileTheCardComesInAndOpensIt() = flingToTheEnd {
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 1, overscroll = false)
        oneShortWhitePage(0.6f)
    }

    private fun flingToTheEnd(chapter: () -> Unit) {
        chapter()
        flingAt1xUntilTheCardTakes(0.5f)
        assertTheNextCardIsOnScreen()
        assertTrue("still coming in", !theNextCardFillsTheScreen())
        assertEquals(emptyList<Long>(), opened)

        // A fling that stops before the end is followed by another one.
        composeRule.mainClock.advanceTimeBy(3_000)
        if (!theNextCardFillsTheScreen()) {
            fling()
            composeRule.mainClock.advanceTimeBy(3_000)
        }
        assertTrue("the card fills the screen", theNextCardFillsTheScreen())
        assertTheNextCardIsOnScreen()
        assertEquals(listOf(2L), opened)
    }

    @Test
    fun inVerticalModeZoomedASlowDragToTheEndShowsOnlyPagesAndOpensNothing() {
        // Issue #43 and visual QA of PR #44: zoomed, the end of the chapter showed the black card for
        // seconds. Zoomed, the screen now stops at the bottom of the last page (AGENTS.md §5).
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        whitePages(3)
        zoomedDragsToTheEnd(pageCount = 3, movesPerDrag = 12, holdMs = 600)

        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals("black rows on screen", 0, blackRows())
        assertTrue("the card is not composed", !theNextCardIsComposed())
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun inVerticalModeZoomedQuickSwipesToTheEndShowOnlyPagesAndOpenNothing() {
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3)
        whitePages(3)
        zoomedDragsToTheEnd(pageCount = 3, movesPerDrag = 3, holdMs = 0)

        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals("black rows on screen", 0, blackRows())
        assertTrue("the card is not composed", !theNextCardIsComposed())
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun inVerticalModeZoomedAtTheEndZoomingOutAndScrollingShowsTheNextCardAndOpensIt() {
        // To go on to the next chapter the user zooms out (double tap) and scrolls, as at 1x.
        setReader(vertical = true, next = ChapterRef(documentId = 2, title = "Cap 02"), pageCount = 3, overscroll = false)
        zoomedDragsToTheEnd(pageCount = 3, movesPerDrag = 12, holdMs = 0)
        assertEquals(emptyList<Long>(), opened)
        composeRule.onNodeWithTag("reader").performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        dragsAt1xUntilTheCard()

        assertTheNextCardIsOnScreen()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertEquals(listOf(2L), opened)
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
    fun inAOnePageChapterZoomedADragShowsOnlyThePageAndOpensNothing() {
        // Codex review of PR #44: a page of 60% of the screen, zoomed 2.5x in the middle (rows 30% to
        // 70% on screen), scrolled a little: black (the card) showed under the page. Zoomed, the
        // screen now stops at the bottom of the page.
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

