package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.domain.model.ScanState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs scans one at a time in [scope]. A target is `null` (every root) or a root id.
 *
 * Only requests still **waiting** are deduplicated: a request for a target already queued, or
 * covered by a queued full scan, is dropped. A request made while the same target is **running**
 * is queued, because the running pass may have read its root list or tree before the change
 * (e.g. a folder added during a full scan would otherwise stay empty).
 *
 * An automatic scan (see [ScanState.Scanning.automatic]) becomes a visible one as soon as somebody
 * asks for a scan that waits for it. Until then it is only worth running if still due when its turn
 * comes: the scan before it may have done its work.
 */
class ScanQueue(
    private val scope: CoroutineScope,
    private val scan: suspend (rootId: Long?) -> Unit,
) {
    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val lock = Any()

    /** Targets waiting for their turn (not running), and whether each one is automatic. */
    private val waiting = mutableMapOf<Long?, Boolean>()

    /** Requests accepted and not finished yet (waiting + running). Changed under [lock]. */
    private val pending = MutableStateFlow(0)

    /** Also true for a request just accepted, when [state] is still idle. */
    val isBusy: Boolean get() = pending.value > 0

    /** Returns once every request accepted so far has finished, well or not. */
    suspend fun awaitIdle() {
        pending.first { it == 0 }
    }

    /** [stillDue] is asked when the turn of an [automatic] scan comes, with no other scan running. */
    fun request(rootId: Long?, automatic: Boolean = false, stillDue: () -> Boolean = { true }) {
        synchronized(lock) {
            val running = _state.value
            if (!automatic && running is ScanState.Scanning) _state.value = running.copy(automatic = false)
            val covering = if (null in waiting) null else rootId
            if (covering in waiting) {
                if (!automatic) waiting[covering] = false
                return
            }
            waiting[rootId] = automatic
            pending.value++
        }
        scope.launch {
            var started = false
            try {
                mutex.withLock {
                    started = true
                    val run = synchronized(lock) {
                        val unclaimed = waiting.remove(rootId) ?: false
                        if (unclaimed && !stillDue()) {
                            false
                        } else {
                            // Not shown only if nobody asked for this scan, nor for one after it.
                            _state.value = ScanState.Scanning(rootId, automatic = unclaimed && waiting.values.all { it })
                            true
                        }
                    }
                    if (run) scan(rootId)
                }
            } finally {
                synchronized(lock) {
                    // A job cancelled before its turn must not block later requests for its target.
                    if (!started) waiting -= rootId
                    val left = pending.value - 1
                    if (left == 0) _state.value = ScanState.Idle
                    pending.value = left
                }
            }
        }
    }
}
