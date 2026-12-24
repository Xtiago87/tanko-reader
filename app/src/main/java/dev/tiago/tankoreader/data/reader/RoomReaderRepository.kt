package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.library.ChapterUnits
import dev.tiago.tankoreader.data.library.LooseSeries
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.reader.ChapterNavigation
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reader data over the library index of #12. Progress is saved with document_uri = the file's URI
 * and series_uri = the URI of its folder row (Document.folderId; "<parent>#avulsos" for loose PDFs),
 * the same keys the library reads progress by. No foreign key, so it
 * survives removing and re-adding a root (AGENTS.md §4.1b).
 */
@Singleton
class RoomReaderRepository internal constructor(
    private val store: ReaderStore,
    private val now: () -> Long,
) : ReaderRepository {

    @Inject constructor(store: ReaderStore) : this(store, System::currentTimeMillis)

    /**
     * What saveProgress needs, cached by loadDocument so a page change costs one read by primary key and one upsert.
     * [completed]: the chapter's last page was reached; it stays read while it is read again.
     */
    private data class SaveKeys(
        val documentUri: String,
        val seriesUri: String,
        val pageCount: Int?,
        val completed: Boolean,
    )

    private val keys = ConcurrentHashMap<Long, SaveKeys>()

    override suspend fun loadDocument(documentId: Long): ReaderDocument? {
        val document = store.document(documentId) ?: return null
        val series = store.folder(document.folderId) ?: return null
        // Same chapter order and titles as the series screen (#12): natural order (sort_key, then name).
        val chapters = store.documentsOf(series.id)
            .sortedWith(compareBy<Document> { it.sortKey }.thenBy { it.name })
            .map { ChapterRef(documentId = it.id, title = ChapterUnits.title(it.name)) }
        val (previous, next) = ChapterNavigation.neighbours(chapters) { it.documentId == documentId }
        val progress = store.progress(document.documentUri)
        keys[documentId] = SaveKeys(
            document.documentUri,
            series.documentUri,
            document.pageCount,
            completed = progress?.isCompleted == true,
        )

        return ReaderDocument(
            documentId = document.id,
            uri = document.documentUri,
            seriesFolderId = series.id,
            seriesName = series.name,
            chapterTitle = ChapterUnits.title(document.name),
            fileName = document.name,
            folderPath = folderPath(series.id, series.rootId),
            sizeBytes = document.sizeBytes,
            startPage = startPage(progress),
            next = next,
            previous = previous,
        )
    }

    override fun observeInLibrary(documentId: Long): Flow<Boolean> =
        store.observeDocumentExists(documentId).distinctUntilChanged()

    override suspend fun saveProgress(documentId: Long, page: Int, pageCount: Int) {
        if (pageCount <= 0) return
        // A scan may run while the chapter is open (#56): a renamed file has a new URI, a deleted one
        // must not get its progress back.
        val document = store.document(documentId) ?: return
        val saveKeys = keys[documentId]?.takeIf { it.documentUri == document.documentUri } ?: lookUpKeys(document) ?: return
        val progress = ReadingProgress(
            documentUri = saveKeys.documentUri,
            seriesUri = saveKeys.seriesUri,
            page = page.coerceIn(0, pageCount - 1),
            pageCount = pageCount,
            updatedAt = now(),
        )
        // AGENTS.md §5: a finished chapter read again stays read (its saved progress is not
        // rolled back to an earlier page); a chapter in progress saves every page.
        if (!saveKeys.completed) store.saveProgress(progress)
        var updated = saveKeys.copy(completed = saveKeys.completed || progress.isCompleted)
        if (saveKeys.pageCount != pageCount) {
            store.setPageCount(documentId, pageCount)
            updated = updated.copy(pageCount = pageCount)
        }
        if (updated != saveKeys) keys[documentId] = updated
    }

    private suspend fun lookUpKeys(document: Document): SaveKeys? {
        val series = store.folder(document.folderId) ?: return null
        val completed = store.progress(document.documentUri)?.isCompleted == true
        return SaveKeys(document.documentUri, series.documentUri, document.pageCount, completed)
            .also { keys[document.id] = it }
    }

    /** "Mangá/Kaiju" or "HQ/Demolidor/Arco X": the root's name, then each folder down to where the file is. */
    private suspend fun folderPath(seriesId: Long, rootId: Long): String {
        val names = ArrayDeque<String>()
        var folderId: Long? = seriesId
        var guard = 0
        while (folderId != null && guard++ < MAX_DEPTH) {
            val folder = store.folder(folderId) ?: break
            // "Avulsos" (loose PDFs) is not a real folder: the files live in its parent.
            if (!LooseSeries.isLoose(folder.documentUri)) names.addFirst(folder.name)
            folderId = folder.parentId
        }
        store.root(rootId)?.let { names.addFirst(it.displayName) }
        return names.joinToString("/")
    }

    private companion object {
        const val MAX_DEPTH = 64

        /**
         * AGENTS.md §5: a chapter in progress reopens at its saved page; a finished one (or one never
         * opened) at page 1. A finished chapter stays read while it is read again (see saveProgress).
         */
        fun startPage(progress: ReadingProgress?): Int = when {
            progress == null || progress.isCompleted -> 0
            else -> progress.page.coerceAtLeast(0)
        }
    }
}
