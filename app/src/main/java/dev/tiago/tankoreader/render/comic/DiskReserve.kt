package dev.tiago.tankoreader.render.comic

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** There is no space on the device, or writing more would leave too little. Not a problem of the file. */
class NotEnoughSpaceException(cause: Throwable? = null) : IOException("Not enough free space", cause)

/**
 * Keeps [minFreeBytes] free on the device while the pages of solid archives are unpacked. One for the
 * whole app, because the reader and the covers may be unpacking at the same time.
 *
 * What the app writes to its cache goes through here, so that the system saying the device is full
 * (ENOSPC) becomes a [NotEnoughSpaceException]. Reading the document must stay out of it.
 */
@Singleton
class DiskReserve internal constructor(
    private val minFreeBytes: Long,
    private val makeFolder: (File) -> Unit = ::makeFolders,
    private val openFile: (File) -> OutputStream = ::FileOutputStream,
    private val usableSpace: (File) -> Long,
) {

    @Inject constructor() : this(MIN_FREE_BYTES, usableSpace = File::getUsableSpace)

    /** Creates [folder] if it is not there: the system may clear the cache at any time. */
    internal fun createFolder(folder: File) = writing { makeFolder(folder) }

    internal fun create(file: File): OutputStream = CacheOutput(writing { openFile(file) })

    private class CacheOutput(private val out: OutputStream) : OutputStream() {
        override fun write(byte: Int) = writing { out.write(byte) }
        override fun write(bytes: ByteArray, offset: Int, length: Int) = writing { out.write(bytes, offset, length) }
        override fun flush() = writing { out.flush() }
        override fun close() = writing { out.close() }
    }

    /**
     * Runs [write], which adds [bytes] to a file in [folder], if the reserve is still whole after it.
     * One writer at a time, so two never count on the same space; unpacking the block is done before,
     * outside of this.
     */
    @Synchronized
    internal fun write(folder: File, bytes: Int, write: () -> Unit) {
        if (usableSpace(folder) - bytes < minFreeBytes) throw NotEnoughSpaceException()
        write()
    }

    private companion object {
        const val MIN_FREE_BYTES = 200L shl 20

        inline fun <T> writing(step: () -> T): T = try {
            step()
        } catch (e: Exception) {
            throw if (generateSequence<Throwable>(e) { it.cause }.any(::isNoSpace)) NotEnoughSpaceException(e) else e
        }

        fun isNoSpace(e: Throwable) = e is ErrnoException && e.errno == OsConstants.ENOSPC

    }
}

/** mkdirs only answers false: the call to the system says why. */
internal fun makeFolders(folder: File) {
    if (folder.mkdirs() || folder.isDirectory) return
    folder.parentFile?.let(::makeFolders)
    try {
        Os.mkdir(folder.path, OsConstants.S_IRWXU)
    } catch (e: ErrnoException) {
        // Another document may have created it meanwhile. A file with that name is still an error.
        if (e.errno != OsConstants.EEXIST || !folder.isDirectory) throw e
    }
}
