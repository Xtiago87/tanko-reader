package dev.tiago.tankoreader.render

import android.graphics.Bitmap
import android.net.Uri
import java.io.Closeable

/**
 * Rendering engine abstraction: one engine for PDF, one for comic archives (#72), chosen by
 * [FormatPageRenderer]. Callers depend only on this interface so an engine can be swapped or added
 * (EPUB, #73). Implementations must do their work off the main thread.
 */
interface PageRenderer {
    /** Opens [uri]. Throws [PageRendererException] for corrupted, password-protected or unreadable files. */
    suspend fun open(uri: Uri): RenderedDocument
}

/** An open document. Implementations serialize renders internally, so callers may call from any coroutine. */
interface RenderedDocument : Closeable {
    val pageCount: Int

    /** Intrinsic size of page [index] (zero-based), in PDF points or image pixels. Used to keep the aspect ratio. */
    suspend fun pageSize(index: Int): PageSize

    /**
     * Renders page [index] (zero-based) scaled to [width] x [height] pixels, on a white background.
     * Every failure surfaces as [PageRendererException] ([PageRendererException.PageFailed],
     * [PageRendererException.OutOfMemory]); nothing else escapes, so a bad page never crashes the app.
     */
    suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap

    /**
     * Renders only [region] of page [index] as if the whole page were scaled to
     * [pageWidth] x [pageHeight] pixels. The bitmap has the size of [region]. Used to re-render
     * the visible part of a zoomed page at screen resolution without allocating the full page.
     */
    suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: PageRegion): Bitmap

    /** Releases the file descriptor and native resources. Safe to call more than once. */
    override fun close()
}

/** Page size in PDF points (1/72 inch) or, in a comic, pixels of the image. Only the proportion matters. */
data class PageSize(val width: Int, val height: Int)

/** Pixel rectangle inside a scaled page. */
data class PageRegion(val left: Int, val top: Int, val width: Int, val height: Int)

sealed class PageRendererException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class PasswordProtected(cause: Throwable? = null) : PageRendererException("Document is password protected", cause)
    class Corrupted(cause: Throwable? = null) : PageRendererException("Document is corrupted or unsupported", cause)
    open class Unreadable(cause: Throwable? = null) : PageRendererException("Document could not be read", cause)

    /** The file is no longer in the folder it was found in: deleted, moved or renamed since the last scan. */
    class Missing(cause: Throwable? = null) : Unreadable(cause)

    /** One page could not be rendered (index out of range, invalid size, broken page): the document stays usable. */
    class PageFailed(cause: Throwable? = null) : PageRendererException("Page could not be rendered", cause)

    /** No room on the device for the temporary pages. The file is fine: opening it again later may work. */
    class NoSpace(cause: Throwable? = null) : PageRendererException("Not enough free space on the device", cause)

    /** Not enough memory for the bitmap. Callers should release cached pages and retry smaller. */
    class OutOfMemory(cause: Throwable? = null) : PageRendererException("Not enough memory to render the page", cause)
}
