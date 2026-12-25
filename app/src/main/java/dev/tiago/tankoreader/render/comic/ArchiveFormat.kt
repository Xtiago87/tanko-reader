package dev.tiago.tankoreader.render.comic

import org.apache.commons.compress.archivers.tar.TarUtils

/**
 * Archives a comic can be in, told by their first bytes: a CBZ that is really a 7z opens too.
 * RAR (CBR) is part 2 of #72: a new entry here plus its [SequentialArchive].
 */
enum class ArchiveFormat {
    ZIP,
    SEVEN_Z,
    TAR,
    ;

    companion object {
        /** Bytes [detect] needs: one TAR header. */
        const val HEAD_BYTES = 512

        private val ZIP_FILE = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        private val ZIP_EMPTY = byteArrayOf(0x50, 0x4B, 0x05, 0x06)
        private val SEVEN_Z_FILE = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)

        /** Null when [head] is not the start of a supported archive (a PDF, for one). */
        fun detect(head: ByteArray): ArchiveFormat? = when {
            head.startsWith(ZIP_FILE) || head.startsWith(ZIP_EMPTY) -> ZIP
            head.startsWith(SEVEN_Z_FILE) -> SEVEN_Z
            // TAR has no signature at the start; every header has a checksum, in old and new variants.
            isTarHeader(head) -> TAR
            else -> null
        }

        private fun isTarHeader(head: ByteArray): Boolean = head.size >= HEAD_BYTES && try {
            TarUtils.verifyCheckSum(head.copyOf(HEAD_BYTES))
        } catch (_: IllegalArgumentException) {
            false // No octal number where the checksum should be.
        }

        private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
            size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
    }
}
