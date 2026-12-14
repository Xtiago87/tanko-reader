package dev.tiago.tankoreader.render

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.ui.debug.DebugPdfPager
import dev.tiago.tankoreader.ui.debug.RenderMetrics
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Turns 50 pages in a row in the debug reader with the PDFium engine and counts dropped frames
 * through [Window.addOnFrameMetricsAvailableListener]. The PDF is synthetic (generated here),
 * dense enough in vector shapes to cost real render time; no copyrighted content.
 *
 * Results go to logcat (tag [TAG]) and to the instrumentation status, e.g.
 * `adb logcat -s PageTurnJank`.
 */
@RunWith(AndroidJUnit4::class)
class PageTurnJankTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var pdf: File
    private lateinit var document: RenderedDocument

    @Before
    fun setUp() = runBlocking {
        pdf = File(context.cacheDir, "synthetic-60.pdf")
        writeSyntheticPdf(pdf, PAGES)
        document = PdfiumPageRenderer(context).open(Uri.fromFile(pdf))
    }

    @After
    fun tearDown() {
        document.close()
        pdf.delete()
    }

    @Test
    fun turn50PagesAndMeasureDroppedFrames() = runBlocking {
        val metrics = RenderMetrics()
        val ready = CompletableDeferred<Pair<PagerState, CoroutineScope>>()
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario.onActivity { activity ->
            activity.setContent {
                val pagerState = rememberPagerState { document.pageCount }
                val scope = rememberCoroutineScope()
                DebugPdfPager(
                    document = document,
                    pagerState = pagerState,
                    metrics = metrics,
                    rtl = false,
                    coverPages = false,
                    onTapCenter = {},
                )
                if (!ready.isCompleted) ready.complete(pagerState to scope)
            }
        }
        val (pagerState, uiScope) = withTimeout(TIMEOUT_MS) { ready.await() }
        // Wait for the initial window (current + 2 ahead) before measuring.
        withTimeout(TIMEOUT_MS) { while (metrics.stats.value.pageRenders < PREFETCH_START) kotlinx.coroutines.delay(20) }

        val collector = FrameCollector()
        scenario.onActivity { collector.start(it.window) }

        val turnStart = System.nanoTime()
        repeat(TURNS) { i ->
            val done = CountDownLatch(1)
            uiScope.launch {
                pagerState.animateScrollToPage(i + 1)
                done.countDown()
            }
            assertTrue("turn ${i + 1} timed out", done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS))
        }
        val turnMillis = (System.nanoTime() - turnStart) / NANOS_PER_MS

        // Let the last frames be delivered before detaching.
        Thread.sleep(SETTLE_MS)
        var refreshRate = 0f
        scenario.onActivity {
            collector.stop(it.window)
            @Suppress("DEPRECATION")
            refreshRate = it.windowManager.defaultDisplay.refreshRate
        }
        scenario.close()

        val frames = collector.snapshot()
        val stats = metrics.stats.value
        val janky = frames.count { it.janky }
        val jankPercent = if (frames.isEmpty()) 0.0 else janky * 100.0 / frames.size
        val worstMs = frames.maxOfOrNull { it.totalNanos }?.div(NANOS_PER_MS) ?: 0.0
        val p90Ms = frames.map { it.totalNanos }.sorted().let { if (it.isEmpty()) 0L else it[(it.size * 9) / 10] } / NANOS_PER_MS

        val report = String.format(
            java.util.Locale.ROOT,
            "engine=PDFium device=%s api=%d refresh=%.0fHz turns=%d time=%.0fms frames=%d janky=%d (%.1f%%) " +
                "p90=%.1fms worst=%.1fms renders=%d avgRender=%.1fms maxRender=%.1fms",
            Build.MODEL, Build.VERSION.SDK_INT, refreshRate, TURNS, turnMillis, frames.size, janky, jankPercent,
            p90Ms, worstMs, stats.pageRenders, stats.averagePageMillis, stats.maxPageRenderNanos / NANOS_PER_MS,
        )
        Log.i(TAG, report)
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("PageTurnJank", report) })

        assertEquals(TURNS, pagerState.currentPage)
        assertTrue("no frames measured", frames.isNotEmpty())
        // Sanity bound only (emulators vary); the real numbers are reported above and in the PR.
        assertTrue("too many dropped frames: $report", jankPercent < MAX_JANK_PERCENT)
    }

    private class Frame(val totalNanos: Long, val janky: Boolean)

    /** Collects per-frame durations; a frame is janky when it missed its vsync deadline. */
    private class FrameCollector {
        private val thread = HandlerThread("frame-metrics").apply { start() }
        private val frames = mutableListOf<Frame>()
        private val listener = Window.OnFrameMetricsAvailableListener { window, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            val deadline = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                metrics.getMetric(FrameMetrics.DEADLINE)
            } else {
                @Suppress("DEPRECATION")
                (1_000_000_000L / window.windowManager.defaultDisplay.refreshRate).toLong()
            }
            synchronized(frames) { frames += Frame(total, total > deadline) }
        }

        fun start(window: Window) = window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))

        fun stop(window: Window) {
            window.removeOnFrameMetricsAvailableListener(listener)
            thread.quitSafely()
        }

        fun snapshot(): List<Frame> = synchronized(frames) { frames.toList() }
    }

    private companion object {
        const val TAG = "PageTurnJank"
        const val PAGES = 60
        const val TURNS = 50
        const val PREFETCH_START = 3
        const val TIMEOUT_MS = 10_000L
        const val SETTLE_MS = 500L
        const val NANOS_PER_MS = 1_000_000.0
        const val MAX_JANK_PERCENT = 50.0

        /**
         * Writes a [pages]-page A5-ish PDF with a few hundred vector shapes and text per page, so
         * each render does real work. Seeded, so every run renders the same content.
         */
        fun writeSyntheticPdf(file: File, pages: Int) {
            val pdf = PdfDocument()
            val random = Random(SEED)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            repeat(pages) { index ->
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, index + 1).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                repeat(SHAPES_PER_PAGE) {
                    paint.color = Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256))
                    paint.style = if (random.nextBoolean()) Paint.Style.FILL else Paint.Style.STROKE
                    paint.strokeWidth = random.nextFloat() * 3f
                    val x = random.nextFloat() * PAGE_W
                    val y = random.nextFloat() * PAGE_H
                    when (random.nextInt(3)) {
                        0 -> canvas.drawCircle(x, y, random.nextFloat() * 40f, paint)
                        1 -> canvas.drawRect(x, y, x + random.nextFloat() * 80f, y + random.nextFloat() * 80f, paint)
                        else -> canvas.drawLine(x, y, random.nextFloat() * PAGE_W, random.nextFloat() * PAGE_H, paint)
                    }
                }
                paint.color = Color.BLACK
                paint.style = Paint.Style.FILL
                paint.textSize = 64f
                canvas.drawText("${index + 1}", PAGE_W / 2f - 40f, PAGE_H / 2f, paint)
                paint.textSize = 9f
                repeat(TEXT_LINES) { line ->
                    canvas.drawText("Synthetic test page ${index + 1}, line ${line + 1}", 24f, 24f + line * 11f, paint)
                }
                pdf.finishPage(page)
            }
            file.outputStream().use { pdf.writeTo(it) }
            pdf.close()
        }

        const val SEED = 42
        const val PAGE_W = 420
        const val PAGE_H = 595
        const val SHAPES_PER_PAGE = 400
        const val TEXT_LINES = 20
    }
}
