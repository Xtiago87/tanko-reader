package dev.tiago.tankoreader.render

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import java.io.Closeable

/**
 * Rendering engine abstraction. The implementation (system PdfRenderer vs PDFium) is chosen in
 * Phase 3; callers depend only on this interface so the engine can be swapped (and EPUB/CBZ added
 * later). Implementations must do their work off the main thread.
 */
interface PageRenderer {
    /** Opens [uri]. Throws [PageRendererException] for corrupted, password-protected or unreadable files. */
    suspend fun open(uri: Uri): RenderedDocument
}

/** Page size in PDF points (1/72 inch), already accounting for the page rotation. */
data class PageSize(val width: Float, val height: Float)

/** An open document. Not thread-safe for concurrent renders unless the implementation says so. */
interface RenderedDocument : Closeable {
    val pageCount: Int

    /** Size of page [index] (zero-based), cheap enough to call for every page before rendering it. */
    suspend fun pageSize(index: Int): PageSize

    /** Renders page [index] (zero-based) scaled to [width] x [height] pixels. */
    suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap

    /**
     * Renders only [region] of page [index], as if the whole page were scaled to
     * [pageWidth] x [pageHeight] pixels. The bitmap has the size of [region]. Used to re-render the
     * visible part of a zoomed page at full resolution without allocating the whole zoomed page.
     */
    suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: Rect): Bitmap

    /** Releases the file descriptor and native resources. Safe to call more than once. */
    override fun close()
}

sealed class PageRendererException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class PasswordProtected(cause: Throwable? = null) : PageRendererException("Document is password protected", cause)
    class Corrupted(cause: Throwable? = null) : PageRendererException("Document is corrupted or unsupported", cause)
    class Unreadable(cause: Throwable? = null) : PageRendererException("Document could not be read", cause)
}
