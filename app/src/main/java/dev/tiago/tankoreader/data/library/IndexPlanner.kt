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

/** The series [folderId] is now in the folder [toUri]. */
data class SeriesMove(val folderId: Long, val fromUri: String, val toUri: String)

/** What a scan changes in Room. Writes are in parent-before-child order. */
data class IndexPlan(
    val folderWrites: List<PlannedFolder>,
    val documentWrites: List<PlannedDocument>,
    val folderIdsToDelete: List<Long>,
    val documentIdsToDelete: List<Long>,
    /** URIs of files gone from disk: their reading progress is discarded (AGENTS.md §4). */
    val removedDocumentUris: List<String>,
    /** Files that kept their content under another name or in another folder: their progress follows them (issues #66 and #83). */
    val renames: List<DocumentRename> = emptyList(),
    /** Series that went to another folder: their reading settings follow them (issue #83). */
    val seriesMoves: List<SeriesMove> = emptyList(),
    /** Folders where another series took the place of the one that was there: the settings under these URIs are not of the new one. */
    val replacedSeriesUris: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = folderWrites.isEmpty() && documentWrites.isEmpty() &&
            folderIdsToDelete.isEmpty() && documentIdsToDelete.isEmpty()

    companion object {
        /** One plan with the changes of all of them, so roots that exchange files are written together. */
        fun merge(plans: List<IndexPlan>) = IndexPlan(
            folderWrites = plans.flatMap { it.folderWrites },
            documentWrites = plans.flatMap { it.documentWrites },
            folderIdsToDelete = plans.flatMap { it.folderIdsToDelete },
            documentIdsToDelete = plans.flatMap { it.documentIdsToDelete },
            removedDocumentUris = plans.flatMap { it.removedDocumentUris },
            renames = plans.flatMap { it.renames },
            seriesMoves = plans.flatMap { it.seriesMoves },
            replacedSeriesUris = plans.flatMap { it.replacedSeriesUris },
        )
    }
}

/**
 * Incremental diff between what Room has for a root and what the scan found. Unchanged rows are not
 * written; a file whose size or last modified changed loses its cached page count. A file or series
 * that was renamed or moved keeps its row ([RenameMatcher]), also one that came from another root.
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

    /** The series in [found], for the [RenameMatcher]. */
    fun series(rootId: Long, found: List<ClassifiedFolder>): List<FoundSeries> = found.flatMap { folder ->
        val own = FoundSeries(rootId, folderUri(folder.key), folder.documents.map { FoundFile(documentUri(it.documentId), it) })
        listOf(own).filter { it.files.isNotEmpty() } + series(rootId, folder.children)
    }

    /**
     * [existingFolders] and [existingDocuments] are the rows of this root; [kept] may bring rows of
     * another one. [fingerprints]: by document URI, of the files [RenameMatcher.filesToRead] asked
     * for; null when the file could not be read.
     */
    fun plan(
        rootId: Long,
        found: List<ClassifiedFolder>,
        existingFolders: List<Folder>,
        existingDocuments: List<Document>,
        firstScan: Boolean,
        now: Long,
        fingerprints: Map<String, String?>,
        kept: Continuations,
    ): IndexPlan {
        val movedFolderIds = kept.movedSeries.values.mapTo(HashSet()) { it.id }
        // The folder left behind by a moved series is not its row any more, even if another one took its name.
        val foldersByUri = existingFolders.filter { it.id !in movedFolderIds && it.id !in kept.replacedSeries }.associateBy { it.documentUri } +
            kept.movedSeries
        val seriesMoves = mutableListOf<SeriesMove>()
        val renames = mutableListOf<DocumentRename>()
        val folderWrites = mutableListOf<PlannedFolder>()
        val documentWrites = mutableListOf<PlannedDocument>()
        val keptFolderIds = HashSet(movedFolderIds)
        val keptDocumentIds = kept.documents.values.mapTo(HashSet()) { it.id }

        fun visit(folder: ClassifiedFolder, parentUri: String?) {
            val uri = folderUri(folder.key)
            val existing = foldersByUri[uri]
            if (existing != null) keptFolderIds += existing.id
            kept.movedSeries[uri]?.let { seriesMoves += SeriesMove(it.id, it.documentUri, uri) }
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
                val old = kept.documents[docUri]
                val renamed = old != null && old.documentUri != docUri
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
                    pageCount = if (sameFile) old.pageCount else null,
                    addedAt = old?.addedAt ?: if (firstScan) 0 else now,
                    fingerprint = fingerprint ?: if (sameFile) old.fingerprint else null,
                    fingerprintFailed = if (docUri in fingerprints) fingerprint == null else sameFile && old.fingerprintFailed == true,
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
            folderIdsToDelete = existingFolders.filter { it.id !in keptFolderIds }.map { it.id },
            documentIdsToDelete = removedDocuments.map { it.id },
            removedDocumentUris = removedDocuments.map { it.documentUri },
            renames = renames,
            seriesMoves = seriesMoves,
            replacedSeriesUris = existingFolders.filter { it.id in kept.replacedSeries }.map { it.documentUri },
        )
    }
}
