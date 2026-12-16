package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.FolderKind

/** One child returned by a folder listing (DocumentsContract columns only). */
data class ScanEntry(
    val documentId: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
) {
    val isDirectory: Boolean get() = mimeType == MIME_TYPE_DIR

    companion object {
        /** Same value as DocumentsContract.Document.MIME_TYPE_DIR (kept here so this file stays JVM-only). */
        const val MIME_TYPE_DIR = "vnd.android.document/directory"
    }
}

/** A folder as found on disk, with its whole subtree. */
data class ScannedFolder(
    val documentId: String,
    val name: String,
    val lastModified: Long,
    val folders: List<ScannedFolder>,
    val files: List<ScanEntry>,
)

/**
 * Identity of a library folder: its SAF document, or the "Avulsos" series of loose files that
 * sits next to the subfolders of [documentId] (decision 7 of docs/fase-4-contratos.md).
 */
data class FolderKey(val documentId: String, val loose: Boolean = false)

/** A folder kept in the library: a group with [children], or a series with [documents]. */
data class ClassifiedFolder(
    val key: FolderKey,
    val name: String,
    val lastModified: Long,
    val kind: FolderKind,
    /** Groups only. Natural order, "Avulsos" last. */
    val children: List<ClassifiedFolder> = emptyList(),
    /** Series only. Natural order. */
    val documents: List<ScanEntry> = emptyList(),
)

/**
 * Turns a scanned tree into groups and series (AGENTS.md §4.2–4.5, any depth), plus decision 7:
 * - a folder with subfolders is a group; a folder with only PDFs is a series;
 * - a folder with subfolders AND loose PDFs is a group whose loose PDFs become a series named
 *   [looseSeriesName] ("Avulsos"), always last;
 * - a root with only PDFs is itself a series named after the root; a root with subfolders and
 *   loose PDFs gets an "Avulsos" series at the end of the section.
 * Folders without any PDF at any depth, hidden entries (".nomedia", ".thumbnails") and
 * unsupported files are left out.
 */
class FolderClassifier(private val looseSeriesName: String) {

    /** Top-level items of a section. */
    fun classifyRoot(root: ScannedFolder): List<ClassifiedFolder> {
        val subfolders = classifyChildren(root)
        val documents = supportedFiles(root)
        return when {
            subfolders.isEmpty() && documents.isEmpty() -> emptyList()
            subfolders.isEmpty() -> listOf(series(FolderKey(root.documentId), root.name, root.lastModified, documents))
            documents.isEmpty() -> subfolders
            else -> subfolders + loose(root, documents)
        }
    }

    /** Null when the folder has no supported file at any depth. */
    fun classify(folder: ScannedFolder): ClassifiedFolder? {
        val subfolders = classifyChildren(folder)
        val documents = supportedFiles(folder)
        return when {
            subfolders.isNotEmpty() -> ClassifiedFolder(
                key = FolderKey(folder.documentId),
                name = folder.name,
                lastModified = folder.lastModified,
                kind = FolderKind.GROUP,
                children = if (documents.isEmpty()) subfolders else subfolders + loose(folder, documents),
            )
            documents.isNotEmpty() -> series(FolderKey(folder.documentId), folder.name, folder.lastModified, documents)
            else -> null
        }
    }

    private fun classifyChildren(folder: ScannedFolder): List<ClassifiedFolder> =
        folder.folders
            .filterNot { isHidden(it.name) }
            .mapNotNull(::classify)
            .sortedWith(compareBy(NaturalOrder.comparator) { it.name })

    private fun supportedFiles(folder: ScannedFolder): List<ScanEntry> =
        folder.files
            .filter { !it.isDirectory && !isHidden(it.name) && isSupported(it) }
            .sortedWith(compareBy(NaturalOrder.comparator) { it.name })

    private fun loose(parent: ScannedFolder, documents: List<ScanEntry>) =
        series(FolderKey(parent.documentId, loose = true), looseSeriesName, parent.lastModified, documents)

    private fun series(key: FolderKey, name: String, lastModified: Long, documents: List<ScanEntry>) =
        ClassifiedFolder(key = key, name = name, lastModified = lastModified, kind = FolderKind.SERIES, documents = documents)

    companion object {
        const val PDF_MIME = "application/pdf"

        /** Only PDF in the MVP; CBZ/EPUB (phase 2) would be added here. */
        fun isSupported(entry: ScanEntry): Boolean =
            entry.mimeType == PDF_MIME || entry.name.endsWith(".pdf", ignoreCase = true)

        fun isHidden(name: String): Boolean = name.startsWith(".")
    }
}
