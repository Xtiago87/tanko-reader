package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRendererException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SeekableByteChannel
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Pages of a comic, in the formats [TestArchives] can write (RAR is in [RarComicTest]) and with small limits (criteria of issue #72). */
class ComicPagesTest {

    @get:Rule val folder = TemporaryFolder()

    private val cache get() = File(folder.root, "cache")
    private var opened = 0

    /** One for each file, as in the app: the thread of a closed one may still be about to delete its folder. */
    private fun newCache() = File(cache, "${++opened}")

    private val limits = ComicLimits(maxEntries = 50, maxPageBytes = 1_000, maxTotalBytes = 5_000, maxDecoderBytes = 32L shl 20)

    private val anyDisk = DiskReserve(0) { Long.MAX_VALUE }

    private fun open(bytes: ByteArray, limits: ComicLimits = this.limits, disk: DiskReserve = anyDisk, cache: File = newCache()): ComicPages = runBlocking {
        withTimeout(10_000) {
            ComicPages.open(SeekableInMemoryByteChannel(bytes), ArchiveFormat.detect(bytes.copyOf(ArchiveFormat.HEAD_BYTES))!!, cache, disk, limits)
        }
    }

    private fun ComicPages.page(index: Int): ByteArray = runBlocking {
        withTimeout(10_000) {
            prepare(index)
            read(index)
        }
    }

    private fun ComicPages.names() = (0 until pageCount).map { String(page(it)) }

    private fun eachFormat(block: (ArchiveFormat) -> Unit) = TestArchives.FORMATS.forEach { format ->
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

    @Test
    fun `hard links in a tar are not pages`() {
        val entries = listOf(TestEntry("1.jpg"), TestEntry("2.jpg", link = "1.jpg", hard = true), TestEntry("3.jpg", link = "/etc/hosts", hard = true))
        open(TestArchives.write(ArchiveFormat.TAR, entries)).use { assertEquals(listOf("1.jpg"), it.names()) }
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

    // The index of a 7z can be compressed: what counts is the size it unpacks to.

    private fun Throwable.isLimit() = generateSequence(this) { it.cause }.any { it is ComicLimitException }

    @Test
    fun `a 7z opens with its index compressed or not`() {
        val plain = TestArchives.sevenZ(TestArchives.entries("10.jpg", "leia.txt", "2.jpg"))
        for (bytes in listOf(plain, TestArchives.packIndex(plain))) {
            open(bytes).use { assertEquals(listOf("2.jpg", "10.jpg"), it.names()) }
        }
    }

    @Test
    fun `a 7z written by another program opens`() {
        open(Base64.getDecoder().decode(BSDTAR_7Z)).use { assertEquals(listOf("pagina-1", "pagina-2", "pagina-10"), it.names()) }
    }

    @Test
    fun `a small 7z whose index unpacks over the limit is refused before it is unpacked`() {
        // One name of 18 MB (UTF-16), which compresses to almost nothing.
        val entries = listOf(TestEntry("1.jpg"), TestEntry("a".repeat(9 shl 20)))
        val bytes = TestArchives.packIndex(TestArchives.sevenZ(entries))
        assertTrue("${bytes.size}", bytes.size < 20_000)
        val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes, ComicLimits()) }
        assertTrue("${error.cause}", error.isLimit())
    }

    @Test
    fun `the index size a 7z declares is checked, and a false one is a friendly error`() {
        val plain = TestArchives.sevenZ(TestArchives.entries("1.jpg"))
        for (declared in listOf(16L * 1024 * 1024 + 1, Int.MAX_VALUE.toLong(), Long.MAX_VALUE)) {
            val error = assertThrows(PageRendererException.Corrupted::class.java) { open(TestArchives.packIndex(plain, declared)) }
            assertTrue("$declared: ${error.cause}", error.isLimit())
        }
        for (declared in listOf(-1L, Long.MIN_VALUE, 0L, 10L, 16L * 1024 * 1024)) {
            assertThrows("$declared", PageRendererException.Corrupted::class.java) { open(TestArchives.packIndex(plain, declared)) }
        }
    }

    @Test
    fun `a compressed 7z index cut or changed anywhere never fails with anything but a renderer error`() {
        val whole = TestArchives.packIndex(TestArchives.sevenZ(TestArchives.entries("1.jpg", "2.jpg")))
        val start = ByteBuffer.wrap(whole).order(ByteOrder.LITTLE_ENDIAN).getLong(12).toInt() + 32
        val content = whole.copyOfRange(32, start)
        val index = whole.copyOfRange(start, whole.size)
        // The checksums are right, so the broken index is really read.
        val broken = index.indices.map { index.copyOf(it) } +
            index.indices.flatMap { at -> listOf(0x00, 0x01, 0x7F, 0x80, 0xFF).map { value -> index.copyOf().also { it[at] = value.toByte() } } }
        for (bytes in broken) {
            try {
                open(TestArchives.withIndex(content, bytes)).use { pages -> repeat(pages.pageCount) { pages.page(it) } }
            } catch (_: PageRendererException) {
                // expected
            }
        }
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

    // Free space of the device, shared by every document open.

    /** A device with [capacity] bytes for the cache, where every byte written there counts. */
    private fun disk(capacity: Long, reserve: Long) = DiskReserve(reserve) { capacity - used() }

    private fun used() = filesIn(folder.root).sumOf { it.length() }

    private val bigLimits = ComicLimits(maxDecoderBytes = 32L shl 20)

    /** "1.jpg" is tiny, so the file opens; the others have 300 KB, several blocks each. */
    private fun bigComic(pages: Int) =
        TestArchives.sevenZ(listOf(TestEntry("1.jpg")) + List(pages) { TestEntry("${it + 2}.jpg", ByteArray(300_000)) })

    private fun ComicPages.expectNoSpace(index: Int) {
        assertThrows(PageRendererException.NoSpace::class.java) { page(index) }
    }

    @Test
    fun `without free space nothing is unpacked to the disk`() {
        val bytes = TestArchives.sevenZ(TestArchives.entries("1.jpg"))
        assertThrows(PageRendererException.NoSpace::class.java) { open(bytes, disk = disk(capacity = 1_000, reserve = 1_000)) }
        assertEquals(0, used())
    }

    @Test
    fun `the free space is kept inside a page too, and the pages before it still open`() {
        // Room for the first big page and half of the second.
        open(bigComic(pages = 3), bigLimits, disk(capacity = 1_450_000, reserve = 1_000_000)).use { pages ->
            pages.expectNoSpace(2)
            pages.expectNoSpace(3)
            assertTrue("${used()}", used() <= 450_000)
            assertEquals("1.jpg", String(pages.page(0)))
            assertEquals(300_000, pages.page(1).size)
        }
        waitUntilEmpty()
    }

    @Test
    fun `two documents share the free space, and closing one gives it back`() {
        val disk = disk(capacity = 1_800_000, reserve = 1_000_000)
        val first = open(bigComic(pages = 2), bigLimits, disk, File(cache, "a"))
        assertEquals(300_000, first.page(2).size)
        // 600 KB of the 800 are taken: the first big page of the second document does not fit.
        val second = open(bigComic(pages = 2), bigLimits, disk, File(cache, "b"))
        second.expectNoSpace(1)
        assertTrue("${used()}", used() <= 800_000)
        assertEquals("1.jpg", String(second.page(0)))
        for (index in 1..2) assertEquals(300_000, first.page(index).size)
        first.close()
        second.close()
        waitUntilEmpty()

        open(bigComic(pages = 2), bigLimits, disk, File(cache, "c")).use { assertEquals(300_000, it.page(2).size) }
    }

    // Password

    @Test
    fun `a 7z with password says so`() {
        val bytes = TestArchives.sevenZ(TestArchives.entries("1.jpg"), password = "senha")
        assertThrows(PageRendererException.PasswordProtected::class.java) { open(bytes) }
    }

    @Test
    fun `a 7z with its file names encrypted says so`() {
        val bytes = TestArchives.packIndex(TestArchives.sevenZ(TestArchives.entries("1.jpg")), encrypted = true)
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
            waitUntilEmpty()
        }
    }

    /** A 7z that stops at the first page until [go] is released. */
    private class SlowChannel(bytes: ByteArray, private val memory: SeekableInMemoryByteChannel = SeekableInMemoryByteChannel(bytes)) :
        SeekableByteChannel by memory {
        val reached = CountDownLatch(1)
        val go = CountDownLatch(1)

        override fun read(destination: ByteBuffer): Int {
            if (Thread.currentThread().name == "comic-unpack") {
                reached.countDown()
                go.await()
            }
            return memory.read(destination)
        }
    }

    @Test
    fun `cancelling while a 7z opens does not wait for it, and leaves nothing behind`() = runBlocking {
        val channel = SlowChannel(TestArchives.sevenZ(TestArchives.entries("1.jpg", "2.jpg")))
        val opening = async(Dispatchers.IO) { ComicPages.open(channel, ArchiveFormat.SEVEN_Z, cache, anyDisk, limits) }
        assertTrue(channel.reached.await(5, TimeUnit.SECONDS))
        withTimeout(5_000) { opening.cancelAndJoin() }
        assertTrue(opening.isCancelled)
        channel.go.countDown()
        withTimeout(5_000) { while (channel.isOpen) delay(5) }
        waitUntilEmpty()
        assertTrue(cache.listFiles().isNullOrEmpty())
    }

    @Test
    fun `memory that ends while a 7z is unpacked is not reported as a broken page`() = runBlocking {
        val bytes = TestArchives.sevenZ(listOf(TestEntry("1.jpg"), TestEntry("2.jpg", Random(1).nextBytes(300_000))))
        val memory = SeekableInMemoryByteChannel(bytes)
        val channel = object : SeekableByteChannel by memory {
            override fun read(destination: ByteBuffer): Int {
                if (Thread.currentThread().name == "comic-unpack" && memory.position() > 200_000) throw OutOfMemoryError("test")
                return memory.read(destination)
            }
        }
        ComicPages.open(channel, ArchiveFormat.SEVEN_Z, cache, anyDisk, bigLimits).use { pages ->
            assertEquals("1.jpg", String(pages.page(0)))
            assertThrows(PageRendererException.OutOfMemory::class.java) { pages.page(1) }
        }
        waitUntilEmpty()
    }

    private fun waitUntilEmpty() {
        val deadline = System.nanoTime() + 5_000_000_000
        while (used() > 0 && System.nanoTime() < deadline) Thread.sleep(5)
        assertEquals(emptyList<File>(), filesIn(cache))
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
            runBlocking { ComicPages.open(channel, format, cache, anyDisk, limits) }
        }
        assertTrue(!channel.isOpen)
    }

    private companion object {
        /** 1.jpg, 2.jpg and 10.jpg ("pagina-N") in a 7z of bsdtar 3.5, with the index compressed. */
        const val BSDTAR_7Z = "N3q8ryccAAPmKEKfmAAAAAAAAAAiAAAAAAAAAJZ0+c4AOBhJKyXV6o7UPzggTZ5Af2////cVAAAAAIEzB64Pz4CuDA/r6p4BDWIDjdNMQj8OhCV" +
            "/dI3S6KjbmTd5RS/zgO/ovglSShZ1L/F9EL7IS2z4KsI6jWDVB8EhebrZgDjmY8mE67tcvQ1M4PRMWL/4X/ZeSr2lU9oA1Fn77HEAARHy8z1xpUoR9ZY1SGNIO5YWrIH" +
            "/8VHwABcGGAEJgIAABwsBAAEjAwEBBV0AAIAADIDBCgHRe2DbAAA="
    }
}
