package dev.tiago.tankoreader.render.comic

import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Writing more would leave too little free space on the device. Not a problem of the file. */
class NotEnoughSpaceException : IOException("Not enough free space")

/**
 * Keeps [minFreeBytes] free on the device while the pages of 7z files are unpacked. One for the
 * whole app, because the reader and the covers may be unpacking at the same time.
 */
@Singleton
class DiskReserve internal constructor(private val minFreeBytes: Long, private val usableSpace: (File) -> Long) {

    @Inject constructor() : this(MIN_FREE_BYTES, File::getUsableSpace)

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
    }
}
