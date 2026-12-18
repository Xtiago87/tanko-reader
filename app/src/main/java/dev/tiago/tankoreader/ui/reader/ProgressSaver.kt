package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Saves the reading position on every page change, cheaply (AGENTS.md §5): one write at a time,
 * intermediate pages skipped when the user flips faster than the database writes (conflated), and
 * the same page never written twice in a row. [flush] writes the last page after the reader's
 * scope is gone (screen closed, next chapter opened), on a scope that outlives it.
 *
 * The [lastPage] is never skipped: it is what marks the chapter as read. When the user reaches it
 * and goes back while an earlier write is still running, the page they went back to replaces it in
 * the conflated queue, so it is written first (the repository keeps a finished chapter read, see
 * RoomReaderRepository.saveProgress).
 * Not thread-safe: call from the main thread.
 */
class ProgressSaver(
    scope: CoroutineScope,
    private val lastPage: Int,
    private val save: suspend (page: Int) -> Unit,
) {
    private val requests = Channel<Int>(Channel.CONFLATED)
    private var latest: Int? = null
    private var saved: Int? = null

    /** The last page was requested and is not written yet (replaced in the queue, or its write was cut short). */
    private var reachedEnd = false

    init {
        scope.launch {
            for (page in requests) {
                if (reachedEnd) {
                    if (saved != lastPage) write(lastPage)
                    // Cleared only once the write returned: if the reader closes mid-write (cancelled),
                    // flush still knows the chapter was finished.
                    reachedEnd = false
                }
                if (page != saved) write(page)
            }
        }
    }

    fun onPage(page: Int) {
        latest = page
        if (page == lastPage) reachedEnd = true
        requests.trySend(page)
    }

    /** Writes what was requested and not written yet: the last page if it was reached, then the latest page. */
    fun flush(outlive: CoroutineScope) {
        requests.close()
        val pending = mutableListOf<Int>()
        if (reachedEnd && saved != lastPage) pending += lastPage
        reachedEnd = false
        val page = latest
        if (page != null && page != (pending.lastOrNull() ?: saved)) pending += page
        if (pending.isEmpty()) return
        saved = pending.last()
        outlive.launch { pending.forEach { save(it) } }
    }

    private suspend fun write(page: Int) {
        save(page)
        saved = page
    }
}
