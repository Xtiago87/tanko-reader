package dev.tiago.tankoreader.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.io.FileNotFoundException
import java.util.concurrent.Executors

// Shared by the engines (PDF and comics).

/** One thread per open document: neither PdfRenderer nor the archive libraries are thread-safe. */
internal fun newRenderDispatcher(name: String): ExecutorCoroutineDispatcher =
    Executors.newSingleThreadExecutor { runnable ->
        Thread({
            // Below the UI and RenderThread, so a render never steals a frame from a swipe.
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            runnable.run()
        }, name)
    }.asCoroutineDispatcher()

internal fun Context.openForReading(uri: Uri): ParcelFileDescriptor = try {
    contentResolver.openFileDescriptor(uri, "r") ?: throw PageRendererException.Unreadable()
} catch (e: FileNotFoundException) {
    throw PageRendererException.Unreadable(e)
} catch (e: SecurityException) {
    throw PageRendererException.Unreadable(e)
} catch (e: IllegalArgumentException) {
    // Before opening a document of a tree, Android checks that it is still in the tree. For a deleted
    // file the check itself fails: "Failed to determine if … is child of …" (#104).
    throw PageRendererException.Missing(e)
}

/** 64 MB at ARGB_8888; far above any screen-sized render, below what crashes a phone. */
private const val MAX_BITMAP_PIXELS = 16L * 1024 * 1024

internal fun newWhiteBitmap(width: Int, height: Int): Bitmap {
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    // An absurd size (a huge page, a bad caller) is refused before trying to allocate it.
    if (w.toLong() * h > MAX_BITMAP_PIXELS) {
        throw PageRendererException.PageFailed(IllegalArgumentException("Bitmap $w x $h is too large"))
    }
    return try {
        createBitmap(w, h).apply { eraseColor(Color.WHITE) }
    } catch (e: OutOfMemoryError) {
        throw PageRendererException.OutOfMemory(e)
    } catch (e: IllegalArgumentException) {
        throw PageRendererException.PageFailed(e)
    }
}
