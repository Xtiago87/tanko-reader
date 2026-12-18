package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ChapterRef
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Edge taps have one owner (PR #39 review): the "Próximo" card inside the reader does not handle them again. */
@RunWith(AndroidJUnit4::class)
class EdgeTapsInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anEdgeTapOnTheNextChapterCardIsHandledOnce() {
        val edgeTaps = mutableListOf<Float>()
        val cardTaps = mutableListOf<Float>()
        composeRule.setContent {
            Box(Modifier.requiredSize(400.dp, 600.dp).testTag("reader").edgeTaps { edgeTaps += it }) {
                NextChapterCard(
                    next = ChapterRef(documentId = 48, title = "Cap 48"),
                    seriesName = "Kaiju",
                    rtl = false,
                    visible = true,
                    onTap = { cardTaps += it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithTag("reader").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        composeRule.waitForIdle()

        assertEquals(1, edgeTaps.size)
        assertEquals(0, cardTaps.size)
    }
}
