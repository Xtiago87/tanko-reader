package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.swipe
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ReadingDirection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Edge taps (PR #39 review): one owner per tap, and zones fixed to the screen while pages slide. */
@RunWith(AndroidJUnit4::class)
class EdgeTapsInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anEdgeTapOnTheNextChapterCardIsHandledOnce() {
        val edgeTaps = mutableListOf<Float>()
        var cardTaps = 0
        composeRule.setContent {
            Box(Modifier.requiredSize(400.dp, 600.dp).testTag("reader").edgeTaps { edgeTaps += it }) {
                NextChapterCard(
                    next = ChapterRef(documentId = 48, title = "Cap 48"),
                    seriesName = "Lâmina do Vento",
                    direction = ReadingDirection.LTR,
                    visible = true,
                    onCenterTap = { cardTaps++ },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        composeRule.waitForIdle()

        assertEquals(1, edgeTaps.size)
        assertEquals(0, cardTaps)
    }

    @Test
    fun zonesStayFixedToTheScreenWhileThePageSlides() {
        val edgeTaps = mutableListOf<Float>()
        var pageCenterTaps = 0
        composeRule.setContent {
            Box(Modifier.requiredSize(400.dp, 600.dp).testTag("reader").edgeTaps { edgeTaps += it }) {
                // The next page caught mid-animation, coming in from the right: it starts at 40% of the
                // screen (160 dp) and covers 160..560 dp, so both taps below land on it.
                Box(
                    Modifier
                        .fillMaxSize()
                        .offset(x = 160.dp)
                        .pointerInput(Unit) { detectTapGestures { pageCenterTaps++ } },
                )
            }
        }

        // 90% of the screen (360 dp) = middle of the sliding page (50%): still a right-edge tap.
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        composeRule.waitForIdle()
        assertEquals(1, edgeTaps.size)
        assertEquals(TapAction.NEXT, EdgeTaps.action(edgeTaps.single(), rtl = false))
        assertEquals(0, pageCenterTaps)

        // 50% of the screen (200 dp) = left edge of the sliding page (10%): still the controls, not "previous".
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.5f, 0.5f)) }
        composeRule.waitForIdle()
        assertEquals(1, edgeTaps.size)
        assertEquals(1, pageCenterTaps)
    }

    /**
     * In immersive mode the first swipe from the screen edge only brings the system bars back, and
     * the app receives it whole, as a normal drag (seen on the Pixel Tablet, API 36): it turned a page
     * every time the user swiped to go back. A drag that starts in the system gesture area of the
     * left or right edge is the system's: the pager must not turn. Taps there still turn the page.
     */
    @Test
    fun aDragFromTheSystemGestureEdgeDoesNotTurnThePageButATapThereStillDoes() {
        val edgeTaps = mutableListOf<Float>()
        lateinit var pager: PagerState
        composeRule.setContent {
            val gesturePx = with(LocalDensity.current) { 30.dp.toPx() }
            pager = rememberPagerState { 5 }
            Box(
                Modifier
                    .requiredSize(400.dp, 600.dp)
                    .testTag("reader")
                    .edgeTaps(systemGestureEdges = { gesturePx to gesturePx }) { edgeTaps += it },
            ) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize()) }
            }
        }
        val node = composeRule.onNodeWithTag("reader")
        val width = node.fetchSemanticsNode().size.width.toFloat()
        val y = node.fetchSemanticsNode().size.height / 2f

        // From the right edge (as the back gesture): no page.
        node.performTouchInput { swipe(Offset(width - 2f, y), Offset(width * 0.3f, y), durationMillis = 250) }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.runOnIdle { pager.currentPage })

        // The same swipe starting a little inside the screen is a page swipe.
        node.performTouchInput { swipe(Offset(width * 0.8f, y), Offset(width * 0.1f, y), durationMillis = 250) }
        composeRule.waitForIdle()
        assertEquals(1, composeRule.runOnIdle { pager.currentPage })

        // From the left edge (back gesture there too): no page back.
        node.performTouchInput { swipe(Offset(2f, y), Offset(width * 0.7f, y), durationMillis = 250) }
        composeRule.waitForIdle()
        assertEquals(1, composeRule.runOnIdle { pager.currentPage })

        // A tap in the gesture area is still an edge tap.
        node.performTouchInput { click(Offset(width - 2f, y)) }
        composeRule.waitForIdle()
        assertEquals(1, edgeTaps.size)
    }
}
