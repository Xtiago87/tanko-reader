package dev.tiago.tankoreader.render.comic

import java.io.IOException
import java.io.InputStream

/**
 * Protection against files made to exhaust memory, disk or time (zip bombs). Sizes are counted on
 * the bytes really unpacked, never on what the archive declares. Far above any real comic.
 */
data class ComicLimits(
    /** Entries of any kind, pages or not. */
    val maxEntries: Int = 10_000,
    /** One unpacked page (the image file, before it is decoded). */
    val maxPageBytes: Long = 64L shl 20,
    /** Everything unpacked from one file while it is open. */
    val maxTotalBytes: Long = 2L shl 30,
    /** Memory a 7z decoder may ask for (its dictionary): up to half of the app's heap. */
    val maxDecoderBytes: Long = minOf(256L shl 20, Runtime.getRuntime().maxMemory() / 2),
    /** Space the temporary pages of a 7z always leave free on the device. */
    val minFreeBytes: Long = 200L shl 20,
)

/** A [ComicLimits] was reached. */
class ComicLimitException(message: String) : IOException(message)

/** Counts the bytes unpacked from one file and stops at the limits. */
internal class ByteBudget(private val limits: ComicLimits) {
    private var total = 0L

    /**
     * Reads [input] to the end, handing each block to [sink]. [isPage] applies the limit of a page.
     * [counted] is false when the entry was already read before and does not weigh on the total again.
     */
    inline fun drain(input: InputStream, isPage: Boolean, counted: Boolean = true, sink: (ByteArray, Int) -> Unit) {
        val buffer = ByteArray(BUFFER_BYTES)
        var size = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return
            size += read
            add(size, read, isPage, counted)
            sink(buffer, read)
        }
    }

    fun add(entrySize: Long, read: Int, isPage: Boolean, counted: Boolean) {
        if (isPage && entrySize > limits.maxPageBytes) throw ComicLimitException("Page over ${limits.maxPageBytes} bytes")
        if (!counted) return
        total += read
        if (total > limits.maxTotalBytes) throw ComicLimitException("Archive over ${limits.maxTotalBytes} bytes")
    }

    companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
