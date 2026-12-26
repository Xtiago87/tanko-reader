package dev.tiago.tankoreader.ui.components

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.testing.isEllipsized
import dev.tiago.tankoreader.testing.shownLines
import dev.tiago.tankoreader.testing.textLayout
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Labels of the rail (issue #90). The section names are the user's folders, so any length can come. */
@RunWith(AndroidJUnit4::class)
class NavigationRailTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(fontScale: Float, vararg names: String) = compose.setContent {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(DpSize(80.dp, 600.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
        ) {
            TankoReaderTheme {
                TankoNavigationRail(
                    selected = RailDestination.LIBRARY,
                    onOpenSettings = {},
                    sections = names.mapIndexed { i, name -> LibrarySection(i.toLong(), name, 1, ReadingDirection.LTR, accessible = true) },
                    selectedSectionId = 0,
                )
            }
        }
    }

    private fun label(name: String): TextLayoutResult =
        compose.textLayout(compose.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode())

    private fun assertWhole(name: String) {
        val label = label(name)
        assertEquals(listOf(name), label.shownLines())
        assertFalse("$name: cut", label.isEllipsized)
        assertTrue("$name: wider than its line", label.multiParagraph.maxIntrinsicWidth <= label.size.width + 1f)
    }

    @Test
    fun aCommonNameFitsAtTheNormalFont() {
        show(1f, "Quadrinhos")
        assertWhole("Quadrinhos")
        assertEquals(12.sp, label("Quadrinhos").layoutInput.style.fontSize)
    }

    @Test
    fun shortNamesLookTheSameAtTheNormalFont() {
        show(1f, "Mangá", "HQ")
        for (name in listOf("Mangá", "HQ", "Ajustes")) {
            assertWhole(name)
            assertEquals(12.sp, label(name).layoutInput.style.fontSize)
            val item = compose.onNode(isSelectable() and hasText(name))
            item.assertWidthIsEqualTo(64.dp)
            assertEquals(52f, item.getUnclippedBoundsInRoot().height.value, 0.5f)
        }
    }

    @Test
    fun commonNamesAreWholeAtTheLargestFont() {
        show(2f, "Mangá", "HQ", "Quadrinhos")
        for (name in listOf("Mangá", "HQ", "Quadrinhos", "Ajustes")) assertWhole(name)
        // Still larger than at the normal font: only what does not fit shrinks.
        val normal = with(label("HQ").layoutInput.density) { 12.dp.toPx() }
        for (name in listOf("Mangá", "Ajustes")) {
            val label = label(name)
            assertTrue(name, with(label.layoutInput.density) { label.layoutInput.style.fontSize.toPx() } > normal * 1.4f)
        }
    }

    @Test
    fun aLongNameTakesTwoLinesAndThenEndsInAnEllipsis() {
        val names = arrayOf("Quadrinhos europeus", "Quadrinhos europeus raros e antigos")
        show(1f, *names)
        assertEquals(listOf("Quadrinhos", "europeus"), label(names[0]).shownLines())
        assertFalse(label(names[0]).isEllipsized)
        assertEquals("Quadrinhos", label(names[1]).shownLines()[0])
        assertEquals(2, label(names[1]).lineCount)
        assertTrue(label(names[1]).isEllipsized)
    }

    /** A word wider than the rail, even at the normal size, ends in "…" instead of going on in the next line. */
    @Test
    fun aWordIsNeverBrokenInTheMiddle() {
        val names = arrayOf("Paralelepipedologia", "Obras Paralelepipedologicas")
        show(2f, *names)
        for (name in names) {
            compose.onNodeWithText(name).performScrollTo()
            val label = label(name)
            assertEquals(name, 1, label.lineCount)
            assertTrue(name, label.isEllipsized)
        }
    }
}
