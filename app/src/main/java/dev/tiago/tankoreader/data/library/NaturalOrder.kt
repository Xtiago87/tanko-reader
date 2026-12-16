package dev.tiago.tankoreader.data.library

import java.text.Normalizer
import java.util.Locale

/**
 * Natural order of file and folder names (AGENTS.md §4.6): "Cap 2" before "Cap 10", case and
 * accent insensitive ("Área" sorts with "area").
 *
 * [sortKey] is precomputed by the scanner and stored in `sort_key`, so lists are ordered by a
 * plain string comparison: every run of digits is replaced by its length (two digits) followed by
 * the number without leading zeros, so a longer number always compares after a shorter one.
 *
 * A known document extension (".pdf") is dropped before the key is built: otherwise "Cap 10.pdf"
 * would sort after "Cap 10.5.pdf", because the "0" of ".5" comes before the "p" of ".pdf".
 * Only known extensions are dropped, so a folder like "Arco 1.5" keeps its decimal. The key does
 * not know whether the name is a file or a folder: a folder whose name ends in ".pdf" (e.g.
 * "Extras.pdf") also loses that ending in its key and sorts as "Extras". Only the order changes;
 * the displayed name stays intact.
 */
object NaturalOrder {

    private val combiningMarks = Regex("\\p{Mn}+")

    /** Comparator over names; equal keys ("Cap 2" / "cap 02") fall back to the raw name for a stable order. */
    val comparator: Comparator<String> = compareBy<String> { sortKey(it) }.thenBy { it }

    /** Lowercase, without accents and surrounding blanks. Also used to detect "vol" prefixes. */
    fun normalize(name: String): String =
        combiningMarks.replace(Normalizer.normalize(name.trim(), Normalizer.Form.NFD), "")
            .lowercase(Locale.ROOT)

    fun sortKey(name: String): String {
        val normalized = normalize(withoutDocumentExtension(name.trim()))
        val key = StringBuilder(normalized.length + 8)
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]
            if (c in '0'..'9') {
                var end = i
                while (end < normalized.length && normalized[end] in '0'..'9') end++
                val digits = normalized.substring(i, end).trimStart('0').ifEmpty { "0" }
                key.append(digits.length.coerceAtMost(MAX_DIGITS).toString().padStart(2, '0'))
                key.append(digits)
                i = end
            } else {
                key.append(c)
                i++
            }
        }
        return key.toString()
    }

    private fun withoutDocumentExtension(name: String): String {
        val extension = DOCUMENT_EXTENSIONS.firstOrNull { name.endsWith(it, ignoreCase = true) && name.length > it.length }
        return if (extension == null) name else name.dropLast(extension.length)
    }

    private const val MAX_DIGITS = 99

    /** Extensions of the formats the library lists (only PDF in the MVP, see AGENTS.md §2). */
    private val DOCUMENT_EXTENSIONS = listOf(".pdf")
}
