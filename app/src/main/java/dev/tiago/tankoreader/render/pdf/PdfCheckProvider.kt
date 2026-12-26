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

/**
 * Opens a PDF in a separate process first, for Android 8.0 and 8.1 only (#93).
 *
 * There the platform checks PDFium's global "last error" after every call, and nothing ever clears
 * it: once a corrupted or password-protected file fails to open, every PDF fails until the process
 * dies, even the ones already open. Android 9 dropped those checks. So a file only reaches the
 * PdfRenderer of the app after opening here, and this process is thrown away when one fails.
 */
class PdfCheckProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        isCheckProcess = true
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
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
        return Bundle().apply {
            putInt(KEY_RESULT, result)
            putInt(KEY_PID, Process.myPid())
        }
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

        private const val TAG = "PdfCheck"
        private const val KEY_FILE = "file"
        private const val KEY_RESULT = "result"
        private const val KEY_PID = "pid"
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
                val reply = ask(context, uri, fd) ?: return@repeat

                val result = reply.getInt(KEY_RESULT)
                if (result == RESULT_OK) return
                Process.killProcess(reply.getInt(KEY_PID))
                if (result == RESULT_PASSWORD) throw SecurityException("PDF is password protected")
                if (result == RESULT_OUT_OF_MEMORY) throw OutOfMemoryError("Not enough memory to check the PDF")
                throw IOException("PDF is corrupted")
            }
            throw PageRendererException.Unreadable(IOException("PDF could not be checked"))
        }

        /** Null if the check process did not answer: killed after another file, or crashed by this one. */
        private fun ask(context: Context, uri: Uri, fd: ParcelFileDescriptor): Bundle? = try {
            // Unstable: the death of the check process must not take the app down with it.
            context.contentResolver.acquireUnstableContentProviderClient(uri)?.use {
                it.call("check", null, Bundle().apply { putParcelable(KEY_FILE, fd) })
            }
        } catch (e: RemoteException) {
            null.also { Log.w(TAG, "PDF check failed", e) }
        } catch (e: RuntimeException) { // Thrown there and rethrown here by the Binder.
            null.also { Log.w(TAG, "PDF check failed", e) }
        }
    }
}
