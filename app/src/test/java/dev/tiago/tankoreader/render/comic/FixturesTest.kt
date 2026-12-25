package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRendererException
import kotlinx.coroutines.runBlocking
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer

/** The files of tools/fixtures with the limits of the app. */
class FixturesTest {

    @get:Rule val folder = TemporaryFolder()

    private fun open(path: String): ComicPages = runBlocking {
        val bytes = checkNotNull(javaClass.classLoader!!.getResourceAsStream(path)) { path }.use { it.readBytes() }
        val format = ArchiveFormat.detect(bytes.copyOf(ArchiveFormat.HEAD_BYTES))!!
        ComicPages.open(SeekableInMemoryByteChannel(bytes), format, File(folder.root, "cache"), DiskReserve(0) { Long.MAX_VALUE })
    }

    private fun ComicPages.page(index: Int): ByteArray = runBlocking {
        prepare(index)
        read(index)
    }

    /** Width and height in the header of a PNG. */
    private fun pngSize(bytes: ByteArray) = ByteBuffer.wrap(bytes).run { getInt(16) to getInt(20) }

    @Test
    fun `library comics have only their pages`() {
        val pages = mapOf("Maré de Papel/Cap 01.cbz" to 11, "Maré de Papel/Cap 02.cb7" to 6, "Maré de Papel/Cap 03.CBT" to 6, "Torre de Neblina/Ep 01.cbz" to 3) +
            mapOf("Farol de Sal/Cap 01.cbr" to 11, "Farol de Sal/Cap 02.CBR" to 6, "Farol de Sal/Cap 03.cbr" to 6, "Farol de Sal/Cap 04.cbr" to 6)
        for ((path, count) in pages) {
            open("Quadrinhos/$path").use { comic ->
                assertEquals(path, count, comic.pageCount)
                val sizes = (0 until count).map { pngSize(comic.page(it)) }.toSet()
                assertEquals(setOf(if (count == 3) 800 to 8000 else 600 to 1200), sizes)
            }
        }
    }

    @Test
    fun `a page that unpacks to 65 MB fails alone`() {
        for (name in listOf("bomba-bytes.cbz", "bomba-bytes-separada.cbr")) open(name).use { comic ->
            assertEquals(200 to 300, pngSize(comic.page(0)))
            assertThrows(PageRendererException.PageFailed::class.java) { comic.page(1) }
            assertEquals(200 to 300, pngSize(comic.page(0)))
        }
    }

    @Test
    fun `hostile paths and links stay harmless`() {
        open("caminho.cbz").use { comic ->
            assertEquals(3, comic.pageCount) // The link is not one.
            repeat(3) { assertEquals(200 to 300, pngSize(comic.page(it))) }
        }
        assertTrue(folder.root.walk().none { it.isFile })
    }
}
