package dev.tiago.tankoreader.ui.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import org.junit.Assert.assertEquals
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
