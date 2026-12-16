package dev.tiago.tankoreader.domain.reader

import java.text.Normalizer

/** Chapter-to-chapter rules of the reader (#14): neighbours, titles and the end-of-chapter card. */
object ChapterNavigation {

    /** Previous and next item around the one matching [isCurrent] in [ordered] (natural order). */
    fun <T> neighbours(ordered: List<T>, isCurrent: (T) -> Boolean): Pair<T?, T?> {
        val index = ordered.indexOfFirst(isCurrent)
        if (index < 0) return null to null
        return ordered.getOrNull(index - 1) to ordered.getOrNull(index + 1)
    }

    /** "cap 47.pdf" -> "cap 47": the file name without its extension. */
    fun chapterTitle(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) fileName.substring(0, dot) else fileName
    }

    /**
     * Short label for "Próximo: cap. 48" and "Pular para cap. 50" (mockups 06 and 09b).
     * "Cap 48", "Capítulo 48", "ch. 48" -> "cap. 48"; "Vol 3", "Volume 3" -> "vol. 3";
     * any other title is kept as is.
     */
    fun shortLabel(title: String): String {
        val trimmed = title.trim()
        val match = PREFIX.find(fold(trimmed)) ?: return trimmed
        val rest = trimmed.substring(match.range.last + 1).trim()
        if (rest.isEmpty() || !rest.first().isDigit()) return trimmed
        val unit = if (match.groupValues[1].startsWith("vol")) "vol." else "cap."
        return "$unit $rest"
    }

    /** Pager items: the pages plus, when there is a next chapter, the "Próximo" card at the end. */
    fun pagerCount(pageCount: Int, hasNext: Boolean): Int = pageCount + if (hasNext && pageCount > 0) 1 else 0

    /** Whether pager item [index] is the end card that opens the next chapter. */
    fun isNextCard(index: Int, pageCount: Int, hasNext: Boolean): Boolean =
        hasNext && pageCount > 0 && index == pageCount

    /** Page to save for pager item [index]: the end card counts as the last page (chapter finished). */
    fun progressPage(index: Int, pageCount: Int): Int = index.coerceIn(0, (pageCount - 1).coerceAtLeast(0))

    // Lower case, no accents; keeps the length so the match range maps back to the original title.
    private fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .lowercase()
            .let { if (it.length == text.length) it else text.lowercase() }

    private val PREFIX = Regex("^(volume|vol|capitulo|cap|chapter|ch)\\.?\\s*")
}
