package dev.tiago.tankoreader.render.comic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

class DiskReserveTest {

    private val folder = File(".")

    @Test
    fun `a block that ends at the reserve is written, one more byte is not`() {
        val disk = DiskReserve(100) { 164 }
        var written = 0
        disk.write(folder, 64) { written += 64 }
        assertThrows(NotEnoughSpaceException::class.java) { disk.write(folder, 65) { written += 65 } }
        assertEquals(64, written)
    }

    @Test
    fun `writers at the same time never use the same space twice`() {
        val free = AtomicLong(1_000)
        // Slow on purpose: between the answer and the write there is time for another writer.
        val disk = DiskReserve(500) { free.get().also { Thread.sleep(1) } }
        List(4) {
            thread {
                try {
                    repeat(50) { disk.write(folder, 30) { free.addAndGet(-30) } }
                } catch (_: NotEnoughSpaceException) {
                    // expected
                }
            }
        }.forEach { it.join(10_000) }
        assertEquals(1_000L - 16 * 30, free.get())
    }
}
