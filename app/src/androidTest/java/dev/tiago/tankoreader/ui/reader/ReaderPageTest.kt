package dev.tiago.tankoreader.ui.reader

import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.render.PixelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** [ReaderPage] when the layout changes under it (PR #39 review, items 4 and 5) and edge taps (visual QA). */
@RunWith(AndroidJUnit4::class)
class ReaderPageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val viewport = PixelSize(400, 600)
    private val pageFit = PixelSize(400, 560)
    private val heightFit = PixelSize(429, 600)
    private var image by mutableStateOf<PageImage?>(null)
    private var settled: PageTransform? = null
    private var restored: PageTransform? = null
    private var saved: PageTransform? = null
    private val taps = mutableListOf<Float>()
    private var centerTaps = 0

    private fun page(layout: PixelSize) =
        PageImage(createBitmap(layout.width, layout.height).apply { eraseColor(Color.WHITE) }, layout)

    private fun setPage() {
        composeRule.setContent {
            val density = LocalDensity.current
            // Like the reader: edge taps are handled by a fixed layer above the page.
            Box(Modifier.edgeTaps { taps += it }.requiredSize(with(density) { viewport.width.toDp() }, with(density) { viewport.height.toDp() })) {
                ReaderPage(
                    image = image,
                    failed = false,
                    overlay = null,
                    viewport = viewport,
                    rtl = false,
                    restore = { saved },
                    isCurrent = true,
                    onTransformStarted = {},
                    onTransformSettled = { settled = it },
                    onTransformRestored = { restored = it },
                    onCenterTap = { centerTaps++ },
                    onRetry = {},
                    modifier = Modifier.testTag("page"),
                )
            }
        }
    }

    private fun doubleTapCenter() {
        composeRule.onNodeWithTag("page").performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
    }

    @Test
    fun doubleTapAfterAFitChangeUsesTheNewPageSize() {
        image = page(pageFit)
        setPage()
        doubleTapCenter()
        doubleTapCenter()

        // "Altura" without rotating: wider page, opening at its left edge.
        image = page(heightFit)
        composeRule.waitForIdle()
        doubleTapCenter()

        val opened = PageTransform.initial(heightFit, viewport, rtl = false)
        assertEquals(opened.doubleTap(200f, 300f, heightFit, viewport, rtl = false), settled)
    }

    @Test
    fun doubleTapBeforeTheBitmapArrivesDoesNothingAndWorksOnceItDoes() {
        setPage()
        doubleTapCenter()
        assertNull(settled)

        image = page(pageFit)
        composeRule.waitForIdle()
        doubleTapCenter()

        assertEquals(PageTransform.DOUBLE_TAP_SCALE, settled?.scale)
    }

    @Test
    fun aZoomRestoredAfterRotationAsksForItsSharpRegionWithoutAGesture() {
        saved = PageTransform(scale = 3f, centerX = 0.4f, centerY = 0.6f)
        setPage()
        composeRule.waitForIdle()
        assertNull(restored)

        // The page arrives at its new layout (e.g. after rotation): no touch at all.
        image = page(pageFit)
        composeRule.waitForIdle()

        assertEquals(saved!!.clamped(pageFit, viewport), restored)
        assertNull(settled)
    }

    @Test
    fun aQuickDoubleTapOnAnEdgeTurnsTwoPagesAndDoesNotZoom() {
        image = page(pageFit)
        setPage()

        composeRule.onNodeWithTag("page").performTouchInput { doubleClick(percentOffset(0.9f, 0.5f)) }
        composeRule.waitForIdle()

        assertEquals(2, taps.size)
        assertNull(settled)
    }

    private fun settleTaps() {
        // A single tap is reported once the double-tap timeout is over.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
    }

    @Test
    fun aVerticalSwipeOnAPageThatFitsTheScreenDoesNotToggleTheControls() {
        // Issue #43, bug 1: "Página inteira", the page cannot move, the swipe reached the tap detector.
        image = page(pageFit)
        setPage()

        composeRule.onNodeWithTag("page").performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.2f, durationMillis = 300) }
        settleTaps()
        composeRule.onNodeWithTag("page").performTouchInput { swipeDown(startY = height * 0.2f, endY = height * 0.8f, durationMillis = 300) }
        settleTaps()

        assertEquals(0, centerTaps)
        assertEquals(emptyList<Float>(), taps)
    }

    @Test
    fun aVerticalSwipeOnAWidthFitPageThatCannotScrollFurtherDoesNotToggleTheControls() {
        // Issue #43, bug 1: "Largura" with the page at its top edge: pulling down moves nothing.
        image = page(PixelSize(400, 900))
        setPage()

        composeRule.onNodeWithTag("page").performTouchInput { swipeDown(startY = height * 0.2f, endY = height * 0.8f, durationMillis = 300) }
        settleTaps()

        assertEquals(0, centerTaps)
    }

    @Test
    fun aTapInTheMiddleStillTogglesTheControls() {
        image = page(pageFit)
        setPage()

        composeRule.onNodeWithTag("page").performTouchInput { click(center) }
        settleTaps()

        assertEquals(1, centerTaps)
    }

    private fun pinchWithTheFirstFingerStill(releaseFirstFingerLast: Boolean) {
        composeRule.onNodeWithTag("page").performTouchInput {
            down(0, center)
            down(1, center + Offset(40f, 0f))
            repeat(8) {
                moveBy(1, Offset(20f, 0f))
                advanceEventTime(16)
            }
            if (releaseFirstFingerLast) {
                up(1)
                up(0)
            } else {
                up(0)
                up(1)
            }
        }
        settleTaps()
    }

    @Test
    fun aPinchWithTheFirstFingerStillZoomsAndIsNotATap() {
        // PR #44 review: the first finger never moved past the slop, so its release counted as a tap
        // in the middle and toggled the controls after the pinch.
        image = page(pageFit)
        setPage()

        pinchWithTheFirstFingerStill(releaseFirstFingerLast = true)

        assertEquals(0, centerTaps)
        assertTrue("the pinch zoomed: $settled", (settled?.scale ?: 1f) > 1f)
    }

    @Test
    fun aPinchReleasingTheStillFingerFirstIsNotATapEither() {
        image = page(pageFit)
        setPage()

        pinchWithTheFirstFingerStill(releaseFirstFingerLast = false)

        assertEquals(0, centerTaps)
    }
}

