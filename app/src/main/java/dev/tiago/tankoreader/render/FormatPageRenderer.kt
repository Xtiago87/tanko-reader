package dev.tiago.tankoreader.render

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.render.comic.ArchiveFormat
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * Opens each file with the engine of its format, told by the first bytes and not by the name (a
 * document URI does not have to end in one). What is not a comic archive goes to the PDF engine,
 * which reports an unknown file as corrupted.
 */
class FormatPageRenderer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val pdf: SystemPdfPageRenderer,
    private val comics: ComicPageRenderer,
) : PageRenderer {

    override suspend fun open(uri: Uri): RenderedDocument {
        val format = withContext(Dispatchers.IO) { ArchiveFormat.detect(head(uri)) }
        return if (format == null) pdf.open(uri) else comics.open(uri, format)
    }

    private fun head(uri: Uri): ByteArray = try {
        ParcelFileDescriptor.AutoCloseInputStream(context.openForReading(uri)).use { input ->
            val head = ByteArray(ArchiveFormat.HEAD_BYTES)
            var size = 0
            while (size < head.size) {
                val read = input.read(head, size, head.size - size)
                if (read < 0) break
                size += read
            }
            head.copyOf(size)
        }
    } catch (e: IOException) {
        throw PageRendererException.Unreadable(e)
    }
}
