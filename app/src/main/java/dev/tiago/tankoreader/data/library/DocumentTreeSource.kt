package dev.tiago.tankoreader.data.library

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Lists a SAF document tree. Every call throws when the tree cannot be read (permission lost, card removed). */
interface DocumentTreeSource {
    /** The folder the tree points at (its document id, name and last modified). */
    fun treeRoot(treeUri: String): ScanEntry

    /** One file, by its document URI. Also throws when it is not there any more. */
    fun document(documentUri: String): ScanEntry

    /** Throws [ListingIncompleteException] when the provider says that this is not everything. */
    fun listChildren(treeUri: String, parentDocumentId: String): List<ScanEntry>
}

/** The provider is still loading the folder or failed to: [partial] is what it has. Not a tree that cannot be read. */
class ListingIncompleteException(val partial: List<ScanEntry>) : Exception("Incomplete listing")

/** Thrown when a listing fails: the scan of that root is aborted and nothing is deleted. */
class TreeUnreadableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Walks a whole tree, one listing per folder. Hidden folders are not entered. For one walk only. */
class TreeWalker(private val source: DocumentTreeSource) {

    /** False when a folder was still loading or had an error: what is missing may still be there. */
    var isComplete = true
        private set

    suspend fun walk(treeUri: String): ScannedFolder {
        val root = source.treeRoot(treeUri)
        return walk(treeUri, root, depth = 0)
    }

    private suspend fun walk(treeUri: String, folder: ScanEntry, depth: Int): ScannedFolder {
        currentCoroutineContext().ensureActive()
        val children = list(treeUri, folder.documentId)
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

    private fun list(treeUri: String, documentId: String): List<ScanEntry> = try {
        source.listChildren(treeUri, documentId)
    } catch (e: ListingIncompleteException) {
        isComplete = false
        e.partial
    }

    private companion object {
        /** Guards against provider loops; real libraries are 2–3 levels deep. */
        private const val MAX_DEPTH = 24
    }
}
