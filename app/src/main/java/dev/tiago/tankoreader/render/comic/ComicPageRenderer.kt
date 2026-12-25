package dev.tiago.tankoreader.render.comic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.render.PageRegion
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.PageSize
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.newRenderDispatcher
import dev.tiago.tankoreader.render.newWhiteBitmap
import dev.tiago.tankoreader.render.openForReading
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Engine of the comic archives (CBZ, CBR, CB7 and CBT, #72): each image in the file is a page. */
@Singleton
class ComicPageRenderer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val disk: DiskReserve,
) {
    private val cache by lazy { UnpackCache(File(context.cacheDir, CACHE_FOLDER)) }

    suspend fun open(uri: Uri, format: ArchiveFormat): RenderedDocument {
        val dispatcher = newRenderDispatcher("comic-render")
        // As in the PDF engine: if the caller is cancelled meanwhile, the document is closed here.
        var created: ComicDocument? = null
        return try {
            withContext(dispatcher) {
                val channel = ParcelFileDescriptor.AutoCloseInputStream(context.openForReading(uri)).channel
                val pages = ComicPages.open(channel, format, cache.newDirectory(), disk)
                ComicDocument(pages, dispatcher).also { created = it }
            }
        } catch (e: Throwable) {
            created?.close() ?: dispatcher.close()
            throw e
        }
    }

    /** Deletes the temporary pages of a process that was killed while reading. Blocking. */
    fun deleteLeftovers() = cache.deleteLeftovers()

    private companion object {
        const val CACHE_FOLDER = "comics"
    }
}

private class ComicDocument(
    private val pages: ComicPages,
    private val dispatcher: ExecutorCoroutineDispatcher,
) : RenderedDocument {

    override val pageCount: Int = pages.pageCount

    // Touched only on the render thread.
    private val sizes = arrayOfNulls<PageSize>(pageCount)

    /** The last page read: its size, its render and its zoomed region are asked for one after the other. */
    private var lastIndex = -1
    private var lastBytes = ByteArray(0)

    @Volatile private var closed = false

    override suspend fun pageSize(index: Int): PageSize = onRenderThread(index) {
        sizes[index] ?: sizeOf(index, bytes(index))
    }

    override suspend fun renderPage(index: Int, width: Int, height: Int): Bitmap =
        render(index, width, height, PageRegion(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1)))

    override suspend fun renderRegion(index: Int, pageWidth: Int, pageHeight: Int, region: PageRegion): Bitmap =
        render(index, pageWidth, pageHeight, region)

    private suspend fun render(index: Int, pageWidth: Int, pageHeight: Int, region: PageRegion): Bitmap = onRenderThread(index) {
        val width = pageWidth.coerceAtLeast(1)
        val height = pageHeight.coerceAtLeast(1)
        val bytes = bytes(index)
        val size = sizeOf(index, bytes)
        val output = newWhiteBitmap(region.width, region.height)
        try {
            val source = PageSampling.sourceRegion(size, width, height, region)
            val part = decode(bytes, size, source, region)
            try {
                // Where the decoded pixels land in the output, which starts at the corner of the region.
                val scaleX = width / size.width.toFloat()
                val scaleY = height / size.height.toFloat()
                val target = RectF(
                    part.area.left * scaleX - region.left,
                    part.area.top * scaleY - region.top,
                    part.area.right * scaleX - region.left,
                    part.area.bottom * scaleY - region.top,
                )
                Canvas(output).drawBitmap(part.bitmap, null, target, Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
            } finally {
                part.bitmap.recycle()
            }
            output
        } catch (e: Throwable) {
            output.recycle()
            throw e
        }
    }

    /** [bitmap] shows the [area] of the image, in image pixels. */
    private class DecodedPart(val bitmap: Bitmap, val area: Rect)

    private fun decode(bytes: ByteArray, size: PageSize, source: PageRegion, output: PageRegion): DecodedPart {
        val whole = Rect(0, 0, size.width, size.height)
        val area = Rect(source.left, source.top, source.left + source.width, source.top + source.height)
        if (area != whole) {
            val options = options(PageSampling.sampleSize(area.width(), area.height(), output.width, output.height))
            regionDecoder(bytes)?.let { decoder ->
                try {
                    decoder.decodeRegion(area, options)?.let { return DecodedPart(it, area) }
                } finally {
                    decoder.recycle()
                }
            }
        }
        // The whole page, or a format without region decoding (GIF, BMP): then sampled for the size
        // the whole page would have, as sharp as the memory allows.
        val sample = PageSampling.sampleSize(
            size.width,
            size.height,
            (output.width.toLong() * size.width / source.width).coerceAtMost(size.width.toLong()).toInt(),
            (output.height.toLong() * size.height / source.height).coerceAtMost(size.height.toLong()).toInt(),
        )
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options(sample))
            ?: throw PageRendererException.PageFailed(IOException("Image could not be decoded"))
        return DecodedPart(bitmap, whole)
    }

    private fun regionDecoder(bytes: ByteArray): BitmapRegionDecoder? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BitmapRegionDecoder.newInstance(bytes, 0, bytes.size)
        } else {
            @Suppress("DEPRECATION")
            BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false)
        }
    } catch (_: IOException) {
        null
    }

    private fun options(sample: Int) = BitmapFactory.Options().apply { inSampleSize = sample }

    private fun bytes(index: Int): ByteArray {
        if (index != lastIndex) {
            lastBytes = ByteArray(0) // Two pages in memory at once would be one too many.
            lastIndex = -1
            lastBytes = pages.read(index)
            lastIndex = index
        }
        return lastBytes
    }

    /** Reads the header only, and refuses an image too large before a pixel of it is decoded. */
    private fun sizeOf(index: Int, bytes: ByteArray): PageSize = sizes[index] ?: run {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (!PageSampling.isAllowed(bounds.outWidth, bounds.outHeight)) {
            throw PageRendererException.PageFailed(IOException("Image of ${bounds.outWidth} x ${bounds.outHeight}"))
        }
        PageSize(bounds.outWidth, bounds.outHeight).also { sizes[index] = it }
    }

    override fun close() {
        if (closed) return
        closed = true
        pages.stop()
        // Runs after any render already queued, which now ends soon, so the file is never closed in the middle of one.
        dispatcher.executor.execute { pages.close() }
        dispatcher.close()
    }

    /**
     * Waits for the page (without holding the thread, so another page can be drawn or the wait
     * cancelled) and runs [block] on the render thread, turning its failures into [PageRendererException].
     */
    private suspend fun <T> onRenderThread(index: Int, block: () -> T): T {
        checkOpen()
        if (index !in 0 until pageCount) {
            throw PageRendererException.PageFailed(IndexOutOfBoundsException("Page $index of $pageCount"))
        }
        pages.prepare(index)
        checkOpen()
        return withContext(dispatcher) {
            checkOpen()
            try {
                block()
            } catch (e: PageRendererException) {
                throw e
            } catch (e: RuntimeException) {
                throw PageRendererException.PageFailed(e)
            } catch (e: OutOfMemoryError) {
                throw PageRendererException.OutOfMemory(e)
            }
        }
    }

    private fun checkOpen() {
        if (closed) throw PageRendererException.Unreadable(IllegalStateException("Document is closed"))
    }
}
