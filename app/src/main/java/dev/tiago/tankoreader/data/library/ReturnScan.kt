package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.domain.model.ScanState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Decides when coming back to the app scans the library (issue #56). A return never starts a scan
 * beside a running one, nor less than [MIN_INTERVAL_MS] after the last full scan ended. A return
 * that comes too early is not lost, because the user may have just saved a file: one scan waits for
 * the interval, however many times the app was left meanwhile. It is dropped if another full scan,
 * manual or automatic, starts first, or the app is left again (the next return asks again).
 *
 * [onBackground] and [onForeground] are called from the main thread; [now] is a clock in millis.
 */
class ReturnScan(
    private val scope: CoroutineScope,
    private val state: StateFlow<ScanState>,
    private val now: () -> Long,
    private val requestScan: (stillDue: () -> Boolean) -> Unit,
) {
    /** False until the app is left once: opening it is not a return. */
    private var inBackground = false
    @Volatile private var waiting: Job? = null

    /** [fullScansStarted] when the app came back. */
    @Volatile private var startedBefore = 0

    /** The app came back, and neither the scan for it nor another full one has started since. */
    val isDue: Boolean get() = waiting?.isActive == true && fullScansStarted.get() == startedBefore

    private val fullScansStarted = AtomicInteger()
    @Volatile private var lastFullScanEnd: Long? = null

    fun onBackground() {
        inBackground = true
        waiting?.cancel()
    }

    fun onForeground() {
        if (!inBackground) return
        inBackground = false
        // A scan already running does not count: it may have listed the folder before the file was there.
        val startedBefore = fullScansStarted.get()
        this.startedBefore = startedBefore
        waiting = scope.launch {
            while (true) {
                state.first { it is ScanState.Idle }
                if (fullScansStarted.get() != startedBefore) return@launch
                val left = lastFullScanEnd?.let { it + MIN_INTERVAL_MS - now() } ?: 0
                if (left <= 0) break
                delay(left)
            }
            // Asked again when the scan gets its turn: until then a manual one can still slip in.
            requestScan { fullScansStarted.get() == startedBefore }
        }
    }

    /** Runs [scan], a scan of every root, taking note of when it starts and ends. */
    suspend fun trackFullScan(scan: suspend () -> Unit) {
        fullScansStarted.incrementAndGet()
        try {
            scan()
        } finally {
            lastFullScanEnd = now()
        }
    }

    companion object {
        /**
         * Long enough that switching apps back and forth does not list the same folders over and
         * over; short enough that a file saved on a quick trip shows up while the user looks for it.
         */
        const val MIN_INTERVAL_MS = 10_000L
    }
}
