package dev.tiago.tankoreader.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.legere.pdfiumandroid.api.Config
import io.legere.pdfiumandroid.api.PdfPasswordException
import io.legere.pdfiumandroid.suspend.PdfDocumentKt
import io.legere.pdfiumandroid.suspend.PdfPageKt
import io.legere.pdfiumandroid.suspend.PdfiumCoreKt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [PageRenderer] backed by PDFium through `io.legere:pdfiumandroid` (PdfiumAndroidKt).
 *
 * The binding serialises every native call behind one global lock and runs its suspend API on the
 * dispatcher given here, so renders never touch the main thread and never run concurrently inside
 * PDFium (which is not thread-safe).
 */
@Singleton
class PdfiumPageRenderer @Inject constructor(
    @ApplicationContext private val context: Context,
) : PageRenderer {

    private val core by lazy {
        // Each page is rasterised once into the prefetch window, so keeping closed pages open
        // (library default: 8) only holds decoded images in native memory. One is enough for the
        // zoom re-render of the page on screen.
        PdfiumCoreKt(Dispatchers.IO, Config(pageRetentionCount = PAGE_RETENTION))
    }

    override suspend fun open(uri: Uri): RenderedDocument = withContext(Dispatchers.IO) {
        val fd = try {
            context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw PageRendererException.Unreadable()
        } catch (e: FileNotFoundException) {
            throw PageRendererException.Unreadable(e)
        } catch (e: SecurityException) {
            throw PageRendererException.Unreadable(e)
        }
        try {
            // The document closes the descriptor when it is closed.
            val document = core.newDocument(fd)
            val pageCount = document.getPageCount()
            if (pageCount <= 0) {
                document.close()
                throw PageRendererException.Corrupted()
            }
            PdfiumDocument(document, fd, pageCount)
        } catch (e: PageRendererException) {
            fd.closeQuietly()
            throw e
        } catch (e: PdfPasswordException) {
            fd.closeQuietly()
            throw PageRendererException.PasswordProtected(e)
        } catch (e: IOException) {
            fd.closeQuietly()
            throw PageRendererException.Corrupted(e)
        }
    }
}

private const val PAGE_RETENTION = 1

private class PdfiumDocument(
    private val document: PdfDocumentKt,
    private val fd: ParcelFileDescriptor,
    override val pageCount: Int,
) : RenderedDocument {

    private val closed = AtomicBoolean(false)

    override suspend fun pageSize(index: Int): PageSize {
        checkIndex(index)
        // 72 dpi = PDF points; the size already reflects /Rotate.
        val size = document.getPageSize(index, POINTS_DPI)
        return PageSize(size.width.toFloat(), size.height.toFloat())
    }

    override suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap =
        render(index, width, height) { bitmap, page ->
            page.renderPageBitmap(
                bitmap = bitmap,
                startX = 0,
                startY = 0,
                drawSizeX = width,
                drawSizeY = height,
                renderAnnot = true,
                canvasColor = Color.WHITE,
                pageBackgroundColor = Color.WHITE,
            )
        }

    override suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: Rect): Bitmap =
        render(index, region.width(), region.height()) { bitmap, page ->
            // The page is laid out at pageWidth x pageHeight and shifted so that only [region]
            // falls inside the bitmap; PDFium clips the rest without rasterising it.
            page.renderPageBitmap(
                bitmap = bitmap,
                startX = -region.left,
                startY = -region.top,
                drawSizeX = pageWidth,
                drawSizeY = pageHeight,
                renderAnnot = true,
                canvasColor = Color.WHITE,
                pageBackgroundColor = Color.WHITE,
            )
        }

    private suspend fun render(
        index: Int,
        width: Int,
        height: Int,
        draw: suspend (Bitmap, PdfPageKt) -> Unit,
    ): Bitmap {
        checkIndex(index)
        require(width > 0 && height > 0) { "Invalid bitmap size ${width}x$height" }
        return withContext(Dispatchers.IO) {
            val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val page = document.openPage(index) ?: throw PageRendererException.Corrupted()
                page.use { draw(bitmap, it) }
                bitmap
            } catch (e: CancellationException) {
                bitmap.recycle()
                throw e
            } catch (e: PageRendererException) {
                bitmap.recycle()
                throw e
            } catch (e: IllegalStateException) {
                // Document closed while rendering, or a native failure reported by the binding.
                bitmap.recycle()
                throw PageRendererException.Corrupted(e)
            }
        }
    }

    private fun checkIndex(index: Int) {
        require(index in 0 until pageCount) { "Page $index out of 0 until $pageCount" }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        document.safeClose()
        fd.closeQuietly()
    }

    private companion object {
        const val POINTS_DPI = 72
    }
}

private fun ParcelFileDescriptor.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
        // Already closed by PDFium.
    }
}
