package dev.tiago.tankoreader.render

import android.graphics.Bitmap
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

/** An open document. Not thread-safe for concurrent renders unless the implementation says so. */
interface RenderedDocument : Closeable {
    val pageCount: Int

    /** Renders page [index] (zero-based) scaled to [width] x [height] pixels. */
    suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap

    /** Releases the file descriptor and native resources. Safe to call more than once. */
    override fun close()
}

sealed class PageRendererException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class PasswordProtected(cause: Throwable? = null) : PageRendererException("Document is password protected", cause)
    class Corrupted(cause: Throwable? = null) : PageRendererException("Document is corrupted or unsupported", cause)
    class Unreadable(cause: Throwable? = null) : PageRendererException("Document could not be read", cause)
}
