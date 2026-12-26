package dev.tiago.tankoreader.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.ui.group.GroupContent
import dev.tiago.tankoreader.ui.group.GroupUiState
import dev.tiago.tankoreader.ui.series.SeriesContent
import dev.tiago.tankoreader.ui.series.SeriesUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue #51: two root folders may have the same name; the rail marks the one the folder is in. */
@RunWith(AndroidJUnit4::class)
class DetailFrameTest {

    @get:Rule
    val compose = createComposeRule()

    private val first = section(1)
    private val second = section(2)
    private val sections = mutableStateOf(listOf(first, second))
    private val openRoot = mutableStateOf(first.rootId)

    @Test
    fun aSeriesMarksOnlyItsOwnSection() = marksOnlyItsOwnSection {
        SeriesContent(
            state = SeriesUiState.Ready(LibrarySampleData.laminaDoVentoDetail.copy(rootId = openRoot.value, sectionName = NAME)),
            layout = LibraryLayout.MEDIUM,
            sections = sections.value,
            onOpenChapter = {},
            onBack = {},
            onToggleOrder = {},
            onOpenReadingSettings = {},
            onOpenSection = {},
            onOpenSettings = {},
        )
    }

    @Test
    fun aGroupMarksOnlyItsOwnSection() = marksOnlyItsOwnSection {
        GroupContent(
            state = GroupUiState.Ready(LibrarySampleData.capitaAuroraDetail.copy(rootId = openRoot.value)),
            layout = LibraryLayout.MEDIUM,
            sections = sections.value,
            onOpenGroup = {},
            onOpenSeries = {},
            onBack = {},
            onToggleOrder = {},
            onOpenSection = {},
            onOpenSettings = {},
        )
    }

    private fun marksOnlyItsOwnSection(screen: @Composable () -> Unit) {
        compose.setContent {
            // A tablet in portrait on any device: the phone has no rail.
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(800.dp, 1200.dp))) {
                LibraryPreviewTheme(content = screen)
            }
        }
        assertEquals(listOf(true, false), marked())

        compose.runOnIdle { openRoot.value = second.rootId }
        assertEquals(listOf(false, true), marked())

        // The user reorders the sections in "Pastas da biblioteca".
        compose.runOnIdle { sections.value = listOf(second, first) }
        assertEquals(listOf(true, false), marked())

        compose.runOnIdle { openRoot.value = first.rootId }
        assertEquals(listOf(false, true), marked())
    }

    /** Whether each "Mangá" of the rail is marked, top to bottom. */
    private fun marked(): List<Boolean> = compose
        .onAllNodes(hasText(NAME) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        .fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .map { it.config[SemanticsProperties.Selected] }

    private fun section(id: Long) = LibrarySection(id, NAME, 3, ReadingDirection.LTR, accessible = true)

    private companion object {
        const val NAME = "Mangá"
    }
}
