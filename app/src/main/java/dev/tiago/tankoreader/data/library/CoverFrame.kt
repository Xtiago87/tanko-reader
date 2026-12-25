package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageSize

/**
 * How the first page becomes a cover: scaled to the cover width with [pageHeight], of which only
 * [visible] is drawn. Of a page much taller than wide (a webtoon strip), it is the top, in the 2:3 of
 * the cover cards: they crop to the center, which would show the middle of a taller cover.
 */
data class CoverFrame(val pageHeight: Int, val visible: PageRegion) {
    companion object {
        private const val MAX_ASPECT = 3

        fun of(page: PageSize, width: Int): CoverFrame {
            val height = (width.toLong() * page.height / page.width.coerceAtLeast(1)).coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
            val visible = if (height <= width * MAX_ASPECT) height else width * 3 / 2
            return CoverFrame(height, PageRegion(0, 0, width, visible))
        }
    }
}
