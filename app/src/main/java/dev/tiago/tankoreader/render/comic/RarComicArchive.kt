package dev.tiago.tankoreader.render.comic

import com.github.junrar.Archive
import com.github.junrar.ArchiveOptions
import com.github.junrar.io.SeekableReadOnlyByteChannel
import com.github.junrar.rarfile.FileHeader
import com.github.junrar.rarfile.HostSystem
import com.github.junrar.RarFormat
import com.github.junrar.rarfile.rar5.Rar5BlockType
import com.github.junrar.rarfile.rar5.Rar5MainHeader
import com.github.junrar.volume.Volume
import com.github.junrar.volume.VolumeManager
import dev.tiago.tankoreader.render.PageRendererException
import java.io.Closeable
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel

/*
 * CBR (#72), read with junrar. Its license (assets/licenses/UnRAR.txt) allows reading RAR files, and
 * forbids using its code to make a program that writes them.
 */

/**
 * Opens a RAR4 or RAR5. A solid one is a [SequentialArchive], like a 7z. In the others each entry is
 * packed on its own, so they open any page directly, like a ZIP: nothing goes to the disk, a chapter
 * reopened at the last page does not wait for the ones before it, and a damaged page fails alone.
 */
internal fun openRar(channel: SeekableByteChannel, limits: ComicLimits): ComicArchive {
    val rar = RarFile(channel, limits)
    return try {
        rar.check()
        if (rar.isSolid) SolidRarArchive(rar) else SeparateRarArchive(rar)
    } catch (e: Throwable) {
        runCatching { rar.close() }
        throw e
    }
}

private class SeparateRarArchive(private val rar: RarFile) : RandomAccessArchive, Closeable by rar {
    override val entries = rar.entries
    override fun content(index: Int): EntryContent = rar.content(index)
}

private class SolidRarArchive(private val rar: RarFile) : SequentialArchive, Closeable by rar {
    override val entries = rar.entries

    override fun unpack(visit: (index: Int, content: EntryContent) -> Boolean) {
        for (index in entries.indices) if (!visit(index, rar.content(index))) return
    }
}

private class RarFile(private val channel: SeekableByteChannel, private val limits: ComicLimits) : Closeable {
    /**
     * junrar compares this with the text model of RAR4 (PPMd) and the window of RAR5 before allocating
     * them. For RAR5 it is only a second barrier: [check] is stricter, because it counts the copies.
     */
    private val maxDictionaryBytes =
        if (isRar5(channel)) limits.maxDecoderBytes else RarMemory.maxTextModel(limits.maxDecoderBytes)

    private val source = RarChannel(channel, maxHeaderReads = limits.maxEntries * READS_PER_HEADER)
    private val archive = Archive(OnlyVolume(source, channel.size()), ArchiveOptions.builder().maxDictionarySize(maxDictionaryBytes).build())
    private val files: List<FileHeader> = archive.fileHeaders

    init {
        source.loadingIndex = false
    }

    val entries = files.map {
        ArchiveEntry(it.fileName.orEmpty(), isRegularFile = !it.isDirectory && !it.isLink(), isEncrypted = it.isEncrypted)
    }

    /** If any entry says so: asked for one of these, junrar would unpack all before it, without any limit. */
    val isSolid = archive.mainHeader?.isSolid == true || files.any { it.isSolid }

    /** junrar opens what it can of a broken file. Here, pages missing without a warning are worse than an error. */
    fun check() {
        if (archive.isEncrypted) throw PageRendererException.PasswordProtected()
        if (files.size > limits.maxEntries) throw ComicLimitException("${files.size} entries")
        archive.headerFailures.firstOrNull()?.let { throw IOException("Broken header: ${it.reason}") }
        val headers = archive.headers
        val isPart = archive.mainHeader?.isMultiVolume == true || headers.any { it is Rar5MainHeader && it.isVolume } ||
            files.any { it.isSplitBefore || it.isSplitAfter }
        if (isPart) throw IOException("One part of a RAR in several")
        // RAR5 always ends with a mark. In RAR4 it is optional, but the content of the last file has to be there.
        val isCut = archive.format == RarFormat.RAR50 && headers.none { it is Rar5MainHeader && it.rar5Type == Rar5BlockType.ENDARC } ||
            files.any { !isInside(it.getDataStartOffset(false), it.fullPackSize, channel.size()) }
        if (isCut) throw IOException("Truncated")
        // An unknown size is valid: the content goes to the end of its data, and is counted as it comes out.
        if (files.any { !it.isUnpSizeUnknown && it.fullUnpackSize < 0 }) throw IOException("Impossible size")
        // Stored entries (method 0) have no window.
        files.firstOrNull { it.unpMethod.toInt() != 0 && !RarMemory.windowFits(it.rar5WinSize, limits.maxDecoderBytes) }
            ?.let { throw ComicLimitException("Dictionary of ${it.rar5WinSize} bytes") }
    }

    fun content(index: Int): EntryContent {
        val file = files[index]
        if (file.isDirectory && file.fullUnpackSize <= 0) return NO_CONTENT
        return EntryContent { sink -> unpack(file, sink) }
    }

    private fun unpack(file: FileHeader, sink: BlockSink) {
        var failure: Throwable? = null
        val output = object : OutputStream() {
            override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

            override fun write(block: ByteArray, offset: Int, length: Int) = try {
                sink.write(block, offset, length)
            } catch (e: Throwable) {
                failure = e
                throw e
            }
        }
        try {
            archive.extractFile(file, output)
        } catch (e: Exception) {
            // junrar wraps what the sink throws.
            throw failure ?: e
        }
    }

    override fun close() = archive.close()

    /** RAR5 says it in a record of its own; RAR4 only in the Unix mode, and the content is the path. */
    private fun FileHeader.isLink(): Boolean =
        redirection != null || !isRar5Container && hostOS == HostSystem.unix && fileAttr and UNIX_TYPE_MASK == UNIX_SYMLINK

    private companion object {
        /** RAR4 reads each header in up to three steps; twice that leaves room for blocks that are not files. */
        const val READS_PER_HEADER = 6
        const val UNIX_TYPE_MASK = 0xF000
        const val UNIX_SYMLINK = 0xA000
    }
}

/** The content is in a file of [length] bytes. Without adding: a false size could overflow and look small. */
internal fun isInside(start: Long, packedSize: Long, length: Long) = start in 0..length && packedSize in 0..length - start

/** The marker is "Rar!", 1A 07 and then 00 in RAR4, or 01 00 in RAR5. */
private fun isRar5(channel: SeekableByteChannel): Boolean {
    val marker = ByteBuffer.allocate(7)
    while (marker.hasRemaining()) if (channel.read(marker) < 0) break
    channel.position(0)
    return marker.get(6) == 1.toByte()
}

/** What junrar 8.1.2 has in memory at the worst moment, to compare with [ComicLimits.maxDecoderBytes]. */
internal object RarMemory {
    /** Size of the first allocation of a RAR5 window, however small the dictionary is. */
    private const val MIN_WINDOW = 256L shl 10

    /** The window of RAR4 has a fixed size. */
    private const val RAR4_WINDOW = 4L shl 20

    /**
     * The window of RAR5 starts small and doubles as it fills, up to [size]. At the last step there is
     * also the one before it: the largest power of two under [size], which RAR7 does not need to be one.
     */
    fun windowFits(size: Long, max: Long): Boolean {
        val window = maxOf(size, MIN_WINDOW)
        val before = if (window == MIN_WINDOW) 0 else java.lang.Long.highestOneBit(window - 1)
        // The second only runs with the window under max, so nothing here overflows.
        return window <= max && before <= max - window
    }

    /**
     * The largest text model of RAR4 (PPMd). It is allocated at once, but one of another size is created
     * with the old one still in memory, and so is the window of each file: two of each.
     */
    fun maxTextModel(max: Long): Long = ((max - 2 * RAR4_WINDOW) / 2).coerceAtLeast(1)
}

/** The file itself; the other parts of a RAR in several are never looked for. */
private class OnlyVolume(private val channel: RarChannel, private val length: Long) : VolumeManager {
    override fun nextVolume(archive: Archive, lastVolume: Volume?): Volume? = if (lastVolume != null) null else object : Volume {
        override fun getChannel() = this@OnlyVolume.channel
        override fun getLength() = this@OnlyVolume.length
        override fun getArchive() = archive
    }
}

/**
 * junrar keeps an object for every header, much bigger than in the file, and does not limit how many:
 * [maxHeaderReads] stops it while the index is loaded.
 */
private class RarChannel(private val channel: SeekableByteChannel, private val maxHeaderReads: Int) : SeekableReadOnlyByteChannel {
    private var headerReads = 0

    /** From now on the content is read. */
    var loadingIndex = true

    override fun getPosition(): Long = channel.position()

    override fun setPosition(pos: Long) {
        channel.position(pos)
    }

    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and 0xFF
    }

    override fun read(buffer: ByteArray, off: Int, count: Int): Int {
        if (loadingIndex && ++headerReads > maxHeaderReads) throw ComicLimitException("Over $maxHeaderReads reads for the index")
        return channel.read(ByteBuffer.wrap(buffer, off, count))
    }

    override fun readFully(buffer: ByteArray, count: Int): Int {
        var size = 0
        while (size < count) {
            val read = read(buffer, size, count - size)
            if (read < 0) return if (size == 0) -1 else size
            size += read
        }
        return size
    }

    override fun close() = channel.close()
}
