package dev.tiago.tankoreader.render.comic

import java.io.IOException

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
    /** Memory the decoder of a 7z or a RAR may ask for (its dictionary): up to half of the app's heap. */
    val maxDecoderBytes: Long = minOf(256L shl 20, Runtime.getRuntime().maxMemory() / 2),
)

/** A [ComicLimits] was reached. */
class ComicLimitException(message: String) : IOException(message)

/** Counts the bytes unpacked from one file and stops at the limits. */
internal class ByteBudget(private val limits: ComicLimits) {
    private var total = 0L

    /**
     * Unpacks [content] to the end, handing each block to [sink]. [isPage] applies the limit of a page.
     * [counted] is false when the entry was already read before and does not weigh on the total again.
     */
    fun drain(content: EntryContent, isPage: Boolean, counted: Boolean = true, sink: BlockSink) {
        var size = 0L
        content.unpackTo { block, offset, length ->
            size += length
            add(size, length, isPage, counted)
            sink.write(block, offset, length)
        }
    }

    private fun add(entrySize: Long, read: Int, isPage: Boolean, counted: Boolean) {
        if (isPage && entrySize > limits.maxPageBytes) throw ComicLimitException("Page over ${limits.maxPageBytes} bytes")
        if (!counted) return
        total += read
        if (total > limits.maxTotalBytes) throw ComicLimitException("Archive over ${limits.maxTotalBytes} bytes")
    }
}
