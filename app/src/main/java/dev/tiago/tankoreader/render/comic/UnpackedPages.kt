package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRendererException
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.concurrent.thread

/**
 * Pages of a [SequentialArchive]: a background thread unpacks the archive once, in order, into
 * [directory], and each page can be read as soon as it is there. Files are named by position, never
 * by the name in the archive. A limit, a full [disk] or a broken block stops the unpacking: the
 * pages already there keep working and the others fail, until the file is opened again.
 */
internal class UnpackedPages(
    private val archive: SequentialArchive,
    pages: List<Int>,
    private val directory: File,
    private val disk: DiskReserve,
    private val limits: ComicLimits,
) : ComicPages {

    override val pageCount = pages.size

    private val ready = List(pageCount) { CompletableDeferred<File>() }

    /** Completed by the first page unpacked, whichever it is: before that the file may still prove unusable. */
    private val first = CompletableDeferred<Unit>()
    private val pageOfEntry = pages.withIndex().associate { (page, entry) -> entry to page }

    @Volatile private var closed = false

    /** The worker will not touch [directory] any more. Guarded by this object's lock. */
    private var finished = false

    init {
        // Last: the thread uses everything above.
        thread(name = "comic-unpack", isDaemon = true, priority = Thread.MIN_PRIORITY) { unpack() }
    }

    suspend fun awaitFirst() = try {
        first.await()
    } catch (e: Throwable) {
        close()
        throw e
    }

    override suspend fun prepare(index: Int) {
        ready[index].await()
    }

    override fun read(index: Int): ByteArray = try {
        File(directory, fileName(index)).readBytes()
    } catch (e: IOException) {
        // The system may clear the cache folder at any time.
        throw PageRendererException.PageFailed(e)
    } catch (e: OutOfMemoryError) {
        throw PageRendererException.OutOfMemory(e)
    }

    /** Returns at once: a worker still running notices, closes the archive and deletes the files. */
    override fun close() {
        closed = true
        synchronized(this) { if (finished) directory.deleteRecursively() }
    }

    private fun unpack() {
        var failure: Throwable? = null
        try {
            disk.createFolder(directory)
            unpackPages()
        } catch (e: Exception) {
            failure = e
        } catch (e: OutOfMemoryError) {
            failure = e
        }
        runCatching { archive.close() }
        val missing = failure ?: IOException("Page not found in the archive")
        first.completeExceptionally(missing.toDocumentError())
        val pageError = when (missing) {
            is NotEnoughSpaceException -> PageRendererException.NoSpace(missing)
            is OutOfMemoryError -> PageRendererException.OutOfMemory(missing)
            else -> PageRendererException.PageFailed(missing)
        }
        ready.forEach { it.completeExceptionally(pageError) }
        synchronized(this) {
            finished = true
            if (closed) directory.deleteRecursively()
        }
    }

    private fun unpackPages() {
        val budget = ByteBudget(limits)
        var left = pageCount
        archive.unpack { entry, content ->
            val page = pageOfEntry[entry]
            if (page == null) {
                // Unpacked anyway to reach what comes after it, so it counts.
                budget.drain(content, isPage = false) { _, _ -> checkOpen() }
            } else {
                val file = write(page, content, budget)
                ready[page].complete(file)
                first.complete(Unit)
                left--
            }
            left > 0
        }
    }

    private fun write(page: Int, content: InputStream, budget: ByteBudget): File {
        val file = File(directory, fileName(page))
        try {
            disk.create(file).use { out ->
                budget.drain(content, isPage = true) { block, size ->
                    checkOpen()
                    disk.write(directory, size) { out.write(block, 0, size) }
                }
            }
        } catch (e: Throwable) {
            file.delete() // Half a page is of no use, and takes space from the other documents.
            throw e
        }
        return file
    }

    private fun checkOpen() {
        if (closed) throw IOException("Closed")
    }

    private fun fileName(page: Int) = page.toString().padStart(5, '0')
}
