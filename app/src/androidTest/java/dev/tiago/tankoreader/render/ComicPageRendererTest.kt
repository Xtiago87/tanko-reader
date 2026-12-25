package dev.tiago.tankoreader.render

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.system.Os
import android.system.OsConstants
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.render.comic.ArchiveFormat
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import dev.tiago.tankoreader.render.comic.ComicPages
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import dev.tiago.tankoreader.testing.Fixtures
import dev.tiago.tankoreader.testing.FullDisk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SeekableByteChannel
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

/** Comic archives (#72) through the same entry the app uses, with the files of tools/fixtures. */
@RunWith(AndroidJUnit4::class)
class ComicPageRendererTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "comic-test")
    private val unpacked = File(context.cacheDir, "comics")
    private val renderer = FormatPageRenderer(context, SystemPdfPageRenderer(context), ComicPageRenderer(context, DiskReserve()))

    @Before
    fun setUp() {
        folder.deleteRecursively()
        folder.mkdirs()
    }

    @After
    fun tearDown() {
        folder.deleteRecursively()
    }

    private fun fixture(path: String) = Uri.fromFile(Fixtures.copy(path, File(folder, path.substringAfterLast('/'))))

    private fun <T> open(uri: Uri, block: suspend (RenderedDocument) -> T): T = runBlocking {
        withTimeout(30_000) { renderer.open(uri).use { block(it) } }
    }

    private fun assertColor(expected: Int, actual: Int) {
        val near = abs(Color.red(expected) - Color.red(actual)) < 12 && abs(Color.green(expected) - Color.green(actual)) < 12 &&
            abs(Color.blue(expected) - Color.blue(actual)) < 12
        assertTrue("expected ${Integer.toHexString(expected)}, was ${Integer.toHexString(actual)}", near)
    }

    @Test
    fun everyFormatOpensWithItsPagesAndColors() {
        val books = listOfNotNull(
            Triple("Cap 01.cbz", 11, Color.rgb(191, 38, 51)),
            Triple("Cap 02.cb7", 6, Color.rgb(38, 89, 191)),
            Triple("Cap 03.CBT", 6, Color.rgb(26, 140, 76)),
            // On Android 8.0 the system PDF engine refuses every PDF after a corrupted one, which other tests open.
            Triple("Cap 04.pdf", 6, Color.rgb(128, 76, 153)).takeIf { Build.VERSION.SDK_INT > Build.VERSION_CODES.O },
        )
        val rars = listOf(
            Triple("Cap 01.cbr", 11, Color.rgb(191, 38, 51)), // RAR5, solid
            Triple("Cap 02.CBR", 6, Color.rgb(38, 89, 191)), // RAR5
            Triple("Cap 03.cbr", 6, Color.rgb(26, 140, 76)), // RAR4, solid
            Triple("Cap 04.cbr", 6, Color.rgb(128, 76, 153)), // RAR4
        )
        for ((name, count, background) in books + rars) {
            open(fixture("Quadrinhos/${if (name.endsWith("cbr", ignoreCase = true)) "Farol de Sal" else "Maré de Papel"}/$name")) { doc ->
                assertEquals(name, count, doc.pageCount)
                for (index in listOf(count - 1, 0, 1)) {
                    assertEquals(PageSize(600, 1200), doc.pageSize(index))
                    val page = doc.renderPage(index, 540, 1080)
                    assertEquals(540 to 1080, page.width to page.height)
                    assertColor(background, page.getPixel(100, 150))
                    // Yellow mark at mid-height, on the left edge.
                    assertColor(Color.rgb(255, 230, 0), page.getPixel(8, 540))
                }
            }
        }
        assertTrue(unpacked.listFiles().orEmpty().joinToString(), waitUntilEmpty(unpacked))
    }

    /** Files with the extension of another format, as they circulate. */
    @Test
    fun theContentDecidesTheFormatAndNotTheName() {
        for ((source, name) in listOf("Maré de Papel/Cap 01.cbz" to "zip.cbr", "Farol de Sal/Cap 01.cbr" to "rar5.cbz", "Farol de Sal/Cap 04.cbr" to "rar4.cb7")) {
            val file = Fixtures.copy("Quadrinhos/$source", File(folder, name))
            open(Uri.fromFile(file)) { doc -> assertEquals(name, 540, doc.renderPage(5, 540, 1080).width) }
        }
    }

    @Test
    fun aCbrIsSharpInTheZoomedRegion() {
        for (name in listOf("Cap 01.cbr", "Cap 04.cbr")) {
            open(fixture("Quadrinhos/Farol de Sal/$name")) { doc ->
                // Zoom of 3x around the yellow mark at mid-height, on the left edge: 30 x 8 at 1x.
                val region = doc.renderRegion(0, 1800, 3600, PageRegion(0, 1700, 200, 200))
                assertColor(Color.rgb(255, 230, 0), region.getPixel(45, 100))
                assertColor(doc.renderPage(0, 600, 1200).getPixel(100, 150), region.getPixel(150, 100))
                assertColor(Color.rgb(255, 230, 0), region.getPixel(80, 105))
                assertColor(doc.renderPage(0, 600, 1200).getPixel(100, 150), region.getPixel(45, 120))
            }
        }
    }

    /** The zoomed region must be the same picture as the page, at the same place. */
    @Test
    fun aRegionMatchesThePageInEveryImageFormat() {
        val art = quadrants()
        val files = mapOf(
            "1.png" to art.encoded(Bitmap.CompressFormat.PNG),
            "2.jpg" to art.encoded(Bitmap.CompressFormat.JPEG),
            @Suppress("DEPRECATION") ("3.webp" to art.encoded(Bitmap.CompressFormat.WEBP)),
            "4.bmp" to bmp(art),
        )
        open(zip("formatos.cbz", files)) { doc ->
            assertEquals(4, doc.pageCount)
            for (index in 0 until 4) {
                // Page of 400 x 600 zoomed to 1200 x 1800; the region is around its center.
                val region = doc.renderRegion(index, 1200, 1800, PageRegion(500, 800, 200, 200))
                assertEquals(200 to 200, region.width to region.height)
                assertColor(Color.RED, region.getPixel(20, 20))
                assertColor(Color.GREEN, region.getPixel(180, 20))
                assertColor(Color.BLUE, region.getPixel(20, 180))
                assertColor(Color.YELLOW, region.getPixel(180, 180))
                val corner = doc.renderRegion(index, 1200, 1800, PageRegion(1100, 1700, 100, 100))
                assertColor(Color.YELLOW, corner.getPixel(99, 99))
            }
        }
    }

    @Test
    fun transparentImagesGetAWhiteBackground() {
        val empty = createBitmap(100, 100)
        open(zip("transparente.cbz", mapOf("1.png" to empty.encoded(Bitmap.CompressFormat.PNG)))) { doc ->
            assertEquals(Color.WHITE, doc.renderPage(0, 100, 100).getPixel(50, 50))
        }
    }

    @Test
    fun aWebtoonStripIsSampledForThePageAndSharpInTheRegion() {
        open(fixture("Quadrinhos/Torre de Neblina/Ep 01.cbz")) { doc ->
            assertEquals(PageSize(800, 8000), doc.pageSize(0))
            assertEquals(400 to 4000, doc.renderPage(0, 400, 4000).let { it.width to it.height })
            // A tablet 1600 px wide shows this strip 16 000 px high: only the part on screen is drawn.
            val screen = doc.renderRegion(0, 1600, 16_000, PageRegion(0, 7000, 1600, 2560))
            assertEquals(1600 to 2560, screen.width to screen.height)
            assertColor(Color.rgb(255, 230, 0), screen.getPixel(20, 1000))
        }
    }

    @Test
    fun anImageOf100MegapixelsIsSampled() {
        // One color of 10 000 x 10 000: 400 MB if it were decoded whole.
        val image = grayPng(10_000, 10_000)
        open(zip("enorme.cbz", mapOf("1.png" to image))) { doc ->
            assertEquals(PageSize(10_000, 10_000), doc.pageSize(0))
            assertEquals(1000, doc.renderPage(0, 1000, 1000).width)
            assertEquals(500, doc.renderRegion(0, 5000, 5000, PageRegion(4500, 4500, 500, 500)).width)
        }
    }

    // Hostile and broken files

    @Test
    fun bombsFailOnlyInTheirPage() {
        for (name in listOf("bomba-bytes.cbz", "bomba-dimensoes.cbz", "bomba-bytes.cbr", "bomba-bytes-separada.cbr")) {
            open(fixture(name)) { doc ->
                assertEquals(if (name.endsWith(".cbr")) 3 else 2, doc.pageCount)
                // On a device with a small heap the memory ends before the limit of the page: a friendly error too.
                expect<PageRendererException> { doc.renderPage(1, 200, 300) }
                expect<PageRendererException> { doc.pageSize(1) }
                assertEquals(200, doc.renderPage(0, 200, 300).width)
            }
        }
    }

    @Test
    fun hostilePathsAndLinksWriteNothing() {
        val before = context.dataDir.walkTopDown().filter { it.name == "fora.png" }.toList()
        for ((name, count) in listOf("caminho.cbz" to 3, "caminho.cbr" to 3, "caminho-rar4.cbr" to 3, "links.cbr" to 2, "links-rar4.cbr" to 2)) {
            open(fixture(name)) { doc ->
                assertEquals(name, count, doc.pageCount)
                repeat(count) { assertEquals(200, doc.renderPage(it, 200, 300).width) }
            }
        }
        assertEquals(before, context.dataDir.walkTopDown().filter { it.name == "fora.png" }.toList())
        assertTrue(!File("/data/local/tmp/fora.png").exists())
    }

    @Test
    fun brokenFilesAreReportedAsCorrupted() {
        val cbz = Fixtures.copy("Quadrinhos/Maré de Papel/Cap 01.cbz", File(folder, "whole.cbz")).readBytes()
        val cb7 = Fixtures.copy("Quadrinhos/Maré de Papel/Cap 02.cb7", File(folder, "whole.cb7")).readBytes()
        val files = mapOf(
            "truncated.cbz" to cbz.copyOf(cbz.size / 2),
            "truncated.cb7" to cb7.copyOf(cb7.size / 2),
            "text.cbt" to "nada".toByteArray(),
            "empty.cbz" to ByteArray(0),
            "rar.cbz" to byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00) + ByteArray(600),
        )
        for ((name, bytes) in files) {
            val file = File(folder, name).apply { writeBytes(bytes) }
            runBlocking { expect<PageRendererException.Corrupted> { renderer.open(Uri.fromFile(file)).close() } }
        }
    }

    @Test
    fun hostileRarFilesAreRefusedWithTheRightError() = runBlocking {
        for (name in listOf("senha.cbr", "senha-nomes.cbr", "senha-rar4.cbr", "senha-nomes-rar4.cbr")) {
            expect<PageRendererException.PasswordProtected> { renderer.open(fixture(name)).close() }
        }
        for (name in listOf("truncado.cbr", "truncado-rar4.cbr", "parte1.cbr", "parte2.cbr", "parte1-rar4.cbr", "dicionario.cbr", "texto-128mb-rar4.cbr")) {
            expect<PageRendererException.Corrupted> { renderer.open(fixture(name)).close() }
        }
        assertTrue(waitUntilEmpty(unpacked))
    }

    @Test
    fun aDamagedPageOfACbrFailsAlone() {
        open(fixture("corrompido.cbr")) { doc ->
            expect<PageRendererException.PageFailed> { doc.renderPage(1, 200, 300) }
            for (index in listOf(0, 2)) assertEquals(200, doc.renderPage(index, 200, 300).width)
        }
    }

    /** 1.1 GB come after the first page. */
    @Test
    fun closingACbrInTheMiddleOfAnEntryStopsIt() = runBlocking {
        val doc = renderer.open(fixture("demorado.cbr"))
        assertEquals(200, doc.renderPage(0, 200, 300).width)
        doc.close()
        assertNothingLeft("demorado.cbr")
    }

    /** 65 MB in one page: closing does not wait for them, and the page is not reported as broken. */
    @Test
    fun closingWhileALongPageIsReadStopsIt() = runBlocking {
        for (name in listOf("bomba-bytes.cbz", "bomba-bytes-separada.cbr")) {
            val doc = renderer.open(fixture(name))
            val render = async(Dispatchers.IO) { runCatching { doc.renderPage(1, 200, 300) } }
            withTimeout(5_000) { while (!isReadingAPage()) delay(1) }
            doc.close()
            val error = withTimeout(5_000) { render.await() }.exceptionOrNull()
            assertTrue("$name: $error", error is PageRendererException.Unreadable)
        }
    }

    private fun isReadingAPage() = Thread.getAllStackTraces().any { (thread, stack) ->
        thread.name == "comic-render" && stack.any { it.className.endsWith("RandomAccessPages") && it.methodName == "read" }
    }

    @Test
    fun anImageThatIsNotOneFailsAlone() {
        val good = quadrants().encoded(Bitmap.CompressFormat.PNG)
        open(zip("misto.cbz", mapOf("1.png" to "texto".toByteArray(), "2.png" to good))) { doc ->
            expect<PageRendererException.PageFailed> { doc.renderPage(0, 100, 100) }
            expect<PageRendererException.PageFailed> { doc.renderPage(2, 100, 100) }
            assertEquals(100, doc.renderPage(1, 100, 150).width)
        }
    }

    @Test
    fun aMissingFileIsUnreadableAndAClosedDocumentFailsCleanly() = runBlocking {
        expect<PageRendererException.Unreadable> { renderer.open(Uri.fromFile(File(folder, "nada.cbz"))) }
        val doc = renderer.open(fixture("Quadrinhos/Maré de Papel/Cap 02.cb7"))
        doc.close()
        doc.close() // idempotent
        expect<PageRendererException.Unreadable> { doc.renderPage(0, 100, 100) }
        assertTrue(waitUntilEmpty(unpacked))
    }

    // The device is full: the system refuses with ENOSPC. The file is fine.

    @Test
    fun aSolidComicThatDoesNotFitSaysSoAndOpensLater() {
        doesNotFitAndOpensLater("Maré de Papel/Cap 02.cb7", ArchiveFormat.SEVEN_Z)
        doesNotFitAndOpensLater("Farol de Sal/Cap 01.cbr", ArchiveFormat.RAR)
    }

    private fun doesNotFitAndOpensLater(path: String, format: ArchiveFormat) = runBlocking {
        val uri = fixture("Quadrinhos/$path")
        for (at in listOf(FullDisk.At.FOLDER, FullDisk.At.CREATE, FullDisk.At.WRITE, FullDisk.At.CLOSE)) {
            val full = FullDisk(at)
            val comics = ComicPageRenderer(context, full.disk)
            try {
                expect<PageRendererException.NoSpace> { comics.open(uri, format).close() }
            } catch (e: AssertionError) {
                throw AssertionError("$format $at", e)
            }
            assertTrue("$at", waitUntilEmpty(unpacked))
            full.isFull = false
            comics.open(uri, format).use { assertEquals(540, it.renderPage(5, 540, 1080).width) }
            assertTrue("$at", waitUntilEmpty(unpacked))
        }
    }

    /** The cache could not be written for another reason: telling the reader to free space would not help. */
    @Test
    fun aRefusedPermissionInTheCacheIsNotLackOfSpace() = runBlocking {
        for ((path, format) in listOf("Maré de Papel/Cap 02.cb7" to ArchiveFormat.SEVEN_Z, "Farol de Sal/Cap 01.cbr" to ArchiveFormat.RAR)) {
            val uri = fixture("Quadrinhos/$path")
            for (at in listOf(FullDisk.At.FOLDER, FullDisk.At.CREATE, FullDisk.At.WRITE, FullDisk.At.CLOSE)) {
                val comics = ComicPageRenderer(context, FullDisk(at, errno = OsConstants.EACCES).disk)
                expect<PageRendererException.Corrupted> { comics.open(uri, format).close() }
            }
        }
        assertTrue(waitUntilEmpty(unpacked))
    }

    @Test
    fun aPageThatDoesNotFitFailsWithoutTheOnesBeforeIt() = runBlocking {
        val uri = fixture("Quadrinhos/Maré de Papel/Cap 02.cb7")
        for (at in listOf(FullDisk.At.CREATE, FullDisk.At.WRITE)) {
            val full = FullDisk(at, onlyFile = "00003")
            val comics = ComicPageRenderer(context, full.disk)
            comics.open(uri, ArchiveFormat.SEVEN_Z).use { doc ->
                expect<PageRendererException.NoSpace> { doc.renderPage(3, 540, 1080) }
                expect<PageRendererException.NoSpace> { doc.renderPage(5, 540, 1080) }
                assertEquals(540, doc.renderPage(2, 540, 1080).width)
                val left = unpacked.walk().filter { it.isFile }.map { it.name }.sorted().toList()
                assertEquals(listOf("00000", "00001", "00002"), left)
            }
            full.isFull = false
            comics.open(uri, ArchiveFormat.SEVEN_Z).use { assertEquals(540, it.renderPage(3, 540, 1080).width) }
        }
    }

    /** The same error while the comic is read is not about the cache. */
    @Test
    fun anErrorReadingTheComicIsNotLackOfSpace() = runBlocking {
        val bytes = File(fixture("Quadrinhos/Maré de Papel/Cap 02.cb7").path!!).readBytes()
        val memory = SeekableInMemoryByteChannel(bytes)
        val channel = object : SeekableByteChannel by memory {
            override fun read(destination: ByteBuffer): Int {
                if (Thread.currentThread().name == "comic-unpack") throw IOException("read failed", FullDisk.noSpace("read"))
                return memory.read(destination)
            }
        }
        expect<PageRendererException.Corrupted> {
            ComicPages.open(channel, ArchiveFormat.SEVEN_Z, File(folder, "cache"), DiskReserve()).close()
        }
    }

    // Cancellation: the reader and the covers are cancelled at any moment (page turned, screen left).

    @Test
    fun cancellingTheOpeningAtAnyMomentLeavesNothingOpen() = runBlocking {
        for (path in listOf("Maré de Papel/Cap 01.cbz", "Maré de Papel/Cap 02.cb7", "Maré de Papel/Cap 03.CBT", "Farol de Sal/Cap 01.cbr", "Farol de Sal/Cap 04.cbr")) {
            val name = path.substringAfter('/')
            val uri = fixture("Quadrinhos/$path")
            for (wait in 0L until 30L) {
                val opening = launch(Dispatchers.IO) { renderer.open(uri).close() }
                delay(wait)
                withTimeout(5_000) { opening.cancelAndJoin() }
            }
            assertNothingLeft(name)
        }
    }

    @Test
    fun cancellingARenderKeepsTheDocumentUsable() = runBlocking {
        for (path in listOf("Maré de Papel/Cap 01.cbz", "Maré de Papel/Cap 02.cb7", "Maré de Papel/Cap 03.CBT", "Farol de Sal/Cap 01.cbr", "Farol de Sal/Cap 04.cbr")) {
            val name = path.substringAfter('/')
            val doc = renderer.open(fixture("Quadrinhos/$path"))
            for (wait in 0L until 30L) {
                val render = launch(Dispatchers.IO) { doc.renderPage((wait % 5).toInt(), 1500, 3000) }
                delay(wait)
                withTimeout(5_000) { render.cancelAndJoin() }
            }
            assertEquals(540, doc.renderPage(5, 540, 1080).width)
            // Closed in the middle of a render that was cancelled.
            val last = launch(Dispatchers.IO) { doc.renderPage(0, 1500, 3000) }
            delay(5)
            last.cancel()
            doc.close()
            withTimeout(5_000) { last.join() }
            assertNothingLeft(name)
        }
    }

    /** No descriptor of the file, no thread of the engine and no temporary page. */
    private fun assertNothingLeft(name: String) {
        fun left() = File("/proc/self/fd").listFiles().orEmpty().mapNotNull { runCatching { Os.readlink(it.path) }.getOrNull() }.filter { name in it } +
            Thread.getAllStackTraces().keys.map { it.name }.filter { it.startsWith("comic-") } +
            unpacked.listFiles().orEmpty().map { it.path }
        repeat(300) {
            if (left().isEmpty()) return
            Thread.sleep(10)
        }
        assertEquals(emptyList<String>(), left())
    }

    private suspend inline fun <reified E : Throwable> expect(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            if (e is E) return
            throw AssertionError("Expected ${E::class.simpleName}", e)
        }
        fail("Expected ${E::class.simpleName}")
    }

    private fun waitUntilEmpty(folder: File): Boolean {
        repeat(200) {
            if (folder.listFiles().isNullOrEmpty()) return true
            Thread.sleep(10)
        }
        return false
    }

    /** 400 x 600 in four colors. */
    private fun quadrants(): Bitmap = createBitmap(400, 600).apply {
        for ((color, x, y) in listOf(Triple(Color.RED, 0, 0), Triple(Color.GREEN, 200, 0), Triple(Color.BLUE, 0, 300), Triple(Color.YELLOW, 200, 300))) {
            setPixels(IntArray(200 * 300) { color }, 0, 200, x, y, 200, 300)
        }
    }

    private fun Bitmap.encoded(format: Bitmap.CompressFormat) =
        ByteArrayOutputStream().also { compress(format, 95, it) }.toByteArray()

    /** 32-bit BMP, which Android cannot decode by region. */
    private fun bmp(bitmap: Bitmap): ByteArray {
        val size = 54 + bitmap.width * bitmap.height * 4
        val out = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        out.put('B'.code.toByte()).put('M'.code.toByte()).putInt(size).putInt(0).putInt(54)
        out.putInt(40).putInt(bitmap.width).putInt(-bitmap.height).putShort(1).putShort(32)
        repeat(6) { out.putInt(0) }
        val pixels = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
        pixels.forEach { out.putInt(it) }
        return out.array()
    }

    /** One-bit gray PNG, compressed row by row so the test itself stays small in memory. */
    private fun grayPng(width: Int, height: Int): ByteArray {
        val data = ByteArrayOutputStream()
        java.util.zip.DeflaterOutputStream(data).use { deflate ->
            val row = ByteArray(1 + (width + 7) / 8)
            repeat(height) { deflate.write(row) }
        }
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        fun chunk(type: String, body: ByteArray) {
            val crc = java.util.zip.CRC32().apply { update(type.toByteArray()); update(body) }
            out.write(ByteBuffer.allocate(4).putInt(body.size).array())
            out.write(type.toByteArray())
            out.write(body)
            out.write(ByteBuffer.allocate(4).putInt(crc.value.toInt()).array())
        }
        chunk("IHDR", ByteBuffer.allocate(13).putInt(width).putInt(height).put(1).put(0).put(0).put(0).put(0).array())
        chunk("IDAT", data.toByteArray())
        chunk("IEND", ByteArray(0))
        return out.toByteArray()
    }

    private fun zip(name: String, files: Map<String, ByteArray>): Uri {
        val file = File(folder, name)
        ZipOutputStream(file.outputStream()).use { out ->
            for ((entry, bytes) in files) {
                out.putNextEntry(ZipEntry(entry))
                out.write(bytes)
                out.closeEntry()
            }
        }
        return Uri.fromFile(file)
    }
}
