package dev.tiago.tankoreader.render.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.newRenderDispatcher
import dev.tiago.tankoreader.render.newWhiteBitmap
import dev.tiago.tankoreader.render.openForReading
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * [PageRenderer] backed by the platform's [android.graphics.pdf.PdfRenderer] (PDFium inside the
 * OS, no extra dependency). PdfRenderer is not thread-safe and allows only one open page at a time,
 * so every document owns a single render thread and all calls are funneled through it.
 */
class SystemPdfPageRenderer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PageRenderer {

    override suspend fun open(uri: Uri): RenderedDocument {
        val dispatcher = newRenderDispatcher("pdf-render")
        // Set on the render thread as soon as the document exists. If the caller is cancelled while
        // the PdfRenderer is being created, withContext throws on return and the result is lost:
        // the document is then closed here instead of leaking the file, the renderer and the thread.
        var created: SystemPdfDocument? = null
        return try {
            withContext(dispatcher) {
                val fd = context.openForReading(uri)
                val renderer = try {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) PdfCheckProvider.check(context, fd)
                    PdfRenderer(fd)
                } catch (e: SecurityException) {
                    fd.close()
                    throw PageRendererException.PasswordProtected(e)
                } catch (e: IOException) {
                    fd.close()
                    throw PageRendererException.Corrupted(e)
                } catch (e: IllegalArgumentException) {
                    fd.close()
                    throw PageRendererException.Corrupted(e)
                } catch (e: OutOfMemoryError) {
                    fd.close()
                    throw PageRendererException.OutOfMemory(e)
                }
                SystemPdfDocument(renderer, fd, dispatcher).also { created = it }
            }
        } catch (e: Throwable) {
            // Closing the document also shuts the dispatcher down (after its own cleanup task).
            created?.close() ?: dispatcher.close()
            throw e
        }
    }
}

private class SystemPdfDocument(
    private val renderer: PdfRenderer,
    private val fd: ParcelFileDescriptor,
    private val dispatcher: ExecutorCoroutineDispatcher,
) : RenderedDocument {

    override val pageCount: Int = renderer.pageCount

    // Touched only on the render thread.
    private val sizes = arrayOfNulls<PageSize>(pageCount)

    @Volatile private var closed = false

    override suspend fun pageSize(index: Int): PageSize = onRenderThread {
        checkIndex(index)
        sizes[index] ?: guarded(null) {
            renderer.openPage(index).use { page ->
                PageSize(page.width, page.height).also { sizes[index] = it }
            }
        }
    }

    override suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap = onRenderThread {
        checkIndex(index)
        // PdfRenderer draws over a transparent bitmap: pages without a background would come out black.
        val bitmap = newWhiteBitmap(width, height)
        guarded(bitmap) {
            renderer.openPage(index).use { page ->
                if (sizes[index] == null) sizes[index] = PageSize(page.width, page.height)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
        bitmap
    }

    override suspend fun renderRegion(
        index: Int,
        pageWidth: Int,
        pageHeight: Int,
        region: PageRegion,
    ): Bitmap = onRenderThread {
        checkIndex(index)
        if (pageWidth <= 0 || pageHeight <= 0) throw PageRendererException.PageFailed()
        val bitmap = newWhiteBitmap(region.width, region.height)
        guarded(bitmap) {
            renderer.openPage(index).use { page ->
                if (sizes[index] == null) sizes[index] = PageSize(page.width, page.height)
                // Maps page points to the scaled page, then shifts so the region starts at (0, 0).
                val transform = Matrix().apply {
                    setScale(pageWidth / page.width.toFloat(), pageHeight / page.height.toFloat())
                    postTranslate(-region.left.toFloat(), -region.top.toFloat())
                }
                page.render(bitmap, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
        bitmap
    }

    override fun close() {
        if (closed) return
        closed = true
        // Runs after any render already queued, so native resources are never freed mid-render.
        dispatcher.executor.execute {
            runCatching { renderer.close() }
            runCatching { fd.close() }
        }
        dispatcher.close()
    }

    /**
     * Runs [block] on the render thread. Checked before dispatching too: once closed, the executor
     * rejects new work, and a rejection would surface as a cancellation of the caller.
     */
    private suspend fun <T> onRenderThread(block: () -> T): T {
        checkOpen()
        return withContext(dispatcher) {
            checkOpen()
            block()
        }
    }

    private fun checkOpen() {
        if (closed) throw PageRendererException.Unreadable(IllegalStateException("Document is closed"))
    }

    private fun checkIndex(index: Int) {
        if (index !in 0 until pageCount) {
            throw PageRendererException.PageFailed(IndexOutOfBoundsException("Page $index of $pageCount"))
        }
    }

    /**
     * Runs a PdfRenderer call, turning its unchecked failures into [PageRendererException] and
     * recycling [bitmap] when the render did not finish (AGENTS.md §7: a bad page never crashes the app).
     */
    private inline fun <T> guarded(bitmap: Bitmap?, block: () -> T): T = try {
        block()
    } catch (e: IllegalArgumentException) {
        bitmap?.recycle()
        throw PageRendererException.PageFailed(e)
    } catch (e: IllegalStateException) {
        bitmap?.recycle()
        throw PageRendererException.PageFailed(e)
    } catch (e: OutOfMemoryError) {
        bitmap?.recycle()
        throw PageRendererException.OutOfMemory(e)
    }
}
