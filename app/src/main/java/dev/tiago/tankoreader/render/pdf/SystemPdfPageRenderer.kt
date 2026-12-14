package dev.tiago.tankoreader.render.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.core.graphics.createBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.RenderedDocument
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.Executors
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
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread({
                // Below the UI and RenderThread, so a render never steals a frame from a swipe.
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                runnable.run()
            }, "pdf-render")
        }
        val dispatcher = executor.asCoroutineDispatcher()
        return try {
            withContext(dispatcher) {
                val fd = openDescriptor(uri)
                val renderer = try {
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
                }
                SystemPdfDocument(renderer, fd, dispatcher)
            }
        } catch (e: Throwable) {
            dispatcher.close()
            throw e
        }
    }

    private fun openDescriptor(uri: Uri): ParcelFileDescriptor = try {
        context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw PageRendererException.Unreadable()
    } catch (e: FileNotFoundException) {
        throw PageRendererException.Unreadable(e)
    } catch (e: SecurityException) {
        throw PageRendererException.Unreadable(e)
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
        sizes[index] ?: renderer.openPage(index).use { page ->
            PageSize(page.width, page.height).also { sizes[index] = it }
        }
    }

    override suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap = onRenderThread {
        val bitmap = createWhiteBitmap(width, height)
        renderer.openPage(index).use { page ->
            if (sizes[index] == null) sizes[index] = PageSize(page.width, page.height)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
        bitmap
    }

    override suspend fun renderRegion(
        index: Int,
        pageWidth: Int,
        pageHeight: Int,
        region: PageRegion,
    ): Bitmap = onRenderThread {
        val bitmap = createWhiteBitmap(region.width, region.height)
        renderer.openPage(index).use { page ->
            if (sizes[index] == null) sizes[index] = PageSize(page.width, page.height)
            // Maps page points to the scaled page, then shifts so the region starts at (0, 0).
            val transform = Matrix().apply {
                setScale(pageWidth / page.width.toFloat(), pageHeight / page.height.toFloat())
                postTranslate(-region.left.toFloat(), -region.top.toFloat())
            }
            page.render(bitmap, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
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

    // PdfRenderer draws over a transparent bitmap: pages without a background would come out black.
    private fun createWhiteBitmap(width: Int, height: Int): Bitmap =
        createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1)).apply { eraseColor(Color.WHITE) }
}
