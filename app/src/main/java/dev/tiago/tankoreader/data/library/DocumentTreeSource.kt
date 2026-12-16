package dev.tiago.tankoreader.data.library

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Lists a SAF document tree. Every call throws when the tree cannot be read (permission lost, card removed). */
interface DocumentTreeSource {
    /** The folder the tree points at (its document id, name and last modified). */
    fun treeRoot(treeUri: String): ScanEntry

    fun listChildren(treeUri: String, parentDocumentId: String): List<ScanEntry>
}

/** Thrown when a listing fails: the scan of that root is aborted and nothing is deleted. */
class TreeUnreadableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Walks a whole tree, one listing per folder. Hidden folders are not entered. */
class TreeWalker(private val source: DocumentTreeSource) {

    suspend fun walk(treeUri: String): ScannedFolder {
        val root = source.treeRoot(treeUri)
        return walk(treeUri, root, depth = 0)
    }

    private suspend fun walk(treeUri: String, folder: ScanEntry, depth: Int): ScannedFolder {
        currentCoroutineContext().ensureActive()
        val children = source.listChildren(treeUri, folder.documentId)
        val subfolders = if (depth >= MAX_DEPTH) {
            emptyList()
        } else {
            children.filter { it.isDirectory && !FolderClassifier.isHidden(it.name) }.map { walk(treeUri, it, depth + 1) }
        }
        return ScannedFolder(
            documentId = folder.documentId,
            name = folder.name,
            lastModified = folder.lastModified,
            folders = subfolders,
            files = children.filterNot { it.isDirectory },
        )
    }

    private companion object {
        /** Guards against provider loops; real libraries are 2–3 levels deep. */
        const val MAX_DEPTH = 24
    }
}
