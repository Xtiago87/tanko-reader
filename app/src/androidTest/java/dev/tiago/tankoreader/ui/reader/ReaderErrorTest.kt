package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderErrorTest {

    @get:Rule
    val compose = createComposeRule()

    private val actions = mutableListOf<String>()

    private fun show(error: ReaderError) = compose.setContent {
        TankoReaderTheme { ReaderErrorContent(error, DOCUMENT, onOpenNext = { actions += "next $it" }, onBack = { actions += "back" }) }
    }

    @Test
    fun withoutSpaceTheScreenSaysSoAndKeepsTheSameActions() {
        show(ReaderError.NO_SPACE)
        compose.onNodeWithText("Sem espaço no aparelho").assertIsDisplayed()
        compose.onNodeWithText("Libere espaço e tente abrir de novo.").assertIsDisplayed()
        compose.onNodeWithText("Não deu para abrir este capítulo").assertDoesNotExist()
        compose.onNodeWithText("Cap 02.cb7").assertIsDisplayed()
        compose.onNodeWithText("Pular para", substring = true).performClick()
        compose.onNodeWithText("Voltar para a série").performClick()
        assertEquals(listOf("next 3", "back"), actions)
    }

    @Test
    fun theOtherErrorsKeepTheirTitle() {
        show(ReaderError.UNREADABLE)
        compose.onNodeWithText("Não deu para abrir este capítulo").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível ler o arquivo", substring = true).assertIsDisplayed()
    }

    /** Issue #109: at 2.0 the two title lines filled the 64 dp bar and touched the status bar. */
    @Test
    fun theSeriesNameStaysBelowTheStatusBarAt2() {
        var safeTop = 0
        var gap = 0f
        compose.setContent {
            safeTop = WindowInsets.safeDrawing.getTop(LocalDensity.current)
            gap = with(LocalDensity.current) { 8.dp.toPx() }
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                TankoReaderTheme { ReaderErrorContent(ReaderError.CORRUPTED, DOCUMENT, onOpenNext = {}, onBack = {}) }
            }
        }
        val name = compose.onNodeWithText(DOCUMENT.seriesName).fetchSemanticsNode()
        assertTrue("the device has no status bar", safeTop > 0)
        assertTrue("name at ${name.positionInRoot.y}, bar ends at $safeTop", name.positionInRoot.y >= safeTop + gap - 1f)
        val chapter = compose.onNodeWithText(DOCUMENT.chapterTitle).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Não deu para abrir este capítulo").fetchSemanticsNode().boundsInRoot
        assertTrue("chapter over the message", chapter.bottom <= title.top)
    }

    private companion object {
        val DOCUMENT = ReaderDocument(
            documentId = 2,
            uri = "content://teste/cap02.cb7",
            seriesFolderId = 1,
            seriesName = "Maré de Papel",
            chapterTitle = "Cap 02",
            fileName = "Cap 02.cb7",
            folderPath = "Quadrinhos/Maré de Papel",
            sizeBytes = 1_000_000,
            startPage = 0,
            next = ChapterRef(documentId = 3, title = "Cap 03"),
            previous = null,
        )
    }
}
