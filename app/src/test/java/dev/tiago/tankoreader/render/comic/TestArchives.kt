package dev.tiago.tankoreader.render.comic

import org.apache.commons.compress.archivers.sevenz.SevenZMethod
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.tar.TarConstants
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import java.io.ByteArrayOutputStream

/** An entry to write in a test archive. [link] makes it a symbolic link to that path. */
class TestEntry(val name: String, val bytes: ByteArray = name.toByteArray(), val link: String? = null)

/** Small archives made in memory, in the three formats, so every test runs against all of them. */
object TestArchives {

    fun entries(vararg names: String) = names.map { TestEntry(it) }

    fun write(format: ArchiveFormat, entries: List<TestEntry>): ByteArray = when (format) {
        ArchiveFormat.ZIP -> zip(entries)
        ArchiveFormat.TAR -> tar(entries)
        ArchiveFormat.SEVEN_Z -> sevenZ(entries)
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
                    TarArchiveEntry(entry.name, TarConstants.LF_SYMLINK).apply { linkName = entry.link }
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
}
