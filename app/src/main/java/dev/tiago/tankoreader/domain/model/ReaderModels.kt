package dev.tiago.tankoreader.domain.model

/** Everything the reader needs to open a chapter (#14). The PDF itself is opened through PageRenderer. */
data class ReaderDocument(
    val documentId: Long,
    /** SAF document URI, passed to PageRenderer.open. */
    val uri: String,
    val seriesFolderId: Long,
    val seriesName: String,
    /** "Cap 47". */
    val chapterTitle: String,
    /** "cap 49.pdf" (error state, mockup 09b). */
    val fileName: String,
    /** "Mangá/Lâmina do Vento" (error state, mockup 09b). */
    val folderPath: String,
    val sizeBytes: Long,
    /** Zero-based page to open at (saved progress, or 0). Clamped by the reader once pageCount is known. */
    val startPage: Int,
    /** Next chapter in natural order; null on the last one. */
    val next: ChapterRef?,
    /** Previous chapter in natural order; null on the first one. */
    val previous: ChapterRef?,
    /** Last modified of the file when it was scanned; 0 when the provider does not say. */
    val lastModified: Long = 0,
) {
    /** The file this chapter is, as the last scan saw it. */
    val file: FileVersion get() = FileVersion(uri, sizeBytes, lastModified)
}

/** What is known of a file without reading it. Size and date are 0 when the provider does not say. */
data class FileVersion(val uri: String, val sizeBytes: Long, val lastModified: Long) {
    /** What one of the two does not know is not a difference. */
    fun matches(other: FileVersion): Boolean =
        uri == other.uri && same(sizeBytes, other.sizeBytes) && same(lastModified, other.lastModified)

    private fun same(a: Long, b: Long) = a == b || a <= 0 || b <= 0
}

/** The chapters around the open one. A scan can change them while it is being read. */
data class ChapterNeighbours(
    /** Null on the first chapter. */
    val previous: ChapterRef?,
    /** Null on the last chapter. */
    val next: ChapterRef?,
    /** The ids of every chapter now in the series: tells one that moved from one that is gone. */
    val chapters: Set<Long>,
)

/** Pointer to a neighbouring chapter ("Próximo: cap. 48"). */
data class ChapterRef(
    val documentId: Long,
    val title: String,
)
