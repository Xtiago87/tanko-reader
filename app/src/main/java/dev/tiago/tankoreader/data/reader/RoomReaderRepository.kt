package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.library.ChapterUnits
import dev.tiago.tankoreader.data.library.LooseSeries
import dev.tiago.tankoreader.domain.model.ChapterNeighbours
import dev.tiago.tankoreader.domain.model.ChapterRef
import dev.tiago.tankoreader.domain.model.FileVersion
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.reader.ChapterNavigation
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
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
    private val compute: CoroutineDispatcher = Dispatchers.Default,
    private val chapterOrder: Comparator<Document> = compareBy<Document> { it.sortKey }.thenBy { it.name },
    private val now: () -> Long,
) : ReaderRepository {

    @Inject constructor(store: ReaderStore) : this(store, now = System::currentTimeMillis)

    override suspend fun loadDocument(documentId: Long): ReaderDocument? = store.transaction {
        val document = store.document(documentId) ?: return@transaction null
        val series = store.folder(document.folderId) ?: return@transaction null
        val (previous, next) = neighbours(store.documentsOf(series.id), documentId)
        val progress = store.progress(document.documentUri)

        ReaderDocument(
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
            lastModified = document.lastModified,
        )
    }

    /**
     * Room reads the series again on any write to its table, such as each fingerprint a scan stores:
     * only what moves or renames a chapter is sorted, and never on the collector's (main) thread.
     */
    override fun observeNeighbours(documentId: Long): Flow<ChapterNeighbours> =
        store.observeSeriesOf(documentId)
            .distinctUntilChanged(::sameChapters)
            .filter { documents -> documents.any { it.id == documentId } }
            .map { neighbours(it, documentId) }
            .distinctUntilChanged()
            .flowOn(compute)

    private fun sameChapters(old: List<Document>, new: List<Document>): Boolean =
        old.size == new.size && old.indices.all { i ->
            old[i].id == new[i].id && old[i].sortKey == new[i].sortKey && old[i].name == new[i].name
        }

    /** Same chapter order and titles as the series screen (#12): natural order (sort_key, then name). */
    private fun neighbours(documents: List<Document>, documentId: Long): ChapterNeighbours {
        val chapters = documents
            .sortedWith(chapterOrder)
            .map { ChapterRef(documentId = it.id, title = ChapterUnits.title(it.name)) }
        val (previous, next) = ChapterNavigation.neighbours(chapters) { it.documentId == documentId }
        return ChapterNeighbours(previous, next, chapters.mapTo(HashSet()) { it.documentId })
    }

    override fun observeFile(documentId: Long): Flow<FileVersion> =
        store.observeSeriesOf(documentId)
            .mapNotNull { documents -> documents.firstOrNull { it.id == documentId } }
            .map { FileVersion(it.documentUri, it.sizeBytes, it.lastModified) }
            .distinctUntilChanged()

    override fun observeInLibrary(documentId: Long): Flow<Boolean> =
        store.observeDocumentExists(documentId).distinctUntilChanged()

    /**
     * The URIs are looked up and the page written in one transaction, never from what was known when
     * the chapter was opened: a scan may rename or delete the file meanwhile (#56, #66). If the scan
     * comes first, the page goes to the new URI or, for a deleted file, nowhere; if the page comes
     * first, the scan moves or deletes it with the rest. Three reads by unique key and one upsert.
     */
    override suspend fun saveProgress(documentId: Long, page: Int, pageCount: Int) {
        if (pageCount <= 0) return
        store.transaction {
            val document = store.document(documentId) ?: return@transaction
            val series = store.folder(document.folderId) ?: return@transaction
            // AGENTS.md §5: a finished chapter read again stays read (its saved progress is not
            // rolled back to an earlier page); a chapter in progress saves every page.
            if (store.progress(document.documentUri)?.isCompleted != true) {
                store.saveProgress(
                    ReadingProgress(
                        documentUri = document.documentUri,
                        seriesUri = series.documentUri,
                        page = page.coerceIn(0, pageCount - 1),
                        pageCount = pageCount,
                        updatedAt = now(),
                    ),
                )
            }
            if (document.pageCount != pageCount) store.setPageCount(documentId, pageCount)
        }
    }

    /** "Mangá/Lâmina do Vento" or "HQ/Capitã Aurora/Arco 1": the root's name, then each folder down to where the file is. */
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
