package dev.tiago.tankoreader.render.comic

import com.github.junrar.exception.WrongPasswordException
import dev.tiago.tankoreader.render.PageRendererException
import org.apache.commons.compress.PasswordRequiredException
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.channels.SeekableByteChannel
import java.util.BitSet

/**
 * The image files of a comic, in reading order. [read] and [close] must not run at the same time
 * (the document owns one thread for both). Failures are always [PageRendererException].
 */
interface ComicPages : Closeable {
    val pageCount: Int

    /** Suspends until page [index] can be [read] (a solid archive is unpacked in the background). */
    suspend fun prepare(index: Int)

    /** The image file of page [index]. Blocking. */
    fun read(index: Int): ByteArray

    /**
     * Called from any thread, before [close]: a [read] in progress gives up at the next block, with
     * [PageRendererException.Unreadable]. The file stays open until [close].
     */
    fun stop() = Unit

    override fun close()

    companion object {
        /** Reading the index of a 10 000-entry ZIP or TAR takes 1 to 5 MB. In a 7z, both compressed and not. RAR counts headers too ([openRar]). */
        private const val MAX_INDEX_BYTES = 16L shl 20

        /**
         * Opens the archive in [channel], which it owns from here on, even when this fails. Pages of
         * a sequential archive are unpacked into [cacheDir], a folder of this document alone, deleted on close,
         * as long as [disk] has room.
         */
        internal suspend fun open(
            channel: SeekableByteChannel,
            format: ArchiveFormat,
            cacheDir: File,
            disk: DiskReserve,
            limits: ComicLimits = ComicLimits(),
        ): ComicPages {
            var archive: ComicArchive? = null
            val comic = try {
                val index = IndexLimitChannel(channel, MAX_INDEX_BYTES)
                archive = when (format) {
                    ArchiveFormat.ZIP -> ZipComicArchive(index)
                    ArchiveFormat.TAR -> TarComicArchive(index)
                    ArchiveFormat.SEVEN_Z -> SevenZComicArchive(index, MAX_INDEX_BYTES, limits.maxDecoderBytes)
                    ArchiveFormat.RAR -> openRar(index, limits)
                }
                index.loadingIndex = false
                if (archive.entries.size > limits.maxEntries) throw ComicLimitException("${archive.entries.size} entries")
                val pages = pagesOf(archive.entries)
                if (pages.isEmpty()) throw IOException("No images in the archive")
                if (pages.any { archive.entries[it].isEncrypted }) throw PageRendererException.PasswordProtected()
                when (archive) {
                    is RandomAccessArchive -> RandomAccessPages(archive, pages, limits)
                    is SequentialArchive -> UnpackedPages(archive, pages, cacheDir, disk, limits)
                }
            } catch (e: Throwable) {
                runCatching { archive?.close() }
                runCatching { channel.close() }
                throw e.toDocumentError()
            }
            // From here on the worker of [UnpackedPages] uses the archive, and closes it.
            if (comic is UnpackedPages) comic.awaitFirst()
            return comic
        }

        /** Indexes of the entries that are pages, in reading order. */
        private fun pagesOf(entries: List<ArchiveEntry>): List<Int> =
            entries.indices
                .filter { entries[it].isRegularFile && PageNames.isPage(entries[it].name) }
                .sortedWith(compareBy(PageNames.comparator) { entries[it].name })
    }
}

/** ZIP, TAR and a RAR that is not solid: each page is unpacked in memory when asked for; nothing goes to the disk. */
private class RandomAccessPages(
    private val archive: RandomAccessArchive,
    private val pages: List<Int>,
    limits: ComicLimits,
) : ComicPages {
    private val budget = ByteBudget(limits)
    private val counted = BitSet()

    @Volatile private var stopped = false

    override val pageCount = pages.size

    override suspend fun prepare(index: Int) = Unit

    override fun read(index: Int): ByteArray = try {
        val out = ByteArrayOutputStream()
        budget.drain(archive.content(pages[index]), isPage = true, counted = !counted[index]) { block, offset, length ->
            if (stopped) throw IOException("Closed")
            out.write(block, offset, length)
        }
        counted.set(index)
        out.toByteArray()
    } catch (e: Exception) {
        // The libraries also answer broken files with unchecked exceptions.
        throw if (stopped) PageRendererException.Unreadable(e) else PageRendererException.PageFailed(e)
    } catch (e: OutOfMemoryError) {
        throw PageRendererException.OutOfMemory(e)
    }

    override fun stop() {
        stopped = true
    }

    override fun close() {
        runCatching { archive.close() }
    }
}

/** The whole file is not usable. Cancellation and errors that are not about the file pass through. */
internal fun Throwable.toDocumentError(): Throwable = when (this) {
    is PageRendererException, is kotlinx.coroutines.CancellationException -> this
    is PasswordRequiredException, is WrongPasswordException -> PageRendererException.PasswordProtected(this)
    is OutOfMemoryError -> PageRendererException.OutOfMemory(this)
    is NotEnoughSpaceException -> PageRendererException.NoSpace(this)
    is Exception -> PageRendererException.Corrupted(this)
    else -> this
}
