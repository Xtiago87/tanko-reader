package dev.tiago.tankoreader.ui.theme

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.then
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.testing.hasTextLayout
import dev.tiago.tankoreader.testing.textLayout
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.TankoNavigationRail
import dev.tiago.tankoreader.ui.folders.LibraryFoldersUiState
import dev.tiago.tankoreader.ui.folders.RemoveFolderDialog
import dev.tiago.tankoreader.ui.library.LibraryActions
import dev.tiago.tankoreader.ui.library.LibraryContent
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.LibraryPreviewTheme
import dev.tiago.tankoreader.ui.library.LibrarySampleData
import dev.tiago.tankoreader.ui.library.LibraryUiState
import dev.tiago.tankoreader.ui.onboarding.OnboardingScreen
import dev.tiago.tankoreader.ui.reader.ReaderBottomBar
import dev.tiago.tankoreader.ui.series.SeriesBody
import dev.tiago.tankoreader.ui.series.SeriesUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The UI is in Portuguese whatever the system language. In Arabic the layout is mirrored, but the
 * sentences still read from left to right: "2 de 3 capítulos", never "de 3 capítulos 2" (issue #63).
 */
@RunWith(AndroidJUnit4::class)
class PortugueseTextTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun library() {
        show {
            LibraryContent(
                state = LibraryUiState.Ready(LibrarySampleData.sections, LibrarySampleData.MANGA_ID, LibrarySampleData.mangaContent, isScanning = false, selectedSeriesId = null),
                actions = LibraryActions(),
                layout = LibraryLayout.COMPACT,
            )
        }
        assertReadsLeftToRight()
        assertDrawnAsInPortuguese("47 de 52 capítulos")
    }

    @Test
    fun series() {
        show {
            SeriesBody(
                state = SeriesUiState.Ready(LibrarySampleData.laminaDoVentoDetail, LibrarySampleData.laminaDoVentoSettings),
                wide = false,
                onOpenChapter = {},
                onToggleOrder = {},
                onOpenReadingSettings = {},
                onBack = {},
            )
        }
        assertReadsLeftToRight()
        // Order of the words only: the text stays on its side of the mirrored layout.
        assertDrawnAsInPortuguese("47 de 52 lidos")
        val count = node("47 de 52 lidos").captureToImage().toPixelMap()
        val right = (count.width - 1 downTo 0).first { x -> (0 until count.height).any { count[x, it] != count[0, 0] } }
        assertTrue("ends at $right of ${count.width}", right > count.width * 0.95f)
    }

    @Test
    fun readerControls() {
        show {
            ReaderTheme {
                ReaderBottomBar(
                    page = 1,
                    pageCount = 38,
                    nextChapterTitle = "Cap 48",
                    settings = ReadingSettings(direction = ReadingDirection.RTL),
                    lockOrientation = false,
                    onSeek = {},
                    onOpenNext = {},
                    onToggleDirection = {},
                    onCycleFit = {},
                    onToggleVertical = {},
                    onToggleOrientationLock = {},
                )
            }
        }
        assertReadsLeftToRight()
        assertDrawnAsInPortuguese("Dir. → esq.")
    }

    @Test
    fun removeFolderDialog() {
        show { RemoveFolderDialog(LibrarySampleData.roots[1], onConfirm = {}, onDismiss = {}) }
        assertReadsLeftToRight()
        assertDrawnAsInPortuguese("Remover HQ da biblioteca?")
    }

    /** Styles that are not in the theme's typography: the folder tree, the wordmark and the logo "T.". */
    @Test
    fun onboardingAndRail() {
        show {
            Row {
                TankoNavigationRail(RailDestination.LIBRARY, onOpenSettings = {}, sections = LibrarySampleData.sections)
                OnboardingScreen(LibraryFoldersUiState(loading = false), onAddFolder = {}, onRemoveFolder = {}, onToggleDirection = {}, onOpenLibrary = {})
            }
        }
        assertReadsLeftToRight()
        assertDrawnAsInPortuguese("T.")
        assertDrawnAsInPortuguese("Mangá/")
    }

    private var direction by mutableStateOf(LayoutDirection.Rtl)

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(DpSize(411.dp, 731.dp)) then DeviceConfigurationOverride.LayoutDirection(direction),
        ) { LibraryPreviewTheme(content = content) }
    }

    private fun node(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)

    /**
     * Every text on screen asks for left to right. Looks at the style, not at the paragraph: for plain
     * strings the layout given to semantics is not the one drawn.
     */
    private fun assertReadsLeftToRight() {
        val texts = compose.onAllNodes(hasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().map(compose::textLayout)
        assertTrue(texts.isNotEmpty())
        val wrong = texts.filter { it.layoutInput.style.textDirection != TextDirection.Ltr }
        assertEquals(emptyList<String>(), wrong.map { it.layoutInput.text.text })
    }

    /** What is drawn in Arabic is what is drawn in Portuguese, but for a fraction of a pixel in the position. */
    private fun assertDrawnAsInPortuguese(text: String) {
        val arabic = ink(text)
        compose.runOnIdle { direction = LayoutDirection.Ltr }
        val portuguese = ink(text)
        compose.runOnIdle { direction = LayoutDirection.Rtl }
        assertEquals("$text: width", portuguese.size.toFloat(), arabic.size.toFloat(), 3f)
        val difference = portuguese.zip(arabic) { a, b -> abs(a - b) }.sum() / portuguese.sum()
        assertTrue("$text: $difference", difference < 0.3f)
    }

    /** How much is drawn in each column (averaged with its neighbors), from the first drawn one to the last. */
    private fun ink(text: String): List<Float> {
        val image = node(text).captureToImage().toPixelMap()
        val background = image[0, 0].luminance()
        val columns = List(image.width) { x ->
            (0 until image.height).map { abs(image[x, it].luminance() - background) }.filter { it > 0.05f }.sum()
        }
        return columns.dropWhile { it == 0f }.dropLastWhile { it == 0f }.windowed(3) { it.average().toFloat() }
    }
}
