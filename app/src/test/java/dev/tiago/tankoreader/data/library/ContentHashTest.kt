package dev.tiago.tankoreader.data.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ContentHashTest {

    @get:Rule val folder = TemporaryFolder()

    private val large = ByteArray(ContentHash.BLOCK_BYTES * 4) { (it % 251).toByte() }

    private fun hash(bytes: ByteArray, listedSize: Long = bytes.size.toLong()): String? {
        val file: File = folder.newFile().apply { writeBytes(bytes) }
        return file.inputStream().use { ContentHash.of(it, listedSize) }
    }

    private fun ByteArray.changedAt(index: Int) = copyOf().also { it[index] = (it[index] + 1).toByte() }

    @Test
    fun `same content has the same hash and a change at either end changes it`() {
        assertNotNull(hash(large))
        assertEquals(hash(large), hash(large.copyOf()))
        assertNotEquals(hash(large), hash(large.changedAt(0)))
        assertNotEquals(hash(large), hash(large.changedAt(large.size - 1)))
    }

    @Test
    fun `middle of a large file is not read`() {
        assertEquals(hash(large), hash(large.changedAt(large.size / 2)))
    }

    @Test
    fun `every byte of a file up to two blocks counts`() {
        for (size in listOf(1, ContentHash.BLOCK_BYTES, ContentHash.BLOCK_BYTES + 1, ContentHash.BLOCK_BYTES * 2)) {
            val bytes = large.copyOf(size)
            assertNotEquals("size $size", hash(bytes), hash(bytes.changedAt(size / 2)))
        }
    }

    @Test
    fun `empty file or one that is not the listed size has no hash`() {
        assertNull(hash(ByteArray(0)))
        assertNull(hash(large, listedSize = large.size - 1L))
        assertNull(hash(large, listedSize = large.size + 1L))
    }
}
