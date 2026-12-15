package dev.tiago.tankoreader.ui.debug

import android.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.render.PixelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZoomablePageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var zoom = 1f
    private var settled: Float? = null

    private fun setPage() {
        val bitmap = createBitmap(400, 600).apply { eraseColor(Color.WHITE) }
        composeRule.setContent {
            ZoomablePage(
                bitmap = bitmap,
                viewport = PixelSize(400, 600),
                overlay = null,
                covered = false,
                onZoomChanged = { zoom = it },
                onZoomSettled = { _, scale, _, _ -> settled = scale },
                modifier = Modifier.testTag("page"),
            )
        }
    }

    @Test
    fun pinchOutZoomsInAndAsksForASharpRender() {
        setPage()
        composeRule.onNodeWithTag("page").performTouchInput {
            pinch(
                start0 = center - Offset(20f, 0f),
                end0 = center - Offset(120f, 0f),
                start1 = center + Offset(20f, 0f),
                end1 = center + Offset(120f, 0f),
            )
        }
        composeRule.waitForIdle()
        assertTrue("zoom was $zoom", zoom > 2f)
        assertEquals(zoom, settled)
    }

    @Test
    fun doubleTapTogglesZoom() {
        setPage()
        composeRule.onNodeWithTag("page").performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        assertEquals(2.5f, zoom, 0.01f)
        composeRule.onNodeWithTag("page").performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        assertEquals(1f, zoom, 0.01f)
        assertEquals(1f, settled)
    }
}
