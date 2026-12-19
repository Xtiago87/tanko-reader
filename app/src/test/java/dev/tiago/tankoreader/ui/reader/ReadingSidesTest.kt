package dev.tiago.tankoreader.ui.reader

import androidx.compose.ui.unit.LayoutDirection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Issue #48: the side the reading goes to comes from the reading direction alone. Each test runs the
 * 4 combinations (layout LTR/RTL × reading LTR/RTL) and checks what ends up on screen, after the
 * mirroring Compose applies in an RTL layout.
 */
class ReadingSidesTest {

    private data class Case(val layout: LayoutDirection, val reading: ReadingDirection) {
        val sides = ReadingSides(reading, layout)
        val layoutRtl = layout == LayoutDirection.Rtl

        /** The next page / chapter is on the left of the screen. */
        val expectedLeft = reading == ReadingDirection.RTL
    }

    private val cases = listOf(
        Case(LayoutDirection.Ltr, ReadingDirection.LTR),
        Case(LayoutDirection.Ltr, ReadingDirection.RTL),
        Case(LayoutDirection.Rtl, ReadingDirection.LTR),
        Case(LayoutDirection.Rtl, ReadingDirection.RTL),
    )

    @Test
    fun `the pager puts the next page on the reading side`() {
        for (c in cases) {
            // HorizontalPager lays pages from the layout's start; reverseLayout flips that.
            val pagesGoLeft = c.layoutRtl != c.sides.pagerReverseLayout
            assertEquals("$c", c.expectedLeft, pagesGoLeft)
        }
    }

    @Test
    fun `the pager is reversed only when the two directions differ`() {
        assertEquals(
            listOf(false, true, true, false),
            cases.map { it.sides.pagerReverseLayout },
        )
    }

    @Test
    fun `the next arrow points to the reading side`() {
        for (c in cases) {
            // ic_arrow_back points left in an LTR layout; both arrows are auto-mirrored in RTL.
            val pointsLeft = c.sides.nextArrowIsBack != c.layoutRtl
            assertEquals("$c", c.expectedLeft, pointsLeft)
        }
    }

    @Test
    fun `the advance side ignores the layout`() {
        for (c in cases) assertEquals("$c", c.expectedLeft, c.sides.advancesLeft)
    }

    @Test
    fun `the slider is laid out left to right in any language`() {
        assertEquals(LayoutDirection.Ltr, ReadingSides.SliderLayoutDirection)
    }

    @Test
    fun `the slider puts page 1 on the reading start in every combination`() {
        for (c in cases) {
            // Laid out LTR (SliderLayoutDirection), so its x is the screen's x in both layouts.
            val geometry = SliderGeometry(widthPx = 1000f, insetPx = 0f, pageCount = 8, rtl = c.sides.advancesLeft)
            val leftPage = geometry.pageAt(0f)
            val rightPage = geometry.pageAt(1000f)
            assertEquals("$c", if (c.expectedLeft) 7 else 0, leftPage)
            assertEquals("$c", if (c.expectedLeft) 0 else 7, rightPage)
            // The thumb of page 1 sits on the reading's start.
            assertEquals("$c", if (c.expectedLeft) 1000f else 0f, geometry.thumbX(0), 0.01f)
        }
    }
}
