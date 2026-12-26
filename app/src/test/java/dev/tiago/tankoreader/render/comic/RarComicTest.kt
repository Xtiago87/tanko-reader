package dev.tiago.tankoreader.render.comic

import com.github.junrar.Archive
import com.github.junrar.exception.UnsupportedDictionarySizeException
import com.github.junrar.unpack.Unpack5Window
import dev.tiago.tankoreader.render.PageRendererException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32

/** CBR (#72), with the files of tools/fixtures: they were written by the official RAR, 7.30 and 6.24 (RAR4). */
class RarComicTest {

    @get:Rule val folder = TemporaryFolder()

    /** A hostile file must not hold the app forever. */
    @get:Rule val timeout: Timeout = Timeout.seconds(60)

    private val cache get() = File(folder.root, "cache")
    private var opened = 0

    /** One for each file, as in the app: the thread of a closed one may still be about to delete its folder. */
    private fun newCache() = File(cache, "${++opened}")

    private val anyDisk = DiskReserve(0) { Long.MAX_VALUE }
    private val limits = ComicLimits(maxDecoderBytes = 96L shl 20)

    private fun bytes(path: String): ByteArray =
        checkNotNull(javaClass.classLoader!!.getResourceAsStream(path)) { path }.use { it.readBytes() }

    private fun open(bytes: ByteArray, limits: ComicLimits = this.limits, disk: DiskReserve = anyDisk): ComicPages =
        runBlocking { ComicPages.open(SeekableInMemoryByteChannel(bytes), ArchiveFormat.RAR, newCache(), disk, limits) }

    private fun ComicPages.page(index: Int): ByteArray = runBlocking {
        prepare(index)
        read(index)
    }

    private fun crc(bytes: ByteArray) = CRC32().apply { update(bytes) }.value.toInt()

    /** The checksum the RAR program wrote for each file, by its name. */
    private fun checksums(bytes: ByteArray): Map<String, Int> =
        Archive(ByteArrayInputStream(bytes)).use { rar -> rar.fileHeaders.associate { it.fileName to it.fileCRC } }

    private fun Throwable.causes() = generateSequence(this) { it.cause }

    private fun used() = filesIn(folder.root)

    private fun waitUntilEmpty() {
        val deadline = System.nanoTime() + 5_000_000_000
        while (used().isNotEmpty() && System.nanoTime() < deadline) Thread.sleep(5)
        assertEquals(emptyList<File>(), used())
    }

    // Reading

    @Test
    fun `every kind of rar opens with its pages in natural order`() {
        for ((path, count) in LIBRARY) {
            val bytes = bytes(path)
            val checksums = checksums(bytes)
            open(bytes).use { pages ->
                assertEquals(path, (1..count).map { checksums["$it.png"] }, (0 until pages.pageCount).map { crc(pages.page(it)) })
            }
        }
    }

    @Test
    fun `pages can be read in any order and more than once`() {
        for ((path, _) in LIBRARY) {
            val bytes = bytes(path)
            val checksums = checksums(bytes)
            open(bytes).use { pages ->
                for (index in listOf(5, 0, 3, 5, 5, 1)) assertEquals(path, checksums["${index + 1}.png"], crc(pages.page(index)))
            }
        }
    }

    @Test
    fun `only a solid rar goes to the disk, and closing deletes it`() {
        for ((path, count) in LIBRARY) {
            open(bytes(path)).use { pages ->
                repeat(count) { pages.page(it) }
                assertEquals(path, if (path in SOLID) count else 0, used().size)
            }
            waitUntilEmpty()
        }
    }

    @Test
    fun `text packed with PPMd opens`() {
        open(bytes("texto-rar4.cbr")).use { pages -> assertEquals(3, (0 until pages.pageCount).map { crc(pages.page(it)) }.toSet().size) }
    }

    // Names and links

    @Test
    fun `hostile paths and links stay harmless`() {
        val before = folder.root.parentFile!!.list()!!.toSet()
        for ((name, count) in listOf("caminho.cbr" to 3, "caminho-rar4.cbr" to 3, "links.cbr" to 2, "links-rar4.cbr" to 2)) {
            open(bytes(name)).use { pages ->
                assertEquals(name, count, pages.pageCount)
                repeat(count) { pages.page(it) }
                assertTrue(name, used().all { it.startsWith(cache) && it.name.all(Char::isDigit) })
            }
            waitUntilEmpty()
        }
        assertEquals(before, folder.root.parentFile!!.list()!!.toSet())
    }

    // Files that do not open

    @Test
    fun `a password is reported, in the content or in the names`() {
        for (name in listOf("senha.cbr", "senha-nomes.cbr", "senha-rar4.cbr", "senha-nomes-rar4.cbr")) {
            assertThrows(name, PageRendererException.PasswordProtected::class.java) { open(bytes(name)) }
        }
    }

    @Test
    fun `one part of several is refused, the first or not`() {
        for (name in listOf("parte1.cbr", "parte2.cbr", "parte1-rar4.cbr")) {
            assertThrows(name, PageRendererException.Corrupted::class.java) { open(bytes(name)) }
        }
    }

    @Test
    fun `a damaged page fails alone in a separate rar, and takes the next ones in a solid one`() {
        open(bytes("corrompido.cbr")).use { pages ->
            pages.page(0)
            assertThrows(PageRendererException.PageFailed::class.java) { pages.page(1) }
            pages.page(2)
            pages.page(0)
        }
        open(bytes("corrompido-solido.cbr")).use { pages ->
            pages.page(0)
            for (index in 1..2) assertThrows(PageRendererException.PageFailed::class.java) { pages.page(index) }
            pages.page(0)
        }
    }

    /** junrar lists what it finds before the cut: opening it would hide the missing pages. */
    @Test
    fun `a truncated rar never opens with fewer pages`() {
        for (name in listOf("truncado.cbr", "truncado-rar4.cbr")) {
            assertThrows(name, PageRendererException.Corrupted::class.java) { open(bytes(name)) }
        }
        for ((name, count) in BROKEN) {
            val whole = bytes(name)
            // In RAR4 the mark at the end is optional: a cut right between two files is a smaller archive.
            val rar4Files = Archive(ByteArrayInputStream(whole)).use { rar -> rar.fileHeaders.filter { !it.isRar5Container }.map { it.positionInFile.toInt() } }
            for (size in ArchiveFormat.HEAD_BYTES until whole.size) {
                try {
                    open(whole.copyOf(size)).use { pages -> assertTrue("$name cut at $size", pages.pageCount == count || size in rar4Files) }
                } catch (_: PageRendererException) {
                    // expected
                }
            }
        }
    }

    @Test
    fun `flipped bytes never fail with anything but a renderer error, nor hang`() {
        for ((name, _) in BROKEN) {
            val whole = bytes(name)
            for (index in 8 until whole.size step 2) {
                val mask = listOf(0x01, 0x80, 0xFF)[index % 3]
                readAll("$name at $index", whole.copyOf().also { it[index] = (it[index].toInt() xor mask).toByte() })
            }
        }
        waitUntilEmpty()
    }

    /** With the checksum right, the false sizes, flags and versions are really used. */
    @Test
    fun `false headers never fail with anything but a renderer error, nor hang`() {
        for ((name, _) in BROKEN) {
            val whole = bytes(name)
            for (header in headersOf(whole).take(4)) for (index in header.first + 3..header.last) for (value in listOf(0x00, 0x7F, 0x80, 0xFF)) {
                val broken = whole.copyOf().also { it[index] = value.toByte() }
                fixChecksum(broken, header)
                readAll("$name at $index = $value", broken)
            }
        }
        waitUntilEmpty()
    }

    private fun readAll(what: String, bytes: ByteArray) {
        val start = System.nanoTime()
        try {
            open(bytes).use { pages ->
                repeat(pages.pageCount) { page ->
                    try {
                        pages.page(page)
                    } catch (_: PageRendererException) {
                        // the others may still open
                    }
                }
            }
        } catch (_: PageRendererException) {
            // expected
        }
        val seconds = (System.nanoTime() - start) / 1e9
        assertTrue("$what took $seconds s", seconds < 10)
    }

    /** Where each header is, without the marker of the format. */
    private fun headersOf(bytes: ByteArray): List<IntRange> = Archive(ByteArrayInputStream(bytes)).use { rar ->
        rar.headers.map { it.positionInFile.toInt() }.filter { it >= 7 }.map { start ->
            val size = if (isRar5(bytes)) 5 + bytes[start + 4] else (bytes[start + 5].toInt() and 0xFF) + (bytes[start + 6].toInt() and 0xFF shl 8)
            start until start + size
        }
    }

    private fun isRar5(bytes: ByteArray) = bytes[6] == 1.toByte()

    private fun fixChecksum(bytes: ByteArray, header: IntRange) {
        val size = if (isRar5(bytes)) 4 else 2
        val crc = crc(bytes.copyOfRange(header.first + size, header.last + 1))
        repeat(size) { bytes[header.first + it] = (crc shr 8 * it).toByte() }
    }

    // Limits

    @Test
    fun `a dictionary over the limit is refused before it takes the memory`() {
        val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes("dicionario.cbr")) }
        assertTrue("$error", error.causes().any { it is ComicLimitException })
    }

    @Test
    fun `the text model of RAR4 counts as a dictionary`() {
        val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes("texto-128mb-rar4.cbr")) }
        assertTrue("$error", error.causes().any { it is UnsupportedDictionarySizeException })
    }

    @Test
    fun `the window of RAR5 and its last copy fit in the memory of the decoder`() {
        for ((size, peak) in WINDOWS) {
            assertTrue("$size in $peak", RarMemory.windowFits(size, peak))
            assertTrue("$size under $peak", !RarMemory.windowFits(size, peak - 1))
        }
        for (size in listOf(Long.MAX_VALUE, Long.MAX_VALUE / 2 + 2, 1L shl 62)) assertTrue("$size", !RarMemory.windowFits(size, 256L shl 20))
        assertTrue(!RarMemory.windowFits(Long.MAX_VALUE, Long.MAX_VALUE))
        // Less than the first allocation still takes it.
        assertTrue(RarMemory.windowFits(128L shl 10, 256L shl 10) && !RarMemory.windowFits(128L shl 10, (256L shl 10) - 1))
    }

    /** The table above against junrar itself, so that a new version growing in another way is noticed. */
    @Test
    fun `the window of junrar takes the memory we count`() {
        for ((size, peak) in WINDOWS) {
            val window = Unpack5Window(size)
            var most = window.capacity()
            var position = window.capacity()
            while (position < size) {
                val before = window.capacity()
                window.put(position, 1)
                most = maxOf(most, before + window.capacity())
                position = window.capacity()
            }
            assertEquals("$size", peak, most)
        }
    }

    /** The dictionary that RAR7 can declare and RAR5 cannot: 64 MB and 8/32 of it. */
    @Test
    fun `a rar with a dictionary of 80 MB opens only if its copy fits too`() {
        for (name in listOf("Quadrinhos/Farol de Sal/Cap 01.cbr", "Quadrinhos/Farol de Sal/Cap 02.CBR")) {
            val whole = bytes(name)
            val bytes = editFileHeaders(whole) { it.copy(compression = it.compression and 0x3C0 or 1 or (9L shl 10) or (8L shl 15) or (1L shl 20)) }
            Archive(ByteArrayInputStream(bytes)).use { rar -> assertEquals(setOf(80L shl 20), rar.fileHeaders.map { it.rar5WinSize }.toSet()) }
            open(bytes, limits.copy(maxDecoderBytes = 144L shl 20)).use { pages ->
                assertEquals(name, (1..LIBRARY.getValue(name)).map { checksums(whole)["$it.png"] }, (0 until pages.pageCount).map { crc(pages.page(it)) })
            }
            for (max in listOf((144L shl 20) - 1, 128L shl 20)) {
                val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes, limits.copy(maxDecoderBytes = max)) }
                assertTrue("$error", error.causes().any { it is ComicLimitException })
            }
            waitUntilEmpty()
        }
    }

    /** Two models and two windows of 4 MB may be in memory. This one asks for 1 MB. */
    @Test
    fun `the memory of RAR4 counts its windows and a second model`() {
        val bytes = bytes("texto-rar4.cbr")
        open(bytes, limits.copy(maxDecoderBytes = 10L shl 20)).use { it.page(0) }
        val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes, limits.copy(maxDecoderBytes = (10L shl 20) - 1)) }
        assertTrue("$error", error.causes().any { it is UnsupportedDictionarySizeException })
        waitUntilEmpty()
    }

    // Sizes in the headers

    @Test
    fun `a content that does not fit in the file is noticed, even if the sum overflows`() {
        assertTrue(isInside(0, 100, 100))
        assertTrue(isInside(100, 0, 100))
        for ((start, size) in listOf(1L to 100L, 101L to 0L, 50L to -1L, -1L to 10L, 50L to Long.MAX_VALUE, Long.MAX_VALUE to 1L, Long.MIN_VALUE to 1L)) {
            assertTrue("$start + $size", !isInside(start, size, 100))
        }
    }

    @Test
    fun `an unknown unpacked size is valid and an impossible one is not`() {
        for (name in listOf("Quadrinhos/Farol de Sal/Cap 01.cbr", "Quadrinhos/Farol de Sal/Cap 02.CBR")) {
            val whole = bytes(name)
            val unknown = editFileHeaders(whole) { it.copy(flags = it.flags or 8, unpackedSize = 0) }
            Archive(ByteArrayInputStream(unknown)).use { rar -> assertTrue(rar.fileHeaders.all { it.isUnpSizeUnknown }) }
            open(unknown).use { pages ->
                assertEquals(name, (1..LIBRARY.getValue(name)).map { checksums(whole)["$it.png"] }, (0 until pages.pageCount).map { crc(pages.page(it)) })
            }
            assertThrows(PageRendererException.Corrupted::class.java) { open(editFileHeaders(whole) { it.copy(unpackedSize = -1) }) }
            waitUntilEmpty()
        }
    }

    /** With the size unknown the limit still counts what comes out. */
    @Test
    fun `a page of unknown size stops at the limit`() {
        open(editFileHeaders(bytes("bomba-bytes-separada.cbr")) { it.copy(flags = it.flags or 8, unpackedSize = 0) }).use { pages ->
            val error = assertThrows(PageRendererException.PageFailed::class.java) { pages.page(1) }
            assertTrue("$error", error.causes().any { it is ComicLimitException })
        }
    }

    private data class FileFields(val flags: Long, val unpackedSize: Long, val compression: Long)

    /** [rar] (RAR5) with the header of each file changed by [edit], and its size and checksum right. */
    private fun editFileHeaders(rar: ByteArray, edit: (FileFields) -> FileFields): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(rar, 0, 8)
        var at = 8
        fun next(): Long {
            var value = 0L
            var shift = 0
            do {
                val byte = rar[at++].toLong()
                value = value or (byte and 0x7F shl shift)
                shift += 7
            } while (byte < 0)
            return value
        }
        fun number(value: Long): ByteArray {
            val bytes = mutableListOf<Byte>()
            var left = value
            do {
                val more = left ushr 7 != 0L
                bytes += (left and 0x7F or if (more) 0x80 else 0).toByte()
                left = left ushr 7
            } while (more)
            return bytes.toByteArray()
        }
        while (at < rar.size) {
            at += 4 // the checksum
            val size = next().toInt()
            val start = at
            val end = start + size
            val type = next()
            val flags = next()
            if (flags and 1 != 0L) next()
            val dataSize = if (flags and 2 != 0L) next().toInt() else 0
            var header = rar.copyOfRange(start, end)
            if (type == 2L) {
                val common = rar.copyOfRange(start, at)
                val fileFlags = next()
                val unpackedSize = next()
                val fixedStart = at
                next() // attributes
                at += (if (fileFlags and 2 != 0L) 4 else 0) + (if (fileFlags and 4 != 0L) 4 else 0) // time, checksum
                val fixed = rar.copyOfRange(fixedStart, at)
                val new = edit(FileFields(fileFlags, unpackedSize, next()))
                header = common + number(new.flags) + number(new.unpackedSize) + fixed + number(new.compression) + rar.copyOfRange(at, end)
            }
            header = number(header.size.toLong()) + header
            val checksum = crc(header)
            repeat(4) { out.write(checksum shr 8 * it) }
            out.write(header)
            out.write(rar, end, dataSize)
            at = end + dataSize
        }
        return out.toByteArray()
    }

    @Test
    fun `too many entries are refused`() {
        for ((path, _) in LIBRARY) {
            val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes(path), limits.copy(maxEntries = 8)) }
            assertTrue("$path: $error", error.causes().any { it is ComicLimitException })
        }
    }

    /** The headers become objects in memory, much bigger than in the file: they stop long before the end. */
    @Test
    fun `a file of nothing but headers stops being read early`() {
        val whole = bytes("caminho.cbr")
        val start = 8 + Archive(ByteArrayInputStream(whole)).use { it.fileHeaders.first().positionInFile.toInt() - 8 }
        val end = Archive(ByteArrayInputStream(whole)).use { it.fileHeaders[1].positionInFile.toInt() }
        val entry = whole.copyOfRange(start, end)
        val copies = 40_000
        val bytes = whole.copyOf(start + entry.size * copies)
        repeat(copies) { entry.copyInto(bytes, start + it * entry.size) }
        val memory = SeekableInMemoryByteChannel(bytes)
        var last = 0L
        val channel = object : SeekableByteChannel by memory {
            override fun read(destination: ByteBuffer): Int = memory.read(destination).also { last = maxOf(last, memory.position()) }
        }
        assertThrows(PageRendererException.Corrupted::class.java) {
            runBlocking { ComicPages.open(channel, ArchiveFormat.RAR, newCache(), anyDisk, limits.copy(maxEntries = 1_000)) }
        }
        assertTrue("$last of ${bytes.size}", last < bytes.size / 4)
        assertTrue(!channel.isOpen)
    }

    @Test
    fun `a page over the limit fails and the one before it still opens`() {
        for (name in listOf("bomba-bytes.cbr", "bomba-bytes-separada.cbr")) {
            open(bytes(name)).use { pages ->
                pages.page(0)
                val error = assertThrows(name, PageRendererException.PageFailed::class.java) { pages.page(1) }
                assertTrue("$error", error.causes().any { it is ComicLimitException })
                pages.page(0)
            }
            waitUntilEmpty()
        }
    }

    @Test
    fun `the total has a limit, and what is not a page counts`() {
        // The text before the pages has more than 100 KB.
        val error = assertThrows(PageRendererException.Corrupted::class.java) { open(bytes("texto-rar4.cbr"), limits.copy(maxTotalBytes = 100_000)) }
        assertTrue("$error", error.causes().any { it is ComicLimitException })
        waitUntilEmpty()
    }

    // The device and the app around it

    @Test
    fun `without free space the error says so`() {
        val full = DiskReserve(1_000) { 1_000 }
        for (path in SOLID) assertThrows(path, PageRendererException.NoSpace::class.java) { open(bytes(path), disk = full) }
        assertEquals(emptyList<File>(), used())
    }

    /** Stops the background thread at its first read until [go] is released. */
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
    fun `cancelling while a solid rar opens does not wait for it, and leaves nothing behind`() = runBlocking {
        for (path in SOLID) {
            val channel = SlowChannel(bytes(path))
            val opening = async(Dispatchers.IO) { ComicPages.open(channel, ArchiveFormat.RAR, newCache(), anyDisk, limits) }
            assertTrue(channel.reached.await(5, TimeUnit.SECONDS))
            withTimeout(5_000) { opening.cancelAndJoin() }
            channel.go.countDown()
            withTimeout(5_000) { while (channel.isOpen) delay(5) }
            waitUntilEmpty()
        }
    }

    /** 1.1 GB of zeros come after the first page: closing must not wait for them. */
    @Test
    fun `closing stops the unpacking in the middle of an entry`() = runBlocking {
        val channel = SeekableInMemoryByteChannel(bytes("demorado.cbr"))
        val pages = ComicPages.open(channel, ArchiveFormat.RAR, newCache(), anyDisk, limits)
        delay(50)
        assertTrue(channel.isOpen)
        pages.close()
        withTimeout(1_000) { while (channel.isOpen) delay(1) }
        waitUntilEmpty()
    }

    @Test
    fun `a refused rar closes its file`() {
        for (name in listOf("senha.cbr", "senha-nomes.cbr", "parte1.cbr", "truncado.cbr", "dicionario.cbr", "texto-128mb-rar4.cbr")) {
            val channel = SeekableInMemoryByteChannel(bytes(name))
            assertThrows(name, PageRendererException::class.java) {
                runBlocking { ComicPages.open(channel, ArchiveFormat.RAR, newCache(), anyDisk, limits) }
            }
            val deadline = System.nanoTime() + 5_000_000_000
            while (channel.isOpen && System.nanoTime() < deadline) Thread.sleep(5)
            assertTrue(name, !channel.isOpen)
        }
    }

    private companion object {
        /** Size of the dictionary, and the most that its window takes. */
        val WINDOWS = listOf(256 to 256, 384 to 640, 32 * 1024 to 48 * 1024, 64 * 1024 to 96 * 1024, 66 * 1024 to 130 * 1024, 80 * 1024 to 144 * 1024)
            .map { (size, peak) -> (size.toLong() shl 10) to (peak.toLong() shl 10) }

        /** RAR5 solid, RAR5, RAR4 solid and RAR4, with their number of pages. */
        val LIBRARY = mapOf("Cap 01.cbr" to 11, "Cap 02.CBR" to 6, "Cap 03.cbr" to 6, "Cap 04.cbr" to 6).mapKeys { "Quadrinhos/Farol de Sal/${it.key}" }
        val SOLID = LIBRARY.keys.filter { "01" in it || "03" in it }

        /** Files of 1 to 6 KB, to be cut and changed at every byte. */
        val BROKEN = LIBRARY + mapOf("caminho.cbr" to 3, "caminho-rar4.cbr" to 3)
    }
}
