package dev.tiago.tankoreader.testing

import android.system.ErrnoException
import android.system.OsConstants
import dev.tiago.tankoreader.render.comic.DiskReserve
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * A cache where the system refuses the step [at] while [isFull], with the exceptions Android throws.
 * The reserve of the app sees plenty of space, so only the system can say no. [onlyFile] limits it to the files with that name.
 * With another [errno], such as EACCES, the refusal has nothing to do with space.
 */
class FullDisk(private val at: At, private val onlyFile: String? = null, private val errno: Int = OsConstants.ENOSPC) {
    enum class At { FOLDER, CREATE, WRITE, FLUSH, CLOSE, RENAME }

    @Volatile var isFull = true

    internal val disk = DiskReserve(
        minFreeBytes = 0,
        makeFolder = { if (fails(At.FOLDER)) throw refusal("mkdir") else it.mkdirs() },
        openFile = { file ->
            if (fails(At.CREATE, file)) throw FileNotFoundException("$file: open failed").apply { initCause(refusal("open")) }
            Output(file)
        },
        usableSpace = { Long.MAX_VALUE },
    )

    private fun refusal(function: String) = ErrnoException(function, errno)

    private fun fails(step: At, file: File? = null) = isFull && step == at && (onlyFile == null || file?.name == onlyFile)

    private inner class Output(private val file: File) : OutputStream() {
        private val out = FileOutputStream(file)
        private var written = 0

        override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            if (fails(At.WRITE, file) && written + length > FITS) {
                out.write(bytes, offset, FITS - written)
                written = FITS
                throw IOException("write failed", refusal("write"))
            }
            out.write(bytes, offset, length)
            written += length
        }

        override fun flush() {
            if (fails(At.FLUSH, file)) throw IOException("fsync failed", refusal("fsync"))
            out.flush()
        }

        override fun close() {
            out.close()
            if (fails(At.CLOSE, file)) throw IOException("close failed", refusal("close"))
            if (fails(At.RENAME, file)) file.delete()
        }
    }

    companion object {
        /** Enough for the header of an image: the file left behind looks like a good one. */
        private const val FITS = 2048

        fun noSpace(function: String) = ErrnoException(function, OsConstants.ENOSPC)
    }
}
