package dev.tiago.tankoreader.domain.repository

import dev.tiago.tankoreader.domain.model.ChapterNeighbours
import dev.tiago.tankoreader.domain.model.FileVersion
import dev.tiago.tankoreader.domain.model.ReaderDocument
import kotlinx.coroutines.flow.Flow

/**
 * Phase 4 contract. Owner: #14 (reader), bound in di/ReaderModule.kt.
 * The PDF itself is opened through [dev.tiago.tankoreader.render.PageRenderer].
 */
interface ReaderRepository {
    /** Chapter metadata, saved page and neighbours. Null if the document is no longer in the library. */
    suspend fun loadDocument(documentId: Long): ReaderDocument?

    /**
     * The chapters around [documentId], again each time a scan changes them (new order, files added,
     * removed or renamed). Nothing is emitted once the document itself is gone.
     */
    fun observeNeighbours(documentId: Long): Flow<ChapterNeighbours>

    /** The file of [documentId], again each time a scan changes it. Nothing is emitted once the document is gone. */
    fun observeFile(documentId: Long): Flow<FileVersion>

    /** False once a scan finds that the file is gone from its folder. A renamed file is still there (#66). */
    fun observeInLibrary(documentId: Long): Flow<Boolean>

    /**
     * Saves the current page (zero-based) of [documentId], keyed by document and series URI.
     * Called on every page change, so it must be cheap (AGENTS.md §5). Also records [pageCount]
     * on the document when it was unknown. Nothing is saved for a document no longer in the library.
     */
    suspend fun saveProgress(documentId: Long, page: Int, pageCount: Int)
}
