package dev.tiago.tankoreader.render.pdf

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.RemoteException
import android.util.Log
import androidx.core.net.toUri
import dev.tiago.tankoreader.render.PageRendererException
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Opens a PDF in a separate process first, for Android 8.0 and 8.1 only (#93).
 *
 * There the platform checks PDFium's global "last error" after every call, and nothing ever clears
 * it: once a corrupted or password-protected file fails to open, every PDF fails until the process
 * dies, even the ones already open. Android 9 dropped those checks. So a file only reaches the
 * PdfRenderer of the app after opening here. Once one fails, this process ends itself when the next
 * file arrives, and that file is checked in a new one.
 *
 * Known limits:
 * - Only opening is checked. A PDF whose pages have a damaged stream opens, and those pages may
 *   come out blank. The files opened after it are not affected.
 * - A file that hangs the check holds the PDFs opened after it, in the reader and in the covers, for
 *   up to [TIME_LIMIT_MILLIS], even if the caller is cancelled (#105). Every new attempt to open that
 *   file waits that long again.
 */
class PdfCheckProvider : ContentProvider() {

    /** A file failed here, so PDFium would refuse any other. */
    @Volatile
    private var isSpoiled = false

    private val watchdog = Executors.newSingleThreadScheduledExecutor()

    override fun onCreate(): Boolean {
        isCheckProcess = true
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle = try {
        withTimeLimit { check(extras) }
    } catch (e: Throwable) {
        // Dying is an answer the app understands. An Error that escaped to the Binder would reach the
        // app as an empty Bundle on 8.0, and on 8.1 hold it for minutes behind a crash dialog.
        Log.e(TAG, "PDF check failed", e)
        Process.killProcess(Process.myPid())
        throw e
    }

    /**
     * Ends this process if [block] takes longer than [TIME_LIMIT_MILLIS]: nothing else stops a PDFium
     * that hangs. Either the answer or the watchdog wins, never both, so a late watchdog cannot end the
     * process after the answer or while it checks the next file.
     */
    private fun withTimeLimit(block: () -> Bundle): Bundle {
        val isPending = AtomicBoolean(true)
        val timeout = watchdog.schedule({
            if (isPending.getAndSet(false)) {
                Log.e(TAG, "PDF check timed out")
                Process.killProcess(Process.myPid())
            }
        }, TIME_LIMIT_MILLIS, TimeUnit.MILLISECONDS)
        val answer = block()
        check(isPending.getAndSet(false)) { "Finished too late" }
        timeout.cancel(false)
        return answer
    }

    private fun check(extras: Bundle?): Bundle {
        check(!isSpoiled) { "Another file failed in this process" }
        @Suppress("DEPRECATION") // The typed getParcelable is from Android 13.
        val fd = requireNotNull(extras?.getParcelable<ParcelFileDescriptor>(KEY_FILE))
        val result = fd.use {
            try {
                PdfRenderer(it).close()
                RESULT_OK
            } catch (_: SecurityException) {
                RESULT_PASSWORD
            } catch (_: Exception) {
                RESULT_CORRUPTED
            } catch (_: OutOfMemoryError) {
                RESULT_OUT_OF_MEMORY
            }
        }
        isSpoiled = result != RESULT_OK
        return Bundle().apply { putInt(KEY_RESULT, result) }
    }

    override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, where: String?, args: Array<String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?): Int = 0

    companion object {
        /** True in the process of this provider. Set before Application.onCreate runs there. */
        @Volatile
        var isCheckProcess = false
            private set

        /**
         * Far above any good file. On an emulator, 1 GB with a damaged index, which PDFium reads whole,
         * takes 1.8 s, and an intact one 15 ms. It also lets a slow card read 1 GB at 17 MB/s.
         */
        const val TIME_LIMIT_MILLIS = 60_000L

        private const val TAG = "PdfCheck"
        private const val KEY_FILE = "file"
        private const val KEY_RESULT = "result"
        private const val NO_ANSWER = -1
        private const val RESULT_OK = 0
        private const val RESULT_PASSWORD = 1
        private const val RESULT_CORRUPTED = 2
        private const val RESULT_OUT_OF_MEMORY = 3
        private const val MAX_ATTEMPTS = 3

        /**
         * Throws what PdfRenderer would throw for [fd], leaving the engine of this process intact, or
         * [PageRendererException.Unreadable] if the check itself failed: that says nothing about the file.
         * Blocking. One file at a time: a failure spoils the check process for any other file in it.
         */
        @Synchronized
        fun check(context: Context, fd: ParcelFileDescriptor) {
            val uri = "content://${context.packageName}.pdfcheck".toUri()
            repeat(MAX_ATTEMPTS) {
                val start = System.nanoTime()
                val result = ask(context, uri, fd)
                if (result == RESULT_OK) return
                when (result) {
                    RESULT_PASSWORD -> throw SecurityException("PDF is password protected")
                    RESULT_CORRUPTED -> throw IOException("PDF is corrupted")
                    RESULT_OUT_OF_MEMORY -> throw OutOfMemoryError("Not enough memory to check the PDF")
                    // Anything else is not an answer: try again.
                }
                // Same clock as the watchdog, started before it. This file hung, and would hang again.
                if (System.nanoTime() - start >= TimeUnit.MILLISECONDS.toNanos(TIME_LIMIT_MILLIS)) {
                    throw PageRendererException.Unreadable(IOException("PDF check timed out"))
                }
            }
            throw PageRendererException.Unreadable(IOException("PDF could not be checked"))
        }

        /**
         * [NO_ANSWER] if the check process ended itself because of an earlier file, died or timed out on
         * this one, or sent back a Bundle without a result.
         */
        private fun ask(context: Context, uri: Uri, fd: ParcelFileDescriptor): Int = try {
            // Unstable: the death of the check process must not take the app down with it.
            context.contentResolver.acquireUnstableContentProviderClient(uri)?.use {
                it.call("check", null, Bundle().apply { putParcelable(KEY_FILE, fd) })?.getInt(KEY_RESULT, NO_ANSWER)
            } ?: NO_ANSWER
        } catch (e: RemoteException) {
            NO_ANSWER.also { Log.w(TAG, "PDF check failed", e) }
        } catch (e: RuntimeException) { // Thrown there and rethrown here by the Binder.
            NO_ANSWER.also { Log.w(TAG, "PDF check failed", e) }
        }
    }
}
