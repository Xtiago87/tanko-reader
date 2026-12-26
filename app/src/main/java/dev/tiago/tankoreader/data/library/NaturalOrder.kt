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
 * A known document extension (".pdf", ".cbz", see [DocumentFormats]) is dropped before the key is built: otherwise "Cap 10.pdf"
 * would sort after "Cap 10.5.pdf", because the "0" of ".5" comes before the "p" of ".pdf".
 * Only known extensions are dropped, so a folder like "Arco 1.5" keeps its decimal. The key does
 * not know whether the name is a file or a folder: a folder whose name ends in ".pdf" (e.g.
 * "Extras.pdf") also loses that ending in its key and sorts as "Extras". Only the order changes;
 * the displayed name stays intact.
 *
 * What is attached to a number comes before its decimals (issue #59): Cap 10, Cap 10_extra,
 * Cap 10a, Cap 10.5, Cap 11. The pages inside a comic do not follow this rule, see [pageKey].
 *
 * The order holds for Kotlin string comparison (UTF-16). SQLite compares UTF-8 bytes, which differs
 * for characters outside the BMP: sort in Kotlin, do not rely on `ORDER BY sort_key`.
 */
object NaturalOrder {

    private val combiningMarks = Regex("\\p{Mn}+")

    /** Comparator over names; equal keys ("Cap 2" / "cap 02") fall back to the raw name for a stable order. */
    val comparator: Comparator<String> = compareBy<String> { sortKey(it) }.thenBy { it }

    /** Lowercase, without accents and surrounding blanks. Also used to detect "vol" prefixes. */
    fun normalize(name: String): String =
        combiningMarks.replace(Normalizer.normalize(name.trim(), Normalizer.Form.NFD), "")
            .lowercase(Locale.ROOT)

    /** Key of a file or folder of the library. A change here reaches `sort_key` on the next scan. */
    fun sortKey(name: String): String = key(name, decimalPoint = AFTER_ANY_SUFFIX)

    /**
     * Key of a page inside a comic: decimals right after their integer (10, 10.5, 10_extra, 10a).
     * Progress is saved as a page number, so changing this order would move the reader to another page.
     */
    fun pageKey(name: String): String = key(name, decimalPoint = '.')

    private fun key(name: String, decimalPoint: Char): String {
        val normalized = normalize(DocumentFormats.withoutExtension(name.trim()))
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
                if (i + 1 < normalized.length && normalized[i] == '.' && normalized[i + 1] in '0'..'9') {
                    key.append(decimalPoint)
                    i++
                }
            } else {
                key.append(c)
                i++
            }
        }
        return key.toString()
    }

    private const val MAX_DIGITS = 99

    /**
     * Sorts after the letters of every script. Not U+FFFF, which would sort last too: SQLite may
     * read it back as another character, and every scan would then rewrite the row.
     */
    private const val AFTER_ANY_SUFFIX = '\uFFFD'
}
