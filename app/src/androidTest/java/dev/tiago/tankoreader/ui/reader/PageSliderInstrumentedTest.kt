package dev.tiago.tankoreader.ui.reader

import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * The page slider and the system back gesture (visual QA of PR #39): the thumb of the last page (or
 * of the first, and in RTL) sits at the screen edge, where a drag used to start the back gesture and
 * close the reader. The slider row, and only it, is taken out of the system gesture area, and its
 * touch area reaches the screen edges.
 */
@RunWith(AndroidJUnit4::class)
class PageSliderInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var seeks = mutableListOf<Int>()
    private lateinit var view: View

    private fun setBar(page: Int, pageCount: Int = 8, rtl: Boolean = false, layout: LayoutDirection = LayoutDirection.Ltr) {
        composeRule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalLayoutDirection provides layout) { TankoReaderTheme {
                ReaderTheme {
                    Box(Modifier.fillMaxSize().testTag("screen")) {
                        ReaderBottomBar(
                            page = page,
                            pageCount = pageCount,
                            nextChapterTitle = null,
                            settings = ReadingSettings(direction = if (rtl) ReadingDirection.RTL else ReadingDirection.LTR),
                            lockOrientation = null,
                            onSeek = { seeks += it },
                            onOpenNext = {},
                            onToggleDirection = {},
                            onCycleFit = {},
                            onToggleVertical = {},
                            onToggleOrientationLock = {},
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            } }
        }
        composeRule.waitForIdle()
    }

    private fun sliderCenterY(): Float =
        composeRule.onNodeWithContentDescription("Página").fetchSemanticsNode().boundsInRoot.center.y

    private fun screenWidth(): Float = composeRule.onNodeWithTag("screen").fetchSemanticsNode().size.width.toFloat()

    @Test
    fun theSliderRowIsExcludedFromTheSystemGesturesFromEdgeToEdgeAndNothingElseIs() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        setBar(page = 7)
        val slider = composeRule.onNodeWithContentDescription("Página").fetchSemanticsNode().boundsInRoot

        val rects: List<Rect> = composeRule.runOnIdle { view.systemGestureExclusionRects.toList() }

        assertEquals("one excluded area: $rects", 1, rects.size)
        val rect = rects.single()
        assertEquals(0, rect.left)
        assertEquals(view.width, rect.right)
        // Only the slider row: the Android limit is 200 dp per edge, the rest of the bar keeps the gesture.
        assertEquals(slider.top.roundToInt(), rect.top)
        assertEquals(slider.bottom.roundToInt(), rect.bottom)
    }

    @Test
    fun aTapAtTheRightScreenEdgeGoesToTheLastPage() {
        setBar(page = 0)

        composeRule.onNodeWithTag("screen").performTouchInput { click(Offset(screenWidth() - 2f, sliderCenterY())) }

        assertEquals(listOf(7), seeks)
    }

    @Test
    fun aDragOfTheLastPageThumbStartingAtTheRightEdgeStaysInTheSlider() {
        setBar(page = 7)
        val y = sliderCenterY()
        val width = screenWidth()

        composeRule.onNodeWithTag("screen").performTouchInput {
            swipe(Offset(width - 2f, y), Offset(width / 2f, y), durationMillis = 300)
        }

        assertTrue("dragged to the middle: $seeks", seeks.single() in 3..4)
    }

    @Test
    fun aTapAtTheLeftScreenEdgeGoesToTheFirstPage() {
        setBar(page = 7)

        composeRule.onNodeWithTag("screen").performTouchInput { click(Offset(2f, sliderCenterY())) }

        assertEquals(listOf(0), seeks)
    }

    @Test
    fun inRtlTheLeftScreenEdgeIsTheLastPage() {
        setBar(page = 0, rtl = true)

        composeRule.onNodeWithTag("screen").performTouchInput { click(Offset(2f, sliderCenterY())) }

        assertEquals(listOf(7), seeks)
    }

    // Issue #48: an RTL app language (Arabic) must not mirror the slider a second time.

    @Test
    fun inAnRtlLayoutWithLtrReadingTheLeftScreenEdgeIsTheFirstPage() {
        setBar(page = 7, layout = LayoutDirection.Rtl)

        composeRule.onNodeWithTag("screen").performTouchInput { click(Offset(2f, sliderCenterY())) }

        assertEquals(listOf(0), seeks)
    }

    @Test
    fun inAnRtlLayoutWithRtlReadingTheLeftScreenEdgeIsTheLastPage() {
        setBar(page = 0, rtl = true, layout = LayoutDirection.Rtl)

        composeRule.onNodeWithTag("screen").performTouchInput { click(Offset(2f, sliderCenterY())) }

        assertEquals(listOf(7), seeks)
    }

    @Test
    fun theSliderTouchRowIsAtLeast48DpTall() {
        setBar(page = 3)
        val node = composeRule.onNodeWithContentDescription("Página").fetchSemanticsNode()
        val heightDp = node.size.height / composeRule.density.density
        assertTrue("slider row: $heightDp dp", heightDp >= 48f - 0.5f)
    }
}
