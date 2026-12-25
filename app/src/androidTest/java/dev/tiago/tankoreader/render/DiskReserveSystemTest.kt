package dev.tiago.tankoreader.render

import android.system.ErrnoException
import android.system.OsConstants
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.render.comic.NotEnoughSpaceException
import dev.tiago.tankoreader.render.comic.makeFolders
import dev.tiago.tankoreader.testing.FullDisk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue

/** What the system answers when the cache is written. Instrumented because [ErrnoException] only exists on Android. */
@RunWith(AndroidJUnit4::class)
class DiskReserveSystemTest {

    private val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "disk-test")

    @Before
    fun setUp() {
        root.deleteRecursively()
        root.mkdirs()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    /** Does every step of a write; the one that is refused throws. */
    private fun writeEverything(full: FullDisk) {
        val folder = File(root, "a")
        full.disk.createFolder(folder)
        full.disk.create(File(folder, "1")).use {
            it.write(ByteArray(10_000))
            it.flush()
        }
    }

    private val steps = FullDisk.At.entries - FullDisk.At.RENAME

    @Test
    fun aFullDeviceIsLackOfSpaceInEveryStepOfTheWriteAlsoInFlushAndClose() {
        for (at in steps) assertThrows("$at", NotEnoughSpaceException::class.java) { writeEverything(FullDisk(at)) }
    }

    @Test
    fun aRefusedPermissionIsNotLackOfSpace() {
        for (at in steps) {
            val error = assertThrows("$at", Exception::class.java) { writeEverything(FullDisk(at, errno = OsConstants.EACCES)) }
            assertTrue("$at: $error", error !is NotEnoughSpaceException)
            val errno = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<ErrnoException>().single().errno
            assertEquals("$at", OsConstants.EACCES, errno)
        }
    }

    /** The folder is created by someone else between the check and the call to the system. */
    private class CreatedMeanwhile(path: String, private val create: File.() -> Unit) : File(path) {
        private var checks = 0

        override fun mkdirs(): Boolean {
            File(path).create()
            return false
        }

        override fun isDirectory() = checks++ > 0 && super.isDirectory()
    }

    @Test
    fun aFolderCreatedByAnotherDocumentMeanwhileIsFine() {
        val folder = CreatedMeanwhile(File(root, "b/c").path) { mkdirs() }
        makeFolders(folder)
        assertTrue(File(root, "b/c").isDirectory)
    }

    @Test
    fun aFileWhereTheFolderShouldBeIsStillAnError() {
        val folder = CreatedMeanwhile(File(root, "d").path) { writeText("x") }
        val error = assertThrows(ErrnoException::class.java) { makeFolders(folder) }
        assertEquals(OsConstants.EEXIST, error.errno)
    }

    /** Many documents opening right after the system cleared the cache. */
    @Test
    fun manyThreadsCreatingTheSameFoldersNeverFail() {
        repeat(200) { round ->
            val failures = ConcurrentLinkedQueue<Throwable>()
            List(4) { n -> Thread { runCatching { makeFolders(File(root, "$round/x/y/${n % 2}")) }.onFailure(failures::add) } }
                .onEach { it.start() }.forEach { it.join(10_000) }
            assertEquals(emptyList<Throwable>(), failures.toList())
            for (n in 0..1) assertTrue(File(root, "$round/x/y/$n").isDirectory)
        }
    }
}
