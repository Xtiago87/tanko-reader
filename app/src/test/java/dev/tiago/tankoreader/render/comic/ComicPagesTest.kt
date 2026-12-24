package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRendererException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Pages of a comic, in the three formats and with small limits (criteria of issue #72). */
class ComicPagesTest {

    @get:Rule val folder = TemporaryFolder()

    private val cache get() = File(folder.root, "cache")
    private val limits = ComicLimits(maxEntries = 50, maxPageBytes = 1_000, maxTotalBytes = 5_000, maxDecoderBytes = 32L shl 20, minFreeBytes = 0)

    private fun open(bytes: ByteArray, limits: ComicLimits = this.limits): ComicPages = runBlocking {
        withTimeout(10_000) {
            ComicPages.open(SeekableInMemoryByteChannel(bytes), ArchiveFormat.detect(bytes.copyOf(ArchiveFormat.HEAD_BYTES))!!, cache, limits)
        }
    }

    private fun ComicPages.page(index: Int): ByteArray = runBlocking {
        withTimeout(10_000) {
            prepare(index)
            read(index)
        }
    }

    private fun ComicPages.names() = (0 until pageCount).map { String(page(it)) }

    private fun eachFormat(block: (ArchiveFormat) -> Unit) = ArchiveFormat.entries.forEach { format ->
        try {
            block(format)
        } catch (e: Throwable) {
            throw AssertionError("$format: ${e.message}", e)
        }
    }

    @Test
    fun `pages come in natural order, without what is not an image`() = eachFormat { format ->
        val bytes = TestArchives.write(
            format,
            TestArchives.entries("10.jpg", "ComicInfo.xml", "2.jpg", "__MACOSX/._2.jpg", "Thumbs.db", "1.jpg"),
        )
        open(bytes).use { assertEquals(listOf("1.jpg", "2.jpg", "10.jpg"), it.names()) }
    }

    @Test
    fun `pages can be read in any order and more than once`() = eachFormat { format ->
        open(TestArchives.write(format, TestArchives.entries("1.jpg", "2.jpg", "3.jpg"))).use { pages ->
            for (index in listOf(2, 0, 1, 2, 2, 0)) assertEquals("${index + 1}.jpg", String(pages.page(index)))
        }
    }

    @Test
    fun `an archive without images or empty is corrupted`() = eachFormat { format ->
        assertThrows(PageRendererException.Corrupted::class.java) { open(TestArchives.write(format, TestArchives.entries("leia.txt"))) }
    }

    @Test
    fun `a truncated archive never fails with anything but a renderer error`() = eachFormat { format ->
        val whole = TestArchives.write(format, List(5) { TestEntry("$it.jpg", ByteArray(900) { i -> (i * 7 + it).toByte() }) })
        for (size in 0 until whole.size step 97) {
            val cut = whole.copyOf(size)
            if (ArchiveFormat.detect(cut.copyOf(ArchiveFormat.HEAD_BYTES)) == null) continue
            try {
                open(cut).use { pages -> repeat(pages.pageCount) { pages.page(it) } }
            } catch (_: PageRendererException) {
                // expected: the reader shows the friendly error
            }
        }
    }

    @Test
    fun `flipped bytes never fail with anything but a renderer error`() = eachFormat { format ->
        val whole = TestArchives.write(format, List(4) { TestEntry("$it.jpg", ByteArray(300) { i -> (i * 7 + it).toByte() }) })
        for (index in ArchiveFormat.HEAD_BYTES.coerceAtMost(whole.size / 2) until whole.size step 3) {
            val broken = whole.copyOf().also { it[index] = (it[index].toInt() xor 0xFF).toByte() }
            try {
                open(broken).use { pages -> repeat(pages.pageCount) { pages.page(it) } }
            } catch (_: PageRendererException) {
                // expected
            }
        }
    }

    // Names from the archive never become paths, links are never followed.

    @Test
    fun `names with parent folders or absolute paths write nothing outside the cache`() = eachFormat { format ->
        val names = arrayOf("../../fora.jpg", "/tmp/fora.jpg", "a/../../../fora.jpg", "1.jpg")
        val before = folder.root.parentFile!!.list()!!.toSet()
        open(TestArchives.write(format, TestArchives.entries(*names))).use { pages ->
            assertEquals(4, pages.names().size)
            val written = folder.root.walkTopDown().filter { it.isFile }.toList()
            assertTrue(written.toString(), written.all { it.startsWith(cache) && it.name.all(Char::isDigit) })
        }
        assertEquals(before, folder.root.parentFile!!.list()!!.toSet())
    }

    @Test
    fun `symbolic links are not pages`() = eachFormat { format ->
        val bytes = TestArchives.write(format, listOf(TestEntry("1.jpg"), TestEntry("2.jpg", link = "/etc/hosts"), TestEntry("3.jpg")))
        open(bytes).use { assertEquals(listOf("1.jpg", "3.jpg"), it.names()) }
    }

    // Limits, by the bytes really read.

    @Test
    fun `too many entries are refused`() = eachFormat { format ->
        val names = Array(limits.maxEntries + 1) { "$it.txt" }.also { it[0] = "1.jpg" }
        assertThrows(PageRendererException.Corrupted::class.java) { open(TestArchives.write(format, TestArchives.entries(*names))) }
    }

    @Test
    fun `an index too big for the memory is refused, even with few entries`() {
        val names = Array(500) { "$it".padStart(40_000, '0') + ".jpg" }
        val bytes = TestArchives.write(ArchiveFormat.ZIP, TestArchives.entries(*names))
        val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes, ComicLimits()) }
        assertTrue("${error.cause}", generateSequence<Throwable>(error) { it.cause }.any { it is ComicLimitException })
    }

    @Test
    fun `a page over the limit fails and the pages before it still open`() = eachFormat { format ->
        val bytes = TestArchives.write(format, listOf(TestEntry("1.jpg"), TestEntry("2.jpg", ByteArray(1_001))))
        open(bytes).use { pages ->
            assertEquals("1.jpg", String(pages.page(0)))
            assertThrows(PageRendererException.PageFailed::class.java) { pages.page(1) }
        }
    }

    @Test
    fun `a page at the limit opens`() = eachFormat { format ->
        val page = ByteArray(1_000) { it.toByte() }
        open(TestArchives.write(format, listOf(TestEntry("1.jpg", page)))).use { assertArrayEquals(page, it.page(0)) }
    }

    @Test
    fun `the total has a limit, and reading a page again does not count twice`() = eachFormat { format ->
        open(TestArchives.write(format, List(8) { TestEntry("$it.jpg", ByteArray(900)) })).use { pages ->
            repeat(10) { pages.page(0) }
            for (index in 1 until 5) assertEquals(900, pages.page(index).size)
            assertThrows(PageRendererException.PageFailed::class.java) { pages.page(5) }
        }
    }

    @Test
    fun `the size a zip declares is not trusted`() {
        val bytes = TestArchives.write(ArchiveFormat.ZIP, listOf(TestEntry("1.jpg", ByteArray(200_000))))
        // Central directory: uncompressed size (offset 24) says 10 bytes.
        val central = (0 until bytes.size - 4).last {
            bytes[it] == 0x50.toByte() && bytes[it + 1] == 0x4B.toByte() && bytes[it + 2] == 1.toByte() && bytes[it + 3] == 2.toByte()
        }
        byteArrayOf(10, 0, 0, 0).copyInto(bytes, central + 24)
        open(bytes).use { pages ->
            assertThrows(PageRendererException.PageFailed::class.java) { pages.page(0) }
        }
    }

    @Test
    fun `in a solid archive, what is not a page counts too`() {
        val entries = listOf(TestEntry("1.jpg"), TestEntry("lixo.txt", ByteArray(6_000)), TestEntry("2.jpg"))
        open(TestArchives.sevenZ(entries)).use { pages ->
            assertEquals("1.jpg", String(pages.page(0)))
            assertThrows(PageRendererException.PageFailed::class.java) { pages.page(1) }
        }
    }

    @Test
    fun `a 7z that needs too much memory is refused`() {
        val bytes = TestArchives.sevenZ(TestArchives.entries("1.jpg"))
        assertThrows(PageRendererException.Corrupted::class.java) { open(bytes, limits.copy(maxDecoderBytes = 64 * 1024)) }
    }

    @Test
    fun `without free space nothing is unpacked to the disk`() {
        val bytes = TestArchives.sevenZ(TestArchives.entries("1.jpg"))
        assertThrows(PageRendererException::class.java) { open(bytes, limits.copy(minFreeBytes = Long.MAX_VALUE)) }
    }

    // Password

    @Test
    fun `a 7z with password says so`() {
        val bytes = TestArchives.sevenZ(TestArchives.entries("1.jpg"), password = "senha")
        assertThrows(PageRendererException.PasswordProtected::class.java) { open(bytes) }
    }

    @Test
    fun `a zip with password says so`() {
        val bytes = TestArchives.write(ArchiveFormat.ZIP, TestArchives.entries("1.jpg"))
        // Bit 0 of the flags of the central directory (offset 8): the entry is encrypted.
        val central = (0 until bytes.size - 4).last {
            bytes[it] == 0x50.toByte() && bytes[it + 1] == 0x4B.toByte() && bytes[it + 2] == 1.toByte() && bytes[it + 3] == 2.toByte()
        }
        bytes[central + 8] = (bytes[central + 8].toInt() or 1).toByte()
        assertThrows(PageRendererException.PasswordProtected::class.java) { open(bytes) }
    }

    // Temporary cache (7z)

    @Test
    fun `closing deletes the temporary pages, also while they are being unpacked`() {
        val entries = List(40) { TestEntry("$it.jpg", ByteArray(100)) }
        for (readFirst in listOf(true, false)) {
            val pages = open(TestArchives.sevenZ(entries))
            if (readFirst) pages.page(39)
            pages.close()
            pages.close() // idempotent
            val deadline = System.nanoTime() + 5_000_000_000
            while (cache.walkTopDown().any { it.isFile } && System.nanoTime() < deadline) Thread.sleep(5)
            assertEquals(emptyList<File>(), cache.listFiles().orEmpty().toList())
        }
    }

    @Test
    fun `zip and tar never touch the disk`() {
        for (format in listOf(ArchiveFormat.ZIP, ArchiveFormat.TAR)) {
            open(TestArchives.write(format, TestArchives.entries("1.jpg", "2.jpg"))).use { it.names() }
            assertTrue(cache.listFiles().isNullOrEmpty())
        }
    }

    @Test
    fun `a refused archive closes its file`() = eachFormat { format ->
        val channel = SeekableInMemoryByteChannel(TestArchives.write(format, TestArchives.entries("leia.txt")))
        assertThrows(PageRendererException.Corrupted::class.java) {
            runBlocking { ComicPages.open(channel, format, cache, limits) }
        }
        assertTrue(!channel.isOpen)
    }
}
