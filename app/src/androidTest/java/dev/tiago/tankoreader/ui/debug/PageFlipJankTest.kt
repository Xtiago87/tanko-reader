package dev.tiago.tankoreader.ui.debug

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.render.SyntheticPdf
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Collections
import java.util.Locale

/**
 * Flips 50 pages in a row on the debug reader (real Choreographer frames, not the Compose test
 * clock) and measures dropped frames with FrameMetrics. Uses a synthetic PDF, never user content.
 *
 * Run: ./gradlew connectedInstrumentedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.tiago.tankoreader.ui.debug.PageFlipJankTest
 * Numbers are logged under the tag "PageFlipJank" and sent as instrumentation status.
 */
@RunWith(AndroidJUnit4::class)
class PageFlipJankTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    /**
     * Each round flips the same pages twice: a control pass (same pager and flips, flat colored
     * pages, no PDF) and the debug reader. The difference is the engine's cost; the rest is the device
     * (emulators drop frames even when idle). The two passes take turns, so both get the same device.
     */
    @Test
    fun flip50PagesAndMeasureDroppedFrames() {
        val pdf = SyntheticPdf.create(File(context.cacheDir, "jank-test.pdf"), pages = FLIPS + 5, shapes = SHAPES)
        val rounds = (1..ROUNDS).map { round -> flipFlatPages(round) to flipPdfPages(round, pdf) }

        // Preload window is 1 behind + current + 2 ahead: never more than 4 bitmaps in memory.
        val maxCachedPages = rounds.maxOf { (_, report) -> report.maxCachedPages }
        assertTrue("cache grew to $maxCachedPages pages", maxCachedPages <= 4)
        assertExtra("freezes of the main thread per flip", MAX_EXTRA_FREEZES, rounds.map { (flat, report) -> (report.freezes - flat.freezes) / FLIPS.toDouble() })
        assertExtra("points of dropped frames", MAX_EXTRA_DROPPED_POINTS, rounds.map { (flat, report) -> report.droppedPercent - flat.droppedPercent })
    }

    /** The median round, so a moment when the computer is busy does not count. */
    private fun assertExtra(what: String, limit: Double, extras: List<Double>) {
        val shown = extras.map { "%.1f".format(Locale.US, it) }
        assertTrue("the engine cost $shown $what more than flat pages, limit $limit", extras.sorted()[ROUNDS / 2] < limit)
    }

    private fun flipFlatPages(round: Int): JankReport {
        var pager: PagerState? = null
        val report = measureFlips(
            label = "baseline $round",
            content = {
                val state = rememberPagerState { FLIPS + 5 }
                LaunchedEffect(state) { pager = state }
                HorizontalPager(state = state, beyondViewportPageCount = 0, modifier = Modifier.fillMaxSize()) { page ->
                    Box(Modifier.fillMaxSize().background(if (page % 2 == 0) Color.DarkGray else Color.Gray))
                }
            },
            afterContentSet = {},
            pager = { pager },
            ready = { true },
            cachedPages = { 0 },
            metrics = { RenderMetrics() },
        )
        assertEquals(FLIPS, pager?.currentPage)
        return report
    }

    private fun flipPdfPages(round: Int, pdf: File): JankReport {
        val viewModel = RendererDebugViewModel(SystemPdfPageRenderer(context), context)
        var pager: PagerState? = null
        val report = measureFlips(
            label = "pdfrenderer $round",
            content = {
                TankoReaderTheme {
                    RendererDebugScreen(onBack = {}, viewModel = viewModel, onPagerState = { pager = it })
                }
            },
            afterContentSet = { viewModel.open(Uri.fromFile(pdf)) },
            pager = { pager },
            ready = { viewModel.pages.value.keys.containsAll(listOf(0, 1, 2)) },
            cachedPages = { viewModel.pages.value.size },
            metrics = { viewModel.metrics.value },
        )
        assertEquals(FLIPS, pager?.currentPage)
        return report
    }

    private fun measureFlips(
        label: String,
        content: @Composable () -> Unit,
        afterContentSet: () -> Unit,
        pager: () -> PagerState?,
        ready: () -> Boolean,
        cachedPages: () -> Int,
        metrics: () -> RenderMetrics,
    ): JankReport {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            var uiScope: CoroutineScope? = null
            scenario.onActivity { activity ->
                activity.setContent {
                    uiScope = rememberCoroutineScope()
                    content()
                }
                afterContentSet()
            }
            waitUntil("pager ready") { uiScope != null && pager() != null && ready() }

            val frames = Collections.synchronizedList(mutableListOf<FrameSample>())
            val metricsThread = HandlerThread("frame-metrics").apply { start() }
            val listener = Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
                if (frameMetrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
                val deadline = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    frameMetrics.getMetric(FrameMetrics.DEADLINE)
                } else {
                    FRAME_NS
                }
                frames += FrameSample(
                    totalNs = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION),
                    deadlineNs = deadline,
                    mainThreadNs = MAIN_THREAD_PHASES.sumOf { frameMetrics.getMetric(it) },
                )
            }
            scenario.onActivity { it.window.addOnFrameMetricsAvailableListener(listener, Handler(metricsThread.looper)) }

            var maxCachedPages = 0
            val startNs = System.nanoTime()
            runBlocking {
                // Animates on the composition's own scope (the Recomposer's frame clock), like a real
                // UI event would; AndroidUiDispatcher.Main has a separate clock that adds a frame of latency.
                requireNotNull(uiScope).launch {
                    val state = requireNotNull(pager())
                    for (target in 1..FLIPS) {
                        state.animateScrollToPage(target)
                        maxCachedPages = maxOf(maxCachedPages, cachedPages())
                    }
                }.join()
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000
            instrumentation.waitForIdleSync()
            Thread.sleep(600) // last FrameMetrics callbacks + one metrics refresh (500 ms)
            scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
            metricsThread.quitSafely()

            val samples = synchronized(frames) { frames.toList() }
            assertTrue("no frames recorded", samples.isNotEmpty())
            val report = JankReport.from(label, samples, elapsedMs, metrics(), maxCachedPages)
            Log.i(TAG, report.toString())
            instrumentation.sendStatus(0, Bundle().apply { putString(TAG, report.toString()) })
            return report
        }
    }

    private fun waitUntil(what: String, timeoutMs: Long = 15_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Timed out waiting for $what" }
            Thread.sleep(20)
        }
    }

    private data class FrameSample(val totalNs: Long, val deadlineNs: Long, val mainThreadNs: Long)

    private data class JankReport(
        val label: String,
        val frames: Int,
        val dropped: Int,
        val droppedPercent: Double,
        val freezes: Int,
        val p50Ms: Double,
        val p90Ms: Double,
        val p99Ms: Double,
        val elapsedMs: Long,
        val renderAvgMs: Double,
        val renderMaxMs: Double,
        val renders: Int,
        val maxCachedPages: Int,
    ) {
        override fun toString() = String.format(
            Locale.US,
            "[%s] flips=%d frames=%d dropped=%d (%.1f%%) freezes=%d frameP50=%.1fms P90=%.1fms P99=%.1fms " +
                "elapsed=%dms renderAvg=%.1fms renderMax=%.1fms renders=%d maxCachedPages=%d",
            label, FLIPS, frames, dropped, droppedPercent, freezes, p50Ms, p90Ms, p99Ms,
            elapsedMs, renderAvgMs, renderMaxMs, renders, maxCachedPages,
        )

        companion object {
            fun from(label: String, samples: List<FrameSample>, elapsedMs: Long, metrics: RenderMetrics, maxCached: Int): JankReport {
                // A frame is dropped when it misses its vsync deadline (FrameMetrics.DEADLINE, API 31+).
                val dropped = samples.count { it.totalNs > it.deadlineNs }
                val sorted = samples.map { it.totalNs / 1_000_000.0 }.sorted()
                fun pct(p: Double) = if (sorted.isEmpty()) 0.0 else sorted[((sorted.size - 1) * p).toInt()]
                return JankReport(
                    label = label,
                    frames = samples.size,
                    dropped = dropped,
                    droppedPercent = if (samples.isEmpty()) 0.0 else dropped * 100.0 / samples.size,
                    freezes = samples.count { it.mainThreadNs > FREEZE_NS },
                    p50Ms = pct(0.50),
                    p90Ms = pct(0.90),
                    p99Ms = pct(0.99),
                    elapsedMs = elapsedMs,
                    renderAvgMs = metrics.averageRenderMs,
                    renderMaxMs = metrics.maxRenderMs,
                    renders = metrics.renderCount,
                    maxCachedPages = maxCached,
                )
            }
        }
    }

    private companion object {
        const val TAG = "PageFlipJank"
        const val ROUNDS = 5
        const val FLIPS = 10

        /** Some 200 ms to render a page: a light one hides a render on the main thread. */
        const val SHAPES = 1_500
        const val FRAME_NS = 16_666_667L

        /** From the moment a frame was due until the main thread had it ready. */
        val MAIN_THREAD_PHASES = intArrayOf(
            FrameMetrics.UNKNOWN_DELAY_DURATION,
            FrameMetrics.INPUT_HANDLING_DURATION,
            FrameMetrics.ANIMATION_DURATION,
            FrameMetrics.LAYOUT_MEASURE_DURATION,
            FrameMetrics.DRAW_DURATION,
        )
        const val FREEZE_NS = 100_000_000L

        // Measured in #91 on both emulators (phone / tablet), as the median of the rounds:
        //                                   freezes per flip     points of dropped frames
        //   computer idle                   0 / 0                1.6 / 17.2
        //   3 to 5 of its 11 cores busy     0 / -0.1             up to 27.5 / 4.1
        //   pages rendered on the main thread   1 / 1            42.4 / 26.6
        const val MAX_EXTRA_FREEZES = 0.5

        /**
         * For a loss on every frame, too short to be a freeze. Above what a busy computer costs. On the
         * tablet emulator the GPU alone drops most frames, so there only the freezes tell.
         */
        const val MAX_EXTRA_DROPPED_POINTS = 40.0
    }
}
