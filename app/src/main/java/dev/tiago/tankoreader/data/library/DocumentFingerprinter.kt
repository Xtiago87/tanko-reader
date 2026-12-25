package dev.tiago.tankoreader.data.library

import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest
import javax.inject.Inject

/** Identifies a file by its content, reading only a small, fixed part of it. */
interface DocumentFingerprinter {
    /**
     * Null when the content cannot be verified: unreadable, not seekable, or no longer
     * [sizeBytes] long (e.g. still being copied). Never throws. Blocking: call on an I/O thread.
     */
    fun fingerprint(documentUri: String, sizeBytes: Long): String?
}

class SafDocumentFingerprinter @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DocumentFingerprinter {

    override fun fingerprint(documentUri: String, sizeBytes: Long): String? = try {
        context.contentResolver.openFileDescriptor(documentUri.toUri(), "r")?.let { descriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { ContentHash.of(it, sizeBytes) }
        }
    } catch (e: Exception) {
        // A provider may answer with any exception (UnsupportedOperationException, for one), and one
        // refused file must not stop the others. Nothing here suspends, so no cancellation is lost.
        Log.w(TAG, "File could not be fingerprinted", e)
        null
    }

    private companion object {
        const val TAG = "Fingerprint"
    }
}

/**
 * SHA-256 of the first and last [BLOCK_BYTES] of a file (the whole file when it is smaller). In a
 * PDF the end usually holds the cross-reference table, with the position of every object, and the
 * trailer, so different PDFs of the same size tend to differ there. A CBZ or CB7 ends with the index
 * of the archive, with sizes and checksums; a CBR or a CBT has no index there, so in them the first
 * page decides. A change only in the middle that keeps the size and both ends is not noticed.
 */
object ContentHash {
    const val BLOCK_BYTES = 64 * 1024

    fun of(input: FileInputStream, sizeBytes: Long): String? {
        val channel = input.channel
        if (sizeBytes <= 0 || channel.size() != sizeBytes) return null
        val digest = MessageDigest.getInstance("SHA-256")
        val headEnd = minOf(sizeBytes, BLOCK_BYTES.toLong())
        val tailStart = maxOf(headEnd, sizeBytes - BLOCK_BYTES)
        if (!digest.addRange(channel, 0, headEnd) || !digest.addRange(channel, tailStart, sizeBytes)) return null
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** False when the file ends before [end]. */
    private fun MessageDigest.addRange(channel: FileChannel, start: Long, end: Long): Boolean {
        val buffer = ByteBuffer.allocate((end - start).toInt())
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, start + buffer.position()) < 0) return false
        }
        buffer.flip()
        update(buffer)
        return true
    }
}
