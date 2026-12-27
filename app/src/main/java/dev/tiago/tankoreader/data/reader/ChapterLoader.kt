package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.library.DocumentTreeSource
import dev.tiago.tankoreader.domain.model.FileVersion
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** A chapter about to be opened. */
data class LoadedChapter(
    val document: ReaderDocument,
    /** The file at [document]'s URI now; null when it could not be seen. */
    val onDisk: FileVersion?,
    /** A scan has just found that the chapter is gone. */
    val isGone: Boolean = false,
) {
    /** The file is the one the library knows as this chapter, so its pages may be saved. */
    val isConfirmed: Boolean get() = onDisk != null && onDisk.matches(document.file)
}

/**
 * Finds the file of a chapter (issue #108). After files are renamed, and until a scan ends, the URI in
 * the library may be of another chapter's file, and its pages would be saved in this one. One query
 * tells: a file with the size and date of the last scan opens at once, even during a scan. Otherwise
 * the scan comes first and the chapter is read from the library again.
 *
 * What a scan did is never asked, only whether file and library agree after it. When they do not (it
 * failed, the folder cannot be read, it took more than [MAX_WAIT_MS]), the chapter is returned as it
 * is, not confirmed.
 */
class ChapterLoader internal constructor(
    private val repository: ReaderRepository,
    private val scanner: LibraryScanner,
    private val source: DocumentTreeSource,
    private val io: CoroutineDispatcher,
) {
    @Inject constructor(repository: ReaderRepository, scanner: LibraryScanner, source: DocumentTreeSource) :
        this(repository, scanner, source, Dispatchers.IO)

    /** Null if the document is not in the library. */
    suspend fun load(documentId: Long): LoadedChapter? {
        var chapter = check(repository.loadDocument(documentId) ?: return null)
        if (chapter.isConfirmed) return chapter

        suspend fun reload() {
            val document = repository.loadDocument(documentId)
            chapter = if (document == null) chapter.copy(isGone = true) else check(document)
        }
        withTimeoutOrNull(MAX_WAIT_MS) {
            if (scanner.awaitPendingScan()) reload()
            // Another file is there and no scan has seen it. A missing one is not looked for: it opens the error screen.
            if (!chapter.isGone && !chapter.isConfirmed && chapter.onDisk != null) {
                scanner.requestScan(null)
                scanner.awaitPendingScan()
                reload()
            }
        }
        return chapter
    }

    /**
     * For a [chapter] that opened: asks the provider what file that is until it answers. If it is not
     * the one the library knows, a scan is asked for, as [load] would have done.
     */
    suspend fun identify(chapter: LoadedChapter): LoadedChapter {
        if (chapter.onDisk != null) return chapter
        var wait = FIRST_RETRY_MS
        while (true) {
            val known = check(chapter.document)
            if (known.onDisk != null) {
                if (!known.isConfirmed) scanner.requestScan(null)
                return known
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(MAX_RETRY_MS)
        }
    }

    /** Returns when the library says that the file in the [identified] chapter is this chapter's; never, if it is another one's. */
    suspend fun awaitConfirmed(identified: LoadedChapter) {
        val file = checkNotNull(identified.onDisk)
        repository.observeFile(identified.document.documentId).first { it.matches(file) }
    }

    private suspend fun check(document: ReaderDocument): LoadedChapter = withContext(io) {
        val onDisk = try {
            source.document(document.uri).let { FileVersion(document.uri, it.sizeBytes, it.lastModified) }
        } catch (_: Exception) {
            // Gone, no permission, or whatever else a provider answers. Nothing here suspends, so no cancellation is lost.
            null
        }
        LoadedChapter(document, onDisk)
    }

    internal companion object {
        /** Renaming 1,500 files takes a scan about a second; past this the user reads without saving. */
        const val MAX_WAIT_MS = 10_000L

        const val FIRST_RETRY_MS = 500L
        const val MAX_RETRY_MS = 5_000L
    }
}
