package dev.tiago.tankoreader.render.comic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class ArchiveFormatTest {

    @Test
    fun `the content tells the format, not the name`() {
        for (format in TestArchives.FORMATS) {
            val head = TestArchives.write(format, TestArchives.entries("1.jpg")).copyOf(ArchiveFormat.HEAD_BYTES)
            assertEquals(format, ArchiveFormat.detect(head))
        }
    }

    @Test
    fun `both kinds of RAR are recognized`() {
        for (name in listOf("caminho.cbr", "caminho-rar4.cbr")) {
            val head = File("../tools/fixtures/malicious/$name").readBytes().copyOf(ArchiveFormat.HEAD_BYTES)
            assertEquals(name, ArchiveFormat.RAR, ArchiveFormat.detect(head))
        }
    }

    @Test
    fun `pdf, text and short files are not one of these archives`() {
        // "Rar!" of a version that does not exist yet.
        val futureRar = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x02, 0x00)
        for (head in listOf("%PDF-1.7".toByteArray(), futureRar, ByteArray(512), ByteArray(600) { 'a'.code.toByte() }, ByteArray(0), byteArrayOf(0x50))) {
            assertNull(ArchiveFormat.detect(head))
        }
    }
}
