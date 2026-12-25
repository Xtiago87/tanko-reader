package dev.tiago.tankoreader.render.comic

import org.apache.commons.compress.archivers.sevenz.SevenZMethod
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.tar.TarConstants
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.LZMAOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/** An entry to write in a test archive. [link] makes it a symbolic link to that path, or a hard one if [hard] (TAR only). */
class TestEntry(val name: String, val bytes: ByteArray = name.toByteArray(), val link: String? = null, val hard: Boolean = false)

/** Small archives made in memory, in the three formats, so every test runs against all of them. */
object TestArchives {

    /** Nothing but the official program writes RAR: its files are in tools/fixtures. */
    val FORMATS = ArchiveFormat.entries - ArchiveFormat.RAR

    fun entries(vararg names: String) = names.map { TestEntry(it) }

    fun write(format: ArchiveFormat, entries: List<TestEntry>): ByteArray = when (format) {
        ArchiveFormat.ZIP -> zip(entries)
        ArchiveFormat.TAR -> tar(entries)
        ArchiveFormat.SEVEN_Z -> sevenZ(entries)
        ArchiveFormat.RAR -> error("Nothing here writes RAR")
    }

    private fun zip(entries: List<TestEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipArchiveOutputStream(out).use { zip ->
            for (entry in entries) {
                val header = ZipArchiveEntry(entry.name)
                if (entry.link != null) header.unixMode = 0xA1FF
                zip.putArchiveEntry(header)
                zip.write(entry.link?.toByteArray() ?: entry.bytes)
                zip.closeArchiveEntry()
            }
        }
        return out.toByteArray()
    }

    private fun tar(entries: List<TestEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        TarArchiveOutputStream(out).use { tar ->
            for (entry in entries) {
                val header = if (entry.link != null) {
                    TarArchiveEntry(entry.name, if (entry.hard) TarConstants.LF_LINK else TarConstants.LF_SYMLINK).apply { linkName = entry.link }
                } else {
                    TarArchiveEntry(entry.name, true).apply { size = entry.bytes.size.toLong() }
                }
                tar.putArchiveEntry(header)
                if (entry.link == null) tar.write(entry.bytes)
                tar.closeArchiveEntry()
            }
        }
        return out.toByteArray()
    }

    fun sevenZ(entries: List<TestEntry>, password: String? = null): ByteArray {
        val channel = SeekableInMemoryByteChannel()
        val file = if (password == null) SevenZOutputFile(channel) else SevenZOutputFile(channel, password.toCharArray())
        file.use { out ->
            out.setContentCompression(SevenZMethod.LZMA2)
            for (entry in entries) {
                val header = org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry().apply {
                    name = entry.name
                    if (entry.link != null) {
                        hasWindowsAttributes = true
                        windowsAttributes = (0xA1FF shl 16) or 0x8000
                    }
                }
                out.putArchiveEntry(header)
                out.write(entry.link?.toByteArray() ?: entry.bytes)
                out.closeArchiveEntry()
            }
        }
        return channel.array().copyOf(channel.size().toInt())
    }

    /**
     * [archive] (a 7z of [sevenZ], whose index is not compressed) with its index compressed, as 7-Zip
     * writes it. [declaredSize] replaces the unpacked size it declares; [encrypted] adds the cipher of
     * "encrypt file names" (without encrypting: nobody gets that far without the password).
     */
    fun packIndex(archive: ByteArray, declaredSize: Long? = null, encrypted: Boolean = false): ByteArray {
        val start = ByteBuffer.wrap(archive).order(ByteOrder.LITTLE_ENDIAN)
        val contentSize = start.getLong(12).toInt()
        val index = archive.copyOfRange(32 + contentSize, 32 + contentSize + start.getLong(20).toInt())

        val options = LZMA2Options()
        val packed = ByteArrayOutputStream()
        val lzma = LZMAOutputStream(packed, options, false)
        lzma.use { it.write(index) }

        val header = ByteBuffer.allocate(200).order(ByteOrder.LITTLE_ENDIAN)
        fun bytes(vararg values: Int) = values.forEach { header.put(it.toByte()) }
        // The longest form of a 7z number: 0xFF and eight bytes.
        fun number(value: Long) = header.put(0xFF.toByte()).putLong(value)
        bytes(0x17, 0x06) // encoded header, pack info
        number(contentSize.toLong())
        bytes(1, 0x09)
        number(packed.size().toLong())
        bytes(0x00, 0x07, 0x0B, 1, 0, if (encrypted) 2 else 1) // unpack info, one folder
        bytes(0x23, 3, 1, 1, 5, lzma.props)
        header.putInt(options.dictSize)
        if (encrypted) bytes(0x24, 6, 0xF1, 7, 1, 2, 0x13, 0, 0, 1) // AES, and its output goes to LZMA
        bytes(0x0C)
        number(declaredSize ?: index.size.toLong())
        if (encrypted) number(packed.size().toLong())
        bytes(0x00, 0x00)
        return withIndex(archive.copyOfRange(32, 32 + contentSize) + packed.toByteArray(), header.array().copyOf(header.position()))
    }

    /** A 7z with this [content] and [index], and the checksums right. */
    fun withIndex(content: ByteArray, index: ByteArray): ByteArray {
        fun crc(bytes: ByteArray) = CRC32().apply { update(bytes) }.value.toInt()
        val start = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
            .putLong(content.size.toLong()).putLong(index.size.toLong()).putInt(crc(index)).array()
        val signature = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .put(byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C, 0, 4)).putInt(crc(start)).array()
        return signature + start + content + index
    }
}

/** Every file under [folder]. Unlike `walk`, it accepts a folder that is deleted meanwhile. */
internal fun filesIn(folder: File): List<File> = folder.listFiles().orEmpty().flatMap { if (it.isDirectory) filesIn(it) else listOf(it) }
