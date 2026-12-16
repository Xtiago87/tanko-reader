package dev.tiago.tankoreader.domain.repository

import dev.tiago.tankoreader.domain.model.ReaderDocument

/**
 * Phase 4 contract. Owner: #14 (reader), bound in di/ReaderModule.kt.
 * The PDF itself is opened through [dev.tiago.tankoreader.render.PageRenderer].
 */
interface ReaderRepository {
    /** Chapter metadata, saved page and neighbours. Null if the document is no longer in the library. */
    suspend fun loadDocument(documentId: Long): ReaderDocument?

    /**
     * Saves the current page (zero-based) of [documentId], keyed by document and series URI.
     * Called on every page change, so it must be cheap (AGENTS.md §5). Also records [pageCount]
     * on the document when it was unknown.
     */
    suspend fun saveProgress(documentId: Long, page: Int, pageCount: Int)
}
