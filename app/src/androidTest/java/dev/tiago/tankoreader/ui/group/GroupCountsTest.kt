package dev.tiago.tankoreader.ui.group

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.library.LibraryIndex
import dev.tiago.tankoreader.data.library.LooseSeries
import dev.tiago.tankoreader.data.library.NaturalOrder
import dev.tiago.tankoreader.data.library.RootSnapshot
import dev.tiago.tankoreader.ui.library.LibraryActions
import dev.tiago.tankoreader.ui.library.LibraryContent
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.LibraryPreviewTheme
import dev.tiago.tankoreader.ui.library.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Issue #54: a group with three volumes and one loose file, all opened. Its files read (4) are more
 * than the volumes of its header (3), and no screen may show one over the other.
 */
@RunWith(AndroidJUnit4::class)
class GroupCountsTest {

    @get:Rule
    val compose = createComposeRule()

    private val index = LibraryIndex(
        RootSnapshot(
            root = LibraryRoot(id = 1, treeUri = "tree", displayName = "HQ", position = 0),
            accessible = true,
            folders = listOf(
                folder(1, null, "f/group", "Capitã Aurora", FolderKind.GROUP),
                folder(2, 1, "f/arc", "Arco 1", FolderKind.SERIES),
                folder(3, 1, LooseSeries.uri("f/group"), "Avulsos", FolderKind.SERIES),
            ),
            documents = listOf(document(11, 2, "Vol 1.pdf"), document(12, 2, "Vol 2.pdf"), document(13, 2, "Vol 3.pdf"), document(14, 3, "Especial.pdf")),
            // In progress, not finished: a finished group shows "Concluído" instead of numbers.
            progress = listOf("Vol 1.pdf", "Vol 2.pdf", "Vol 3.pdf", "Especial.pdf").map { ReadingProgress(it, "f", 4, 10, 1) },
        ),
    )

    @Test
    fun theHeaderOfTheGroupKeepsThreeVolumes() {
        val group = index.group(1)!!
        assertEquals(3 to 4, group.summary.documentCount to group.summary.readCount)

        show(DpSize(411.dp, 900.dp)) {
            GroupContent(
                state = GroupUiState.Ready(group),
                layout = LibraryLayout.COMPACT,
                sections = listOf(index.section),
                onOpenGroup = {},
                onOpenSeries = {},
                onBack = {},
                onToggleOrder = {},
            )
        }

        assertTrue("${texts()}", "1 arco · 3 volumes" in texts())
        assertNoCountAboveItsTotal()
    }

    @Test
    fun theLibraryOfThePhoneShowsNoCountAboveItsTotal() = libraryShowsNoCountAboveItsTotal(LibraryLayout.COMPACT, DpSize(411.dp, 900.dp))

    @Test
    fun theLibraryInPortraitShowsNoCountAboveItsTotal() = libraryShowsNoCountAboveItsTotal(LibraryLayout.MEDIUM, DpSize(800.dp, 1200.dp))

    @Test
    fun theLibraryInLandscapeShowsNoCountAboveItsTotal() = libraryShowsNoCountAboveItsTotal(LibraryLayout.EXPANDED, DpSize(1280.dp, 800.dp))

    private fun libraryShowsNoCountAboveItsTotal(layout: LibraryLayout, window: DpSize) {
        show(window) {
            LibraryContent(
                state = LibraryUiState.Ready(listOf(index.section), 1, index.sectionContent(), isScanning = false),
                actions = LibraryActions(),
                layout = layout,
            )
        }
        assertTrue("${texts()}", texts().any { it.startsWith("1 arco") })
        assertNoCountAboveItsTotal()
    }

    /** "3 de 3 volumes", "3/3 vol"... */
    private fun assertNoCountAboveItsTotal() {
        for (text in texts()) {
            for (match in Regex("""(\d+)(?: de |/)(\d+)""").findAll(text)) {
                val (count, total) = match.destructured
                assertTrue(text, count.toInt() <= total.toInt())
            }
        }
    }

    private fun texts(): List<String> = compose
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        .map { it.text }

    private fun show(window: DpSize, screen: @Composable () -> Unit) = compose.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(window)) { LibraryPreviewTheme(content = screen) }
    }

    private fun folder(id: Long, parent: Long?, uri: String, name: String, kind: FolderKind) = Folder(
        id = id, rootId = 1, parentId = parent, documentUri = uri, name = name, kind = kind,
        sortKey = NaturalOrder.sortKey(name), lastModified = 0,
    )

    private fun document(id: Long, folderId: Long, name: String) = Document(
        id = id, folderId = folderId, documentUri = name, name = name, mimeType = "application/pdf",
        sortKey = NaturalOrder.sortKey(name), sizeBytes = 1, lastModified = 0, pageCount = 10,
    )
}
