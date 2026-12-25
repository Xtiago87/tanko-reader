package dev.tiago.tankoreader.render.comic

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarFile
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.Closeable
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel

/** An entry of an archive. [isRegularFile] is false for folders, links and devices, which are never read as pages. */
internal class ArchiveEntry(val name: String, val isRegularFile: Boolean, val isEncrypted: Boolean = false)

/** Takes the unpacked bytes, a block at a time. The array is reused: what is needed has to be copied. */
internal fun interface BlockSink {
    fun write(block: ByteArray, offset: Int, length: Int)
}

/**
 * What an entry unpacks to. Pushed to a [BlockSink] and not read from a stream, because junrar only
 * pushes; whatever the sink throws stops the unpacking and reaches the caller as it is.
 */
internal fun interface EntryContent {
    fun unpackTo(sink: BlockSink)
}

internal val NO_CONTENT = EntryContent { }

/** Unpacks [InputStream] to the end, without closing it. */
private fun InputStream.unpackTo(sink: BlockSink) {
    val buffer = ByteArray(BUFFER_BYTES)
    while (true) {
        val read = read(buffer)
        if (read < 0) return
        sink.write(buffer, 0, read)
    }
}

private const val BUFFER_BYTES = 64 * 1024

/** An open archive; closing it closes the file. Not thread-safe. */
internal sealed interface ComicArchive : Closeable {
    /** Every entry, in the order of the archive. */
    val entries: List<ArchiveEntry>
}

/** Any entry opens directly, without unpacking the ones before it (ZIP, TAR and most RAR files). */
internal interface RandomAccessArchive : ComicArchive {
    /** [index] in [entries]. */
    fun content(index: Int): EntryContent
}

/** Entries are compressed together ("solid", the default in 7z, an option in RAR): reaching one means unpacking all before it. */
internal interface SequentialArchive : ComicArchive {
    /** Unpacks the entries in order until [visit] returns false. The content is only valid during the call. */
    fun unpack(visit: (index: Int, content: EntryContent) -> Boolean)
}

internal class ZipComicArchive(channel: SeekableByteChannel) : RandomAccessArchive {
    // The local headers repeat the central directory: reading them all would only slow the opening down.
    private val zip: ZipFile = ZipFile.builder().setSeekableByteChannel(channel).setIgnoreLocalFileHeader(true).get()
    private val files: List<ZipArchiveEntry> = zip.entries.toList()

    override val entries = files.map {
        ArchiveEntry(
            name = it.name,
            isRegularFile = !it.isDirectory && !it.isUnixSymlink,
            isEncrypted = it.generalPurposeBit.usesEncryption(),
        )
    }

    override fun content(index: Int) = EntryContent { sink -> zip.getInputStream(files[index]).use { it.unpackTo(sink) } }
    override fun close() = zip.close()
}

internal class TarComicArchive(channel: SeekableByteChannel) : RandomAccessArchive {
    private val tar = TarFile(channel)
    private val files: List<TarArchiveEntry> = tar.entries

    override val entries = files.map {
        // isFile alone is true for links too.
        val special = it.isDirectory || it.isLink || it.isSymbolicLink || it.isBlockDevice || it.isCharacterDevice || it.isFIFO
        ArchiveEntry(it.name, isRegularFile = it.isFile && !special)
    }

    override fun content(index: Int) = EntryContent { sink -> tar.getInputStream(files[index]).use { it.unpackTo(sink) } }
    override fun close() = tar.close()
}

internal class SevenZComicArchive(channel: SeekableByteChannel, maxIndexBytes: Long, maxDecoderBytes: Long) : SequentialArchive {
    init {
        SevenZIndexSize.check(channel, maxIndexBytes)
        channel.position(0)
    }

    private val sevenZ: SevenZFile = SevenZFile.builder()
        .setSeekableByteChannel(channel)
        .setMaxMemoryLimitKiB((maxDecoderBytes / 1024).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        .setUseDefaultNameForUnnamedEntries(true)
        .get()

    override val entries = sevenZ.entries.map {
        ArchiveEntry(it.name.orEmpty(), isRegularFile = it.hasStream() && !it.isDirectory && !it.isAntiItem && !it.isUnixLink())
    }

    override fun unpack(visit: (index: Int, content: EntryContent) -> Boolean) {
        val current = object : InputStream() {
            override fun read(): Int = sevenZ.read()
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = sevenZ.read(buffer, offset, length)
        }
        for (index in entries.indices) {
            val entry = sevenZ.nextEntry ?: return
            if (!visit(index, if (entry.hasStream()) EntryContent(current::unpackTo) else NO_CONTENT)) return
        }
    }

    override fun close() = sevenZ.close()

    /** p7zip keeps the Unix mode in the high half of the Windows attributes. */
    private fun SevenZArchiveEntry.isUnixLink(): Boolean =
        hasWindowsAttributes && (windowsAttributes ushr 16) and UNIX_TYPE_MASK == UNIX_SYMLINK

    private companion object {
        const val UNIX_TYPE_MASK = 0xF000
        const val UNIX_SYMLINK = 0xA000
    }
}

/**
 * Caps what is read while the index of an archive is loaded: the libraries build it whole in memory,
 * so a fake index with millions of entries must stop before the count can be checked. The index of
 * a 7z may be compressed: what it unpacks to is limited by [SevenZIndexSize].
 */
internal class IndexLimitChannel(private val channel: SeekableByteChannel, private val maxBytes: Long) : SeekableByteChannel by channel {
    private var read = 0L

    /** From now on the content is read, which has its own limits ([ByteBudget]). */
    var loadingIndex = true

    override fun read(destination: ByteBuffer): Int {
        val count = channel.read(destination)
        if (loadingIndex && count > 0) {
            read += count
            if (read > maxBytes) throw ComicLimitException("Index over $maxBytes bytes")
        }
        return count
    }
}
