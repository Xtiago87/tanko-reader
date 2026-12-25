package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.data.library.NaturalOrder

/**
 * Which entries of an archive are pages, and their order. Names are only compared, never used as a
 * path: "../1.jpg" is a page like any other and is not written anywhere under that name.
 */
object PageNames {

    /** What [android.graphics.BitmapFactory] decodes on every supported Android version. */
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    /** Resource folder that macOS adds to ZIPs. */
    private const val MAC_FOLDER = "__MACOSX"

    fun isPage(name: String): Boolean {
        val segments = segments(name)
        val file = segments.lastOrNull() ?: return false
        if (segments.any { it == MAC_FOLDER || it.startsWith(".") }) return false
        return name.last() != '/' && file.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
    }

    /** Natural order folder by folder: all of "Cap 2/" before "Cap 10/". */
    val comparator: Comparator<String> = Comparator<String> { a, b -> compareSegments(sortKeys(a), sortKeys(b)) }.thenBy { it }

    /** "a/./b.jpg" -> ["a", "b.jpg"]. Some Windows tools write "\". */
    private fun segments(name: String): List<String> =
        name.split('/', '\\').filter { it.isNotEmpty() && it != "." && it != ".." }

    private fun sortKeys(name: String): List<String> {
        val segments = segments(name)
        // Without the extension, or "10.jpg" would come after "10.5.jpg" (see NaturalOrder).
        return segments.mapIndexed { i, segment ->
            NaturalOrder.sortKey(if (i == segments.lastIndex) segment.substringBeforeLast('.') else segment)
        }
    }

    private fun compareSegments(a: List<String>, b: List<String>): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            val order = a[i].compareTo(b[i])
            if (order != 0) return order
        }
        return a.size.compareTo(b.size)
    }
}
