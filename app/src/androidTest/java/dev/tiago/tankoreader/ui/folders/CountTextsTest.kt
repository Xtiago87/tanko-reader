package dev.tiago.tankoreader.ui.folders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.ui.library.LibraryPreviewTheme
import dev.tiago.tankoreader.ui.library.LibrarySampleData
import dev.tiago.tankoreader.ui.series.SeriesBody
import dev.tiago.tankoreader.ui.series.SeriesUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Sentences agree with the number in them (issue #97). */
@RunWith(AndroidJUnit4::class)
class CountTextsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun removingAFolderWithOneSeries() = assertRemoveText(1, "A seção HQ e sua série saem da biblioteca.")

    @Test
    fun removingAFolderWithManySeries() = assertRemoveText(6, "A seção HQ e suas 6 séries saem da biblioteca.")

    @Test
    fun removingAFolderWithNoSeries() = assertRemoveText(0, "A seção HQ sai da biblioteca.")

    @Test
    fun aSeriesWithOneUnreadChapter() = assertReadCount(total = 1, read = 0, "0 de 1 lido · 1 restante")

    @Test
    fun aSeriesWithOneChapterLeft() = assertReadCount(total = 2, read = 1, "1 de 2 lidos · 1 restante")

    private fun assertRemoveText(series: Int, start: String) {
        val root = LibrarySampleData.roots[1].copy(name = "HQ", seriesCount = series)
        compose.setContent { LibraryPreviewTheme { RemoveFolderDialog(root, onConfirm = {}, onDismiss = {}) } }
        compose.onNodeWithText("$start O progresso fica guardado", substring = true).assertIsDisplayed()
    }

    private fun assertReadCount(total: Int, read: Int, text: String) {
        val sample = LibrarySampleData.laminaDoVentoDetail
        val detail = sample.copy(summary = sample.summary.copy(chapterCount = total, readCount = read), chapters = sample.chapters.take(total))
        compose.setContent {
            LibraryPreviewTheme {
                SeriesBody(
                    state = SeriesUiState.Ready(detail, LibrarySampleData.laminaDoVentoSettings),
                    wide = true,
                    onOpenChapter = {},
                    onToggleOrder = {},
                    onOpenReadingSettings = {},
                    onBack = null,
                )
            }
        }
        compose.onNodeWithText(text).assertExists()
    }
}
