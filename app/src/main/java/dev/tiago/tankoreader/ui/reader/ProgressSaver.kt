package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Saves the reading position on every page change, cheaply (AGENTS.md §5): one write at a time,
 * intermediate pages skipped when the user flips faster than the database writes (conflated), and
 * the same page never written twice in a row. [flush] writes the last page after the reader's
 * scope is gone (screen closed, next chapter opened), on a scope that outlives it.
 * Not thread-safe: call from the main thread.
 */
class ProgressSaver(
    scope: CoroutineScope,
    private val save: suspend (page: Int) -> Unit,
) {
    private val requests = Channel<Int>(Channel.CONFLATED)
    private var latest: Int? = null
    private var saved: Int? = null

    init {
        scope.launch {
            for (page in requests) {
                if (page == saved) continue
                save(page)
                saved = page
            }
        }
    }

    fun onPage(page: Int) {
        latest = page
        requests.trySend(page)
    }

    /** Writes the last requested page if it has not been written yet. */
    fun flush(outlive: CoroutineScope) {
        requests.close()
        val page = latest ?: return
        if (page != saved) {
            saved = page
            outlive.launch { save(page) }
        }
    }
}
