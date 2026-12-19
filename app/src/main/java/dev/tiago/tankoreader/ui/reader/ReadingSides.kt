package dev.tiago.tankoreader.ui.reader

import androidx.compose.ui.unit.LayoutDirection
import dev.tiago.tankoreader.domain.model.ReadingDirection

/**
 * Which side of the screen the reading goes to. It comes only from the reading direction (series
 * setting), never from the layout direction (app language): a right → left manga advances to the
 * left in pt-BR and in Arabic alike.
 *
 * Compose already mirrors pagers, alignments and auto-mirrored icons in an RTL layout. Code that
 * flips on the reading direction on top of that inverts twice (issue #48): these helpers undo the
 * layout's mirroring, so what ends up on screen follows [reading] alone.
 */
internal class ReadingSides(reading: ReadingDirection, layout: LayoutDirection) {

    /** The next page is to the left of the current one. */
    val advancesLeft: Boolean = reading == ReadingDirection.RTL

    private val layoutRtl = layout == LayoutDirection.Rtl

    /**
     * `HorizontalPager(reverseLayout)`: the pager lays page 0 at the layout's start (right in RTL);
     * reversing it when the two directions differ puts page 0 on the reading's start.
     */
    val pagerReverseLayout: Boolean = advancesLeft != layoutRtl

    /**
     * Whether the "Próximo" arrow uses `ic_arrow_back` (otherwise `ic_arrow_forward`). Both are
     * auto-mirrored: "back" points left in an LTR layout and right in an RTL one.
     */
    val nextArrowIsBack: Boolean = advancesLeft != layoutRtl

    companion object {
        /**
         * The page slider is laid out in this direction whatever the app language: it places its
         * track, thumb and "1"/"N" labels by screen position from the reading direction, and touches
         * come in screen coordinates too.
         */
        val SliderLayoutDirection = LayoutDirection.Ltr
    }
}
