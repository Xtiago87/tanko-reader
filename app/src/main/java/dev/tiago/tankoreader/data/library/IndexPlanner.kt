package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder

/** URIs of the synthetic "Avulsos" series (decision 7): the parent folder URI plus a fragment no SAF URI has. */
object LooseSeries {
    private const val FRAGMENT = "#avulsos"

    fun uri(parentUri: String): String = parentUri + FRAGMENT

    fun isLoose(folderUri: String): Boolean = folderUri.endsWith(FRAGMENT)
}

/** A folder row to write. [row] has the existing id, or 0 when new. */
data class PlannedFolder(val row: Folder, val parentUri: String?)

/** A document row to write. [row] has the existing id, or 0 when new; its folder is [folderUri]. */
data class PlannedDocument(val row: Document, val folderUri: String)

/** What a scan changes in Room. Writes are in parent-before-child order. */
data class IndexPlan(
    val folderWrites: List<PlannedFolder>,
    val documentWrites: List<PlannedDocument>,
    val folderIdsToDelete: List<Long>,
    val documentIdsToDelete: List<Long>,
    /** URIs of files gone from disk: their reading progress is discarded (AGENTS.md §4). */
    val removedDocumentUris: List<String>,
) {
    val isEmpty: Boolean
        get() = folderWrites.isEmpty() && documentWrites.isEmpty() &&
            folderIdsToDelete.isEmpty() && documentIdsToDelete.isEmpty()
}

/**
 * Incremental diff between what Room has for a root and what the scan found. Unchanged rows are not
 * written; a file whose size or last modified changed loses its cached page count.
 *
 * - `folder.added_at`: real time when first found, also on the root's first scan (sort
 *   "Adicionados recentemente", decision 6).
 * - `document.added_at`: 0 on the root's first scan, real time when a rescan finds it (selo
 *   "NOVO", decision 3).
 */
class IndexPlanner(
    private val folderUri: (FolderKey) -> String,
    private val documentUri: (documentId: String) -> String,
) {

    fun plan(
        rootId: Long,
        found: List<ClassifiedFolder>,
        existingFolders: List<Folder>,
        existingDocuments: List<Document>,
        firstScan: Boolean,
        now: Long,
    ): IndexPlan {
        val foldersByUri = existingFolders.associateBy { it.documentUri }
        val documentsByUri = existingDocuments.associateBy { it.documentUri }
        val folderWrites = mutableListOf<PlannedFolder>()
        val documentWrites = mutableListOf<PlannedDocument>()
        val keptFolderUris = HashSet<String>()
        val keptDocumentUris = HashSet<String>()

        fun visit(folder: ClassifiedFolder, parentUri: String?) {
            val uri = folderUri(folder.key)
            keptFolderUris += uri
            val existing = foldersByUri[uri]
            // A new parent has no id yet, so its children are always written after it.
            val parentId = parentUri?.let { foldersByUri[it]?.id }
            val parentIsNew = parentUri != null && parentId == null
            val row = Folder(
                id = existing?.id ?: 0,
                rootId = rootId,
                parentId = parentId,
                documentUri = uri,
                name = folder.name,
                kind = folder.kind,
                sortKey = NaturalOrder.sortKey(folder.name),
                lastModified = folder.lastModified,
                addedAt = existing?.addedAt ?: now,
            )
            if (existing == null || parentIsNew || row != existing) folderWrites += PlannedFolder(row, parentUri)

            for (file in folder.documents) {
                val docUri = documentUri(file.documentId)
                keptDocumentUris += docUri
                val old = documentsByUri[docUri]
                val sameFile = old != null && old.sizeBytes == file.sizeBytes && old.lastModified == file.lastModified
                val doc = Document(
                    id = old?.id ?: 0,
                    folderId = existing?.id ?: 0,
                    documentUri = docUri,
                    name = file.name,
                    mimeType = file.mimeType,
                    sortKey = NaturalOrder.sortKey(file.name),
                    sizeBytes = file.sizeBytes,
                    lastModified = file.lastModified,
                    pageCount = if (sameFile) old?.pageCount else null,
                    addedAt = old?.addedAt ?: if (firstScan) 0 else now,
                )
                if (doc != old) {
                    documentWrites += PlannedDocument(doc, uri)
                }
            }
            folder.children.forEach { visit(it, uri) }
        }
        found.forEach { visit(it, parentUri = null) }

        val removedDocuments = existingDocuments.filter { it.documentUri !in keptDocumentUris }
        return IndexPlan(
            folderWrites = folderWrites,
            documentWrites = documentWrites,
            folderIdsToDelete = existingFolders.filter { it.documentUri !in keptFolderUris }.map { it.id },
            documentIdsToDelete = removedDocuments.map { it.id },
            removedDocumentUris = removedDocuments.map { it.documentUri },
        )
    }
}
