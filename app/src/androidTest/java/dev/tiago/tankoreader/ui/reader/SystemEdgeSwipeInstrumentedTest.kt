package dev.tiago.tankoreader.ui.reader

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.ui.theme.ReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Issue #79: a drag that starts in the system's back gesture strip never turns a page, however fast
 * it is, in the whole paged reader. The strip is set by the test (same result with any navigation
 * mode), and the touches are raw MotionEvents: the Compose test API sends a move before a lift that
 * changed position, which hides a drag seen only when the finger lifts.
 */
@RunWith(AndroidJUnit4::class)
class SystemEdgeSwipeInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var view: View
    private var settledPage = 0
    private var controlsVisible = false

    private fun setReader(rtl: Boolean, startPage: Int = 0) {
        settledPage = startPage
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
                startPage = startPage,
                next = null,
                previous = null,
            ),
            pageCount = 30,
            currentPage = startPage,
            settings = ReadingSettings(direction = if (rtl) ReadingDirection.RTL else ReadingDirection.LTR),
            lockOrientation = false,
        )
        composeRule.setContent {
            view = LocalView.current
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
        composeRule.runOnUiThread {
            val strip = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.systemGestures(), Insets.of(STRIP, 0, STRIP, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, strip)
        }
        composeRule.waitForIdle()
    }

    /** Finger down at [from], a move to each of [moves], lift at [to] (x as fractions of the width). */
    private fun touch(from: Float, to: Float, moves: List<Float> = emptyList()) = composeRule.runOnUiThread {
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, x: Float, at: Long) {
            val event = MotionEvent.obtain(start, start + at, action, x * view.width, view.height * 0.5f, 0)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, from, 0)
        moves.forEachIndexed { i, x -> send(MotionEvent.ACTION_MOVE, x, 8L * (i + 1)) }
        send(MotionEvent.ACTION_UP, to, 8L * (moves.size + 1))
    }

    /** Runs [gesture] 100 ms into the page turn of an edge tap, then lets everything settle. */
    private fun duringAPageTurn(rtl: Boolean, gesture: () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(if (rtl) 0.15f else 0.85f, 0.5f)) }
        composeRule.mainClock.advanceTimeBy(100)
        assertEquals("still animating", 0, settledPage)
        gesture()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun assertPage(expected: Int) {
        // Past the double-tap wait, so a touch taken for a tap in the middle has shown the controls.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        assertEquals(expected, settledPage)
        assertFalse("controls stay hidden", controlsVisible)
    }

    /** Forward: from the right edge in LTR, from the left edge in RTL. */
    private fun forwardFromTheStrip(rtl: Boolean, moves: Boolean) =
        if (rtl) {
            touch(LEFT, 0.6f, if (moves) listOf(0.1f, 0.3f, 0.6f) else emptyList())
        } else {
            touch(RIGHT, 0.4f, if (moves) listOf(0.9f, 0.7f, 0.4f) else emptyList())
        }

    @Test
    fun ltrPageAtRestADragSeenOnlyOnTheLiftTurnsNoPage() {
        setReader(rtl = false)
        forwardFromTheStrip(rtl = false, moves = false)
        assertPage(0)
    }

    @Test
    fun rtlPageAtRestADragSeenOnlyOnTheLiftTurnsNoPage() {
        setReader(rtl = true)
        forwardFromTheStrip(rtl = true, moves = false)
        assertPage(0)
    }

    @Test
    fun ltrPageAtRestADragBackSeenOnlyOnTheLiftTurnsNoPage() {
        setReader(rtl = false, startPage = 5)
        touch(LEFT, 0.6f)
        assertPage(5)
    }

    @Test
    fun ltrDuringAPageTurnADragSeenOnlyOnTheLiftTurnsNoExtraPage() {
        setReader(rtl = false)
        duringAPageTurn(rtl = false) { forwardFromTheStrip(rtl = false, moves = false) }
        assertPage(1)
    }

    @Test
    fun rtlDuringAPageTurnADragSeenOnlyOnTheLiftTurnsNoExtraPage() {
        setReader(rtl = true)
        duringAPageTurn(rtl = true) { forwardFromTheStrip(rtl = true, moves = false) }
        assertPage(1)
    }

    @Test
    fun aFastDragWithMovesFromTheStripTurnsNoPage() {
        setReader(rtl = false)
        forwardFromTheStrip(rtl = false, moves = true)
        assertPage(0)
    }

    @Test
    fun duringAPageTurnAFastDragWithMovesFromTheStripTurnsNoExtraPage() {
        setReader(rtl = true)
        duringAPageTurn(rtl = true) { forwardFromTheStrip(rtl = true, moves = true) }
        assertPage(1)
    }

    @Test
    fun aDragWithOneTinyMoveBeforeAFarLiftTurnsNoPage() {
        setReader(rtl = false)
        touch(RIGHT, 0.4f, listOf(RIGHT - 0.002f))
        assertPage(0)
    }

    @Test
    fun aTapInTheStripStillTurnsThePageAtRestAndDuringAPageTurn() {
        setReader(rtl = false)
        touch(RIGHT, RIGHT)
        assertPage(1)
        composeRule.mainClock.autoAdvance = false
        touch(RIGHT, RIGHT)
        composeRule.mainClock.advanceTimeBy(100)
        assertEquals("still animating", 1, settledPage)
        touch(RIGHT, RIGHT)
        composeRule.mainClock.autoAdvance = true
        assertPage(3)
    }

    @Test
    fun ltrASwipeFromOutsideTheStripDuringAPageTurnStillTurnsAnother() {
        setReader(rtl = false)
        duringAPageTurn(rtl = false) { touch(0.85f, 0.3f, listOf(0.7f, 0.5f, 0.3f)) }
        assertPage(2)
    }

    @Test
    fun rtlASwipeFromOutsideTheStripDuringAPageTurnStillTurnsAnother() {
        setReader(rtl = true)
        duringAPageTurn(rtl = true) { touch(0.15f, 0.7f, listOf(0.3f, 0.5f, 0.7f)) }
        assertPage(2)
    }

    private companion object {
        /** Width of the strip on each side, in pixels: under 10% of any phone or tablet screen. */
        const val STRIP = 80
        const val LEFT = 0.005f
        const val RIGHT = 0.995f
    }
}
