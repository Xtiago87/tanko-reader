package dev.tiago.tankoreader.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.testing.shownLines
import dev.tiago.tankoreader.testing.textLayout
import dev.tiago.tankoreader.ui.folders.LibraryFoldersUiState
import dev.tiago.tankoreader.ui.folders.RemoveFolderDialog
import dev.tiago.tankoreader.ui.onboarding.OnboardingScreen
import dev.tiago.tankoreader.ui.series.SeriesBody
import dev.tiago.tankoreader.ui.series.SeriesUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** System font at 2.0 (issues #64, #65 and #85): boxes grow with the text instead of cutting it. */
@RunWith(AndroidJUnit4::class)
class LargeFontTest {

    @get:Rule
    val compose = createComposeRule()

    private val phone = DpSize(411.dp, 731.dp)

    /** Detail pane of the tablet in landscape: 1280 minus the rail, the list and the divider. */
    private val landscapePane = DpSize(799.dp, 700.dp)

    /** The series screen of the tablet in portrait: 800 minus the rail. */
    private val portraitPane = DpSize(720.dp, 1100.dp)

    @Test
    fun seriesInLandscapeCutsNoTextAt2() = seriesCutsNoText(landscapePane)

    @Test
    fun seriesInPortraitCutsNoTextAt2() = seriesCutsNoText(portraitPane)

    @Test
    fun chapterOrderAndColumnsAreTheSameAt1AndAt2() {
        val scale = mutableFloatStateOf(1f)
        compose.setContent { At(landscapePane, scale.floatValue) { Series() } }
        val normal = columnsOfAllChapters()
        compose.runOnIdle { scale.floatValue = 2f }

        assertEquals(normal, columnsOfAllChapters())
        assertEquals(List(CHAPTERS) { it % 2 }, normal)
    }

    @Test
    fun sectionTabsCutNoTextAt1_3AndAt2() {
        val scale = mutableFloatStateOf(1.3f)
        compose.setContent { At(phone, scale.floatValue) { Library() } }
        for (value in listOf(1.3f, 2f)) {
            compose.runOnIdle { scale.floatValue = value }
            assertNotCut("Mangá ${LibrarySampleData.manga.seriesCount}")
            assertNotCut("HQ ${LibrarySampleData.hq.seriesCount}")
        }
    }

    /**
     * "Lâmina do Vento" takes two lines at 2.0 and used to push the button out of the card. The name
     * itself is hidden from semantics (the cover carries it), so this looks at what comes below it.
     */
    @Test
    fun continueReadingCardKeepsItsButtonWithATwoLineNameAt2() {
        compose.setContent { At(phone, 2f) { Library() } }

        assertNotCut("47 de 52 capítulos")
        compose.onNodeWithContentDescription("Continuar lendo").assertHeightIsAtLeast(40.dp).assertIsDisplayed()
    }

    @Test
    fun onboardingFolderExampleCutsNoTextAt2() {
        compose.setContent {
            At(phone, 2f) {
                OnboardingScreen(
                    folders = LibraryFoldersUiState(loading = false),
                    onAddFolder = {},
                    onRemoveFolder = {},
                    onToggleDirection = {},
                    onOpenLibrary = {},
                )
            }
        }
        assertNotCut("└ Lâmina do Vento/")
        assertNotCut("└ Capitã Aurora/ ⟶ Arco\u00A01/")
    }

    /** The group line wraps at 2.0: what wraps stays under the folder name, not under the tree branch (#90). */
    @Test
    fun onboardingFolderExampleKeepsTheTreeIndentAt2() {
        compose.setContent {
            At(phone, 2f) {
                OnboardingScreen(
                    folders = LibraryFoldersUiState(loading = false),
                    onAddFolder = {},
                    onRemoveFolder = {},
                    onToggleDirection = {},
                    onOpenLibrary = {},
                )
            }
        }
        val line = compose.textLayout(compose.onNodeWithText("└ Capitã Aurora/ ⟶ Arco\u00A01/", useUnmergedTree = true).fetchSemanticsNode())
        assertTrue("does not wrap", line.lineCount > 1)
        val name = line.getBoundingBox(2).left
        for (i in 1 until line.lineCount) assertEquals("line $i", name, line.getBoundingBox(line.getLineStart(i)).left, 2f)
        assertEquals("Arco\u00A01/", line.shownLines().last())
    }

    // Messages that name the formats (#72).

    @Test
    fun onboardingIntroductionCutsNoTextAt2() {
        compose.setContent {
            At(phone, 2f) {
                OnboardingScreen(
                    folders = LibraryFoldersUiState(loading = false),
                    onAddFolder = {},
                    onRemoveFolder = {},
                    onToggleDirection = {},
                    onOpenLibrary = {},
                )
            }
        }
        assertNotCut(text(R.string.onboarding_body))
    }

    @Test
    fun emptySectionCutsNoTextAt2() {
        compose.setContent {
            At(phone, 2f) {
                LibraryContent(
                    state = LibraryUiState.Ready(
                        sections = LibrarySampleData.sections,
                        selectedRootId = LibrarySampleData.MANGA_ID,
                        content = LibrarySampleData.mangaContent.copy(continueReading = emptyList(), items = emptyList()),
                        isScanning = false,
                        selectedSeriesId = null,
                    ),
                    actions = LibraryActions(),
                    layout = LibraryLayout.COMPACT,
                )
            }
        }
        assertNotCut(text(R.string.library_empty_title))
        assertNotCut(text(R.string.library_empty_body, "Mangá"))
    }

    @Test
    fun libraryWithoutFoldersCutsNoTextAt2() {
        compose.setContent {
            At(phone, 2f) { LibraryContent(state = LibraryUiState.NoSections, actions = LibraryActions(), layout = LibraryLayout.COMPACT) }
        }
        assertNotCut(text(R.string.library_no_folders_body))
    }

    /** On a phone the whole text does not fit above the buttons: the end has to be reachable. */
    @Test
    fun removeFolderDialogScrollsToTheEndOfTheTextAt2() {
        val root = LibrarySampleData.roots[1].copy(pathLabel = "Armazenamento interno › Documents › Quadrinhos › Coleção")
        compose.setContent { At(phone, 2f) { RemoveFolderDialog(root, onConfirm = {}, onDismiss = {}) } }
        val end = compose.onNodeWithText(text(R.string.folders_remove_files_where, root.pathLabel), substring = true)
        end.performScrollTo()
        assertNotCut(end.fetchSemanticsNode())
        val shown = end.fetchSemanticsNode()
        assertEquals(shown.size.height.toFloat(), shown.boundsInRoot.height, 1f)
    }

    private fun text(id: Int, vararg arguments: Any) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *arguments)

    private fun seriesCutsNoText(pane: DpSize) {
        compose.setContent { At(pane, 2f) { Series() } }
        assertNotCut("Direita → esquerda")
        assertNotCut("47 de 52 lidos · 5 restantes")
        assertNotCut("Continuar · Cap 47, pág. 12", width = false)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Cap 48"))
        assertNotCut("Cap 47")
        assertNotCut("Lendo · pág. 12 de 38")
        assertNotCut("Cap 48")
        compose.onAllNodes(hasText("Não lido") and hasLayout, useUnmergedTree = true)
            .fetchSemanticsNodes().forEach { assertNotCut(it) }
    }

    /** Column (0 or 1) of each chapter, in reading order; scrolling to each one proves it is reachable. */
    private fun columnsOfAllChapters(): List<Int> = (1..CHAPTERS).map { n ->
        val title = "Cap %02d".format(n)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
        val row = compose.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode()
        val pane = compose.onNode(hasScrollToNodeAction()).fetchSemanticsNode().boundsInRoot
        if (row.boundsInRoot.left < pane.center.x) 0 else 1
    }

    private fun assertNotCut(text: String, width: Boolean = true) =
        assertNotCut(compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode(), width)

    private fun assertNotCut(node: SemanticsNode, width: Boolean = true) {
        val results = mutableListOf<TextLayoutResult>()
        compose.runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action!!(results) }
        val layout = results.single()
        val text = node.config.getOrNull(SemanticsProperties.Text)
        val needed = layout.multiParagraph.height
        assertTrue("$text: needs $needed px, has ${layout.size.height}", needed <= layout.size.height + 1f)
        if (width) {
            val last = layout.lineCount - 1
            val shown = layout.getLineEnd(last, visibleEnd = true)
            assertTrue("$text: shows only $shown characters", !layout.isLineEllipsized(last) && shown >= text!!.single().length)
        }
    }

    private val hasLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

    @Composable
    private fun At(size: DpSize, fontScale: Float, content: @Composable () -> Unit) {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale),
        ) { LibraryPreviewTheme(content = content) }
    }

    @Composable
    private fun Library() = LibraryContent(
        state = LibraryUiState.Ready(
            sections = LibrarySampleData.sections,
            selectedRootId = LibrarySampleData.MANGA_ID,
            content = LibrarySampleData.mangaContent,
            isScanning = false,
            selectedSeriesId = null,
        ),
        actions = LibraryActions(),
        layout = LibraryLayout.COMPACT,
    )

    @Composable
    private fun Series() = SeriesBody(
        state = SeriesUiState.Ready(LibrarySampleData.laminaDoVentoDetail, LibrarySampleData.laminaDoVentoSettings),
        wide = true,
        onOpenChapter = {},
        onToggleOrder = {},
        onOpenReadingSettings = {},
        onBack = null,
    )

    private companion object {
        const val CHAPTERS = 52
    }
}
