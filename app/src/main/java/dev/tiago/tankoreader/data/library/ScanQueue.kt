package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.domain.model.ScanState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 */
class ScanQueue(
    private val scope: CoroutineScope,
    private val scan: suspend (rootId: Long?) -> Unit,
) {
    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val lock = Any()

    /** Targets waiting for their turn (not running). */
    private val waiting = mutableSetOf<Long?>()

    /** Requests accepted and not finished yet (waiting + running). */
    private var pending = 0

    fun request(rootId: Long?) {
        synchronized(lock) {
            if (null in waiting || rootId in waiting) return
            waiting += rootId
            pending++
        }
        scope.launch {
            var started = false
            try {
                mutex.withLock {
                    started = true
                    synchronized(lock) { waiting -= rootId }
                    _state.value = ScanState.Scanning(rootId)
                    scan(rootId)
                }
            } finally {
                synchronized(lock) {
                    // A job cancelled before its turn must not block later requests for its target.
                    if (!started) waiting -= rootId
                    pending--
                    if (pending == 0) _state.value = ScanState.Idle
                }
            }
        }
    }
}
