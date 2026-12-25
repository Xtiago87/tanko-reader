package dev.tiago.tankoreader.render.comic

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SeekableByteChannel

/**
 * The index of a 7z is usually compressed, and Commons Compress unpacks it whole in memory with no
 * limit. The size it unpacks to is declared in the clear, and the library reads no more than that,
 * so checking the declaration is enough. This reads only that far (7zFormat.txt in the LZMA SDK),
 * and only the form the programs write: one folder of simple coders. Anything else is refused.
 */
internal object SevenZIndexSize {

    /** Throws if the index is, or unpacks to, more than [maxBytes], or cannot be understood. */
    fun check(channel: SeekableByteChannel, maxBytes: Long) {
        val start = channel.read(at = 0, size = START_BYTES)
        val offset = start.getLong(OFFSET_AT)
        val size = start.getLong(SIZE_AT)
        if (offset < 0 || size <= 0 || offset > channel.size() - START_BYTES - size) throw IOException("7z index out of the file")
        limit(size, maxBytes)
        val kind = channel.read(at = START_BYTES + offset, size = 1).get().toInt()
        if (kind != ENCODED_HEADER) return // Not compressed: its size is the one above.
        val index = channel.read(at = START_BYTES + offset + 1, size = size.toInt() - 1)
        unpackedSizes(index).forEach { limit(it, maxBytes) }
    }

    private fun limit(size: Long, maxBytes: Long) {
        if (size < 0) throw IOException("Negative size in the 7z index")
        if (size > maxBytes) throw ComicLimitException("7z index of $size bytes")
    }

    /** What each coder of the compressed index says it puts out; the last of the chain is the index itself. */
    private fun unpackedSizes(index: ByteBuffer): List<Long> {
        index.expect(PACK_INFO)
        index.number() // position
        val streams = index.number()
        var section = index.byte()
        if (section == SIZE) {
            repeat(streams) { index.number() }
            section = index.byte()
        }
        if (section == CRC) {
            val allDefined = index.byte() != 0
            val defined = if (allDefined) streams else index.countBits(streams)
            repeat(defined) { index.skip(CRC_BYTES) }
            section = index.byte()
        }
        if (section != END) throw IOException("Unexpected $section in the 7z index")

        index.expect(UNPACK_INFO)
        index.expect(FOLDER)
        if (index.number() != 1L) throw IOException("7z index in more than one folder")
        index.expect(0) // not external
        val coders = index.number()
        repeat(coders) {
            val flags = index.byte()
            if (flags and (COMPLEX_CODER or ALTERNATIVE_CODERS) != 0) throw IOException("Unsupported coder in the 7z index")
            index.skip((flags and CODER_ID_SIZE).toLong())
            if (flags and CODER_PROPERTIES != 0) index.skip(index.number())
        }
        // Simple coders in a chain: each link is a pair, and the only packed stream is implied.
        repeat((coders - 1).coerceAtLeast(0)) {
            index.number()
            index.number()
        }
        index.expect(UNPACK_SIZES)
        return buildList { repeat(coders) { add(index.number()) } }
    }

    // Every step below consumes the buffer, so a count that lies ends with it.

    private inline fun repeat(times: Long, block: () -> Unit) {
        if (times < 0) throw IOException("Negative count in the 7z index")
        for (i in 0 until times) block()
    }

    private fun ByteBuffer.byte(): Int {
        if (!hasRemaining()) throw IOException("7z index cut short")
        return get().toInt() and 0xFF
    }

    private fun ByteBuffer.expect(value: Int) {
        val found = byte()
        if (found != value) throw IOException("Unexpected $found in the 7z index")
    }

    private fun ByteBuffer.skip(bytes: Long) {
        if (bytes !in 0..remaining()) throw IOException("7z index cut short")
        position(position() + bytes.toInt())
    }

    private fun ByteBuffer.countBits(bits: Long): Long {
        if (bits !in 0..remaining() * 8L) throw IOException("7z index cut short")
        var count = 0L
        var current = 0
        for (i in 0 until bits.toInt()) {
            if (i % 8 == 0) current = byte()
            if (current and (0x80 shr i % 8) != 0) count++
        }
        return count
    }

    /** A 7z number: the ones at the start of the first byte tell how many bytes follow, lowest first. */
    private fun ByteBuffer.number(): Long {
        val first = byte()
        val count = Integer.numberOfLeadingZeros(first.inv() and 0xFF) - 24
        var value = 0L
        for (i in 0 until count) value = value or (byte().toLong() shl 8 * i)
        val high = if (count < 7) first and (0x7F shr count) else 0
        return if (high == 0) value else value or (high.toLong() shl 8 * count)
    }

    private fun SeekableByteChannel.read(at: Long, size: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        position(at)
        while (buffer.hasRemaining()) if (read(buffer) < 0) throw IOException("7z cut short")
        buffer.flip()
        return buffer
    }

    /** Signature, version, checksum, then where the index is: offset, size and its checksum. */
    private const val START_BYTES = 32
    private const val OFFSET_AT = 12
    private const val SIZE_AT = 20
    private const val CRC_BYTES = 4L

    private const val END = 0x00
    private const val PACK_INFO = 0x06
    private const val UNPACK_INFO = 0x07
    private const val SIZE = 0x09
    private const val CRC = 0x0A
    private const val FOLDER = 0x0B
    private const val UNPACK_SIZES = 0x0C
    private const val ENCODED_HEADER = 0x17

    private const val CODER_ID_SIZE = 0x0F
    private const val COMPLEX_CODER = 0x10
    private const val CODER_PROPERTIES = 0x20
    private const val ALTERNATIVE_CODERS = 0x80
}
