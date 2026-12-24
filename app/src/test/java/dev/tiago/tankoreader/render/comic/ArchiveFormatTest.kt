package dev.tiago.tankoreader.render.comic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArchiveFormatTest {

    @Test
    fun `the content tells the format, not the name`() {
        for (format in ArchiveFormat.entries) {
            val head = TestArchives.write(format, TestArchives.entries("1.jpg")).copyOf(ArchiveFormat.HEAD_BYTES)
            assertEquals(format, ArchiveFormat.detect(head))
        }
    }

    @Test
    fun `pdf, rar, text and short files are not one of these archives`() {
        val rar = byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00)
        for (head in listOf("%PDF-1.7".toByteArray(), rar, ByteArray(512), ByteArray(600) { 'a'.code.toByte() }, ByteArray(0), byteArrayOf(0x50))) {
            assertNull(ArchiveFormat.detect(head))
        }
    }
}
