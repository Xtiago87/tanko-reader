package dev.tiago.tankoreader.data.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.core.net.toUri
import androidx.core.graphics.scale
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.domain.repository.CoverRepository
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.render.comic.NotEnoughSpaceException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Covers (AGENTS.md §4.7): first page of the first file of the series, rendered once through
 * [PageRenderer] and kept as a JPEG in `cacheDir/covers`. The file name hashes the document URI,
 * size and last modified, so replacing the first file produces a new cover. Decoded bitmaps of the
 * requested width are kept in a small memory cache; callers must not recycle them.
 */
@Singleton
class DiskCoverRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val documentDao: DocumentDao,
    private val renderer: PageRenderer,
    private val disk: DiskReserve,
) : CoverRepository {

    private val directory by lazy { File(context.cacheDir, DIRECTORY) }

    /**
     * Two queues, so a comic waiting for its turn never holds a PDF. Comics go one at a time: each
     * may need a good part of the memory (the page file, and the dictionary of a 7z or a RAR).
     */
    private val pdfGeneration = Semaphore(MAX_PARALLEL_PDFS)
    private val comicGeneration = Semaphore(MAX_PARALLEL_COMICS)
    private val keyLocks = ConcurrentHashMap<String, Mutex>()

    /** How many callers are making or reading the cover of each key: [deleteUnused] leaves its files alone. */
    private val inUse = ConcurrentHashMap<String, Int>()

    /** Keys whose file failed to render (corrupted, password): not retried until the app restarts. */
    private val failed = ConcurrentHashMap.newKeySet<String>()

    /** How many times each key came back [PageRendererException.Unreadable]. */
    private val unreadable = ConcurrentHashMap<String, Int>()

    private val memory = object : LruCache<String, Bitmap>(MEMORY_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    override suspend fun cover(seriesFolderId: Long, maxWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val first = documentDao.getByFolder(seriesFolderId)
            .minWithOrNull(coverOrder)
            ?: return@withContext null
        val key = keyOf(first)
        val width = maxWidthPx.coerceIn(1, COVER_WIDTH_PX)
        memory.get("$key@$width")?.let { return@withContext it }
        if (key in failed) return@withContext null

        inUse.merge(key, 1, Int::plus)
        try {
            val file = File(directory, "$key.jpg")
            if (!file.exists()) {
                keyLocks.getOrPut(key) { Mutex() }.withLock {
                    val generation = if (DocumentFormats.isComic(first.name)) comicGeneration else pdfGeneration
                    if (!file.exists() && key !in failed) generation.withPermit { generate(first, key, file) }
                }
            }
            if (!file.exists()) return@withContext null
            decode(file, width)?.also { memory.put("$key@$width", it) }
        } finally {
            inUse.computeIfPresent(key) { _, users -> (users - 1).takeIf { it > 0 } }
        }
    }

    /**
     * Deletes the covers that no series uses any more (#57), given every [documents] of the library:
     * the caller must have read all of them, and no scan may be writing meanwhile.
     */
    suspend fun deleteUnused(documents: List<Document>) = withContext(Dispatchers.IO) {
        val used = documents.groupBy { it.folderId }.values.mapTo(HashSet()) { "${keyOf(it.minWith(coverOrder))}.jpg" }
        for (file in directory.listFiles().orEmpty()) {
            ensureActive()
            if (file.name in used) continue
            // Atomic with the count in cover(): the file stays while its cover is being made or read.
            inUse.compute(file.nameWithoutExtension) { _, users -> users.also { if (it == null) file.delete() } }
        }
    }

    private suspend fun generate(document: Document, key: String, file: File) {
        try {
            renderer.open(document.documentUri.toUri()).use { opened ->
                if (opened.pageCount == 0) {
                    failed += key
                    return
                }
                val frame = CoverFrame.of(opened.pageSize(0), COVER_WIDTH_PX)
                val bitmap = opened.renderRegion(0, COVER_WIDTH_PX, frame.pageHeight, frame.visible)
                val saved = try {
                    save(bitmap, File(directory, "$key.tmp"), file)
                } finally {
                    bitmap.recycle()
                }
                if (!saved) Log.w(TAG, "Cover of ${document.documentUri} not saved for now")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PageRendererException.NoSpace) {
            logTemporary(document, e)
        } catch (e: NotEnoughSpaceException) {
            logTemporary(document, e)
        } catch (e: PageRendererException.OutOfMemory) {
            logTemporary(document, e)
        } catch (e: PageRendererException.Unreadable) {
            // Often not the file (its check failed on Android 8, the card is out), but it may be: a few tries only.
            logTemporary(document, e)
            if (unreadable.merge(key, 1, Int::plus)!! >= MAX_UNREADABLE) failed += key
        } catch (e: Exception) {
            // Corrupted or password-protected file: the UI shows the cover placeholder.
            Log.w(TAG, "No cover for ${document.documentUri}", e)
            failed += key
        }
    }

    /** False if the cover was not saved: compress hides the error of the write, and renameTo has none. */
    private fun save(bitmap: Bitmap, tmp: File, file: File): Boolean = try {
        disk.createFolder(directory)
        disk.create(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) } && tmp.renameTo(file)
    } finally {
        tmp.delete() // Already gone if it became the cover.
    }

    /** Not a problem of the file: tried again the next time the cover is asked for. */
    private fun logTemporary(document: Document, e: Exception) {
        Log.w(TAG, "No cover for ${document.documentUri} for now", e)
    }

    private fun decode(file: File, maxWidth: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) {
            file.delete()
            return null
        }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        if (bitmap.width <= maxWidth) return bitmap
        val scaled = bitmap.scale(maxWidth, (bitmap.height.toLong() * maxWidth / bitmap.width).toInt().coerceAtLeast(1))
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun keyOf(document: Document): String {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("${document.documentUri}|${document.sizeBytes}|${document.lastModified}".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TAG = "Covers"
        const val DIRECTORY = "covers"

        /** The cover of a series is the one of its first file. */
        val coverOrder: Comparator<Document> = compareBy<Document> { it.sortKey }.thenBy { it.name }

        /** Wide enough for the large cover on a tablet; smaller requests are downsampled. */
        const val COVER_WIDTH_PX = 720
        const val JPEG_QUALITY = 88
        const val MAX_PARALLEL_PDFS = 2
        const val MAX_PARALLEL_COMICS = 1
        const val MAX_UNREADABLE = 3
        const val MEMORY_CACHE_BYTES = 24 * 1024 * 1024
    }
}
