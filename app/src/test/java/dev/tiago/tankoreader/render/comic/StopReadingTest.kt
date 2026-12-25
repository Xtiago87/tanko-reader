package dev.tiago.tankoreader.render.comic

import dev.tiago.tankoreader.render.PageRendererException
import kotlinx.coroutines.runBlocking
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.util.Random
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Closing a comic in the middle of a long page, in the formats that open any page directly. */
class StopReadingTest {

    @get:Rule val folder = TemporaryFolder()

    @get:Rule val timeout: Timeout = Timeout.seconds(60)

    /** The thread "reader" waits at its first read until [go], and then each read takes [PAUSE_MS]. */
    private class SlowChannel(bytes: ByteArray, private val memory: SeekableInMemoryByteChannel = SeekableInMemoryByteChannel(bytes)) :
        SeekableByteChannel by memory {
        val reached = CountDownLatch(1)
        val go = CountDownLatch(1)

        override fun read(destination: ByteBuffer): Int {
            if (Thread.currentThread().name == "reader") {
                reached.countDown()
                go.await()
                Thread.sleep(PAUSE_MS)
            }
            return memory.read(destination)
        }
    }

    private fun stopsInTheMiddle(format: ArchiveFormat, bytes: ByteArray, page: Int) {
        val channel = SlowChannel(bytes)
        val limits = ComicLimits(maxPageBytes = 1L shl 30, maxDecoderBytes = 96L shl 20)
        val pages = runBlocking { ComicPages.open(channel, format, folder.root, DiskReserve(0) { Long.MAX_VALUE }, limits) }
        var result: Result<ByteArray>? = null
        val reader = thread(name = "reader") { result = runCatching { pages.read(page) } }
        assertTrue(channel.reached.await(5, TimeUnit.SECONDS))
        pages.stop()
        assertTrue("$format: only close() closes the file", channel.isOpen)
        channel.go.countDown()
        reader.join(1_500)
        assertTrue("$format is still reading", !reader.isAlive)
        val error = result!!.exceptionOrNull()
        assertTrue("$format: $error", error is PageRendererException.Unreadable)
        assertTrue(channel.isOpen)
        pages.close()
        assertTrue(!channel.isOpen)
    }

    @Test
    fun `a long page of a CBZ or a CBT stops being read`() {
        val long = ByteArray(16 shl 20).also { Random(1).nextBytes(it) }
        for (format in listOf(ArchiveFormat.ZIP, ArchiveFormat.TAR)) {
            stopsInTheMiddle(format, TestArchives.write(format, listOf(TestEntry("1.png", long))), 0)
        }
    }

    /** Its second page unpacks to 65 MB from a few bytes: it would come whole after a single read. */
    @Test
    fun `a long page of a CBR that is not solid stops being read`() {
        stopsInTheMiddle(ArchiveFormat.RAR, javaClass.classLoader!!.getResourceAsStream("bomba-bytes-separada.cbr")!!.use { it.readBytes() }, 1)
    }

    private companion object {
        const val PAUSE_MS = 20L
    }
}
