package dev.tiago.tankoreader.render.comic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UnpackCacheTest {

    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `each document has its own folder`() {
        val cache = UnpackCache(folder.root)
        assertNotEquals(cache.newDirectory(), cache.newDirectory())
    }

    @Test
    fun `what a killed process left is deleted, and what this one uses stays`() {
        val left = UnpackCache(folder.root).newDirectory().apply { mkdirs() }.also { File(it, "00000").writeText("x") }
        val cache = UnpackCache(folder.root)
        val inUse = cache.newDirectory().apply { mkdirs() }

        cache.deleteLeftovers()

        assertFalse(left.exists())
        assertTrue(inUse.exists())
    }
}
