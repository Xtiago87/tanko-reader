package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder

/** URIs of the synthetic "Avulsos" series (decision 7): the parent folder URI plus a fragment no SAF URI has. */
object LooseSeries {
    private const val FRAGMENT = "#avulsos"

    fun uri(parentUri: String): String = parentUri + FRAGMENT

    fun isLoose(folderUri: String): Boolean = folderUri.endsWith(FRAGMENT)

    /** URI of the folder on disk: the parent's for "Avulsos", [folderUri] itself otherwise. */
    fun physicalUri(folderUri: String): String = folderUri.removeSuffix(FRAGMENT)
}

/** A folder row to write. [row] has the existing id, or 0 when new. */
data class PlannedFolder(val row: Folder, val parentUri: String?)

/** A document row to write. [row] has the existing id, or 0 when new; its folder is [folderUri]. */
data class PlannedDocument(val row: Document, val folderUri: String)

/** Document [documentId] is now at [toUri], in the series [seriesUri]. */
data class DocumentRename(val documentId: Long, val fromUri: String, val toUri: String, val seriesUri: String)

/** What a scan changes in Room. Writes are in parent-before-child order. */
data class IndexPlan(
    val folderWrites: List<PlannedFolder>,
    val documentWrites: List<PlannedDocument>,
    val folderIdsToDelete: List<Long>,
    val documentIdsToDelete: List<Long>,
    /** URIs of files gone from disk: their reading progress is discarded (AGENTS.md §4). */
    val removedDocumentUris: List<String>,
    /** Files that kept their content under another name: their progress follows them (issue #66). */
    val renames: List<DocumentRename> = emptyList(),
) {
    val isEmpty: Boolean
        get() = folderWrites.isEmpty() && documentWrites.isEmpty() &&
            folderIdsToDelete.isEmpty() && documentIdsToDelete.isEmpty()
}

/**
 * Incremental diff between what Room has for a root and what the scan found. Unchanged rows are not
 * written; a file whose size or last modified changed loses its cached page count. A file renamed in
 * its folder keeps its row ([RenameMatcher]).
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

    /** Files that may be a renamed one: [plan] needs their fingerprints to tell. Usually none. */
    fun filesToRead(
        found: List<ClassifiedFolder>,
        existingFolders: List<Folder>,
        existingDocuments: List<Document>,
    ): List<FileToRead> = matchers(found, existingFolders, existingDocuments).flatMap { it.filesToRead() }

    /** One matcher per folder on disk: a series and the "Avulsos" of the same folder count as one. */
    private fun matchers(
        found: List<ClassifiedFolder>,
        existingFolders: List<Folder>,
        existingDocuments: List<Document>,
    ): List<RenameMatcher> {
        val files = HashMap<String, List<FoundFile>>()
        fun visit(folder: ClassifiedFolder) {
            if (folder.documents.isNotEmpty()) {
                files[LooseSeries.physicalUri(folderUri(folder.key))] = folder.documents.map { FoundFile(documentUri(it.documentId), it) }
            }
            folder.children.forEach(::visit)
        }
        found.forEach(::visit)
        val folderUris = existingFolders.associate { it.id to LooseSeries.physicalUri(it.documentUri) }
        // Some providers keep the URI of a file moved to another folder: it belongs where it is now.
        val foundIn = files.flatMap { (uri, documents) -> documents.map { it.uri to uri } }.toMap()
        val existing = existingDocuments.groupBy { foundIn[it.documentUri] ?: folderUris[it.folderId] }
        return files.map { (uri, documents) -> RenameMatcher(documents, existing[uri].orEmpty()) }
    }

    /** [fingerprints]: by document URI, of the files [filesToRead] asked for; null when the file could not be read. */
    fun plan(
        rootId: Long,
        found: List<ClassifiedFolder>,
        existingFolders: List<Folder>,
        existingDocuments: List<Document>,
        firstScan: Boolean,
        now: Long,
        fingerprints: Map<String, String?> = emptyMap(),
    ): IndexPlan {
        val foldersByUri = existingFolders.associateBy { it.documentUri }
        val matchedByUri = matchers(found, existingFolders, existingDocuments)
            .flatMap { it.match(fingerprints).entries }
            .associate { it.key to it.value }
        val renames = mutableListOf<DocumentRename>()
        val folderWrites = mutableListOf<PlannedFolder>()
        val documentWrites = mutableListOf<PlannedDocument>()
        val keptFolderUris = HashSet<String>()
        val keptDocumentIds = HashSet<Long>()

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
                val old = matchedByUri[docUri]
                val renamed = old != null && old.documentUri != docUri
                if (old != null) keptDocumentIds += old.id
                if (old != null && renamed) renames += DocumentRename(old.id, old.documentUri, docUri, seriesUri = uri)
                val fingerprint = fingerprints[docUri]
                val sameFile = old != null &&
                    (renamed || old.isSameVersion(file) || (fingerprint != null && fingerprint == old.fingerprint && old.sizeBytes == file.sizeBytes))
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
                    fingerprint = fingerprint ?: if (sameFile) old?.fingerprint else null,
                    fingerprintFailed = if (docUri in fingerprints) fingerprint == null else sameFile && old?.fingerprintFailed == true,
                )
                if (doc != old) {
                    documentWrites += PlannedDocument(doc, uri)
                }
            }
            folder.children.forEach { visit(it, uri) }
        }
        found.forEach { visit(it, parentUri = null) }

        val removedDocuments = existingDocuments.filter { it.id !in keptDocumentIds }
        return IndexPlan(
            folderWrites = folderWrites,
            documentWrites = documentWrites,
            folderIdsToDelete = existingFolders.filter { it.documentUri !in keptFolderUris }.map { it.id },
            documentIdsToDelete = removedDocuments.map { it.id },
            removedDocumentUris = removedDocuments.map { it.documentUri },
            renames = renames,
        )
    }
}
