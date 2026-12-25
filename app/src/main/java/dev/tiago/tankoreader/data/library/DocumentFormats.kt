package dev.tiago.tankoreader.data.library

/** File formats the library lists (AGENTS.md §2), recognized by the end of the name in any case. */
object DocumentFormats {

    private const val PDF = ".pdf"
    private val EXTENSIONS = listOf(PDF, ".cbz", ".cbr", ".cb7", ".cbt")

    fun isSupported(fileName: String): Boolean = extensionOf(fileName) != null

    /** Any supported format but PDF: images in an archive. */
    fun isComic(fileName: String): Boolean = extensionOf(fileName).let { it != null && it != PDF }

    /** "Cap 10.5.cbz" -> "Cap 10.5". Only a supported extension is removed ("Cap 10.5" stays). */
    fun withoutExtension(fileName: String): String = fileName.dropLast(extensionOf(fileName)?.length ?: 0)

    /** Null when the name has no supported extension or is nothing but one. */
    private fun extensionOf(fileName: String): String? =
        EXTENSIONS.firstOrNull { fileName.endsWith(it, ignoreCase = true) && fileName.length > it.length }
}
