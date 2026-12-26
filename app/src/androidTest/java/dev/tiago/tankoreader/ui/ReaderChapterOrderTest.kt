package dev.tiago.tankoreader.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import dev.tiago.tankoreader.MainActivity
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.testing.Fixtures
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.TestEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Issue #59 on the real app: a chapter is open when the first scan after an update puts the series
 * in the new order. v0.2.0 had Cap 10, 10.5, 10_extra, 10a, 11; now it is Cap 10, 10_extra, 10a, 10.5, 11.
 */
@RunWith(AndroidJUnit4::class)
class ReaderChapterOrderTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java)
    private val disk = FolderDocumentsProvider.folder(context)
    private val series = File(disk, "Quadrinhos/$SERIES")
    private var rootId = 0L
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        for (chapter in listOf("Cap 10", "Cap 10_extra", "Cap 10a", "Cap 10.5", "Cap 11")) {
            Fixtures.copy("Quadrinhos/Maré de Papel/Cap 01.cbz", File(series, "$chapter.cbz"))
        }
        val treeUri = FolderDocumentsProvider.treeUri(context, "Quadrinhos")
        context.grantUriPermission(
            context.packageName, treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
        )
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runBlocking {
            waitForScans()
            app.database().clearAllTables()
            app.preferences().setOnboardingCompleted(true)
            rootId = app.database().libraryRootDao().insert(LibraryRoot(treeUri = treeUri.toString(), displayName = "Quadrinhos", position = 0))
        }
        scan()
    }

    @After
    fun tearDown() {
        if (::activity.isInitialized) activity.close()
        runBlocking { waitForScans() }
        app.database().clearAllTables()
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    @Test
    fun theOpenChapterLeadsToTheNextOfTheNewOrder() {
        openOnTheLastPageButOne("Cap 10.5")
        turnToTheLastPage("Cap 10.5")
        val reads = timesRead("Cap 10.5")

        scan()
        settle()

        // Same page, and the file was not opened again.
        assertEquals(LAST_PAGE, savedPage("Cap 10.5"))
        assertEquals(reads, timesRead("Cap 10.5"))
        swipeLeft()
        waitForText(card("cap. 11"))
    }

    @Test
    fun theOpenChapterLeadsToTheNextOfTheNewOrderInVerticalMode() {
        runBlocking { app.readingSettings().setMode(document("Cap 10.5").folderId, ReadingMode.VERTICAL) }
        openOnTheLastPageButOne("Cap 10.5")

        scan()
        settle()

        assertEquals(LAST_PAGE - 1, savedPage("Cap 10.5"))
        repeat(8) { if (!isShown(card("cap. 11"))) compose.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.3f) } }
        waitForText(card("cap. 11"))
    }

    /** Without Cap 11, 10a was the last chapter: it had no card and now it needs one. */
    @Test
    fun aChapterThatWasTheLastGetsItsNext() {
        assertTrue(File(series, "Cap 11.cbz").delete())
        scan()
        openOnTheLastPageButOne("Cap 10a")
        turnToTheLastPage("Cap 10a")

        scan()
        settle()

        assertEquals(LAST_PAGE, savedPage("Cap 10a"))
        swipeLeft()
        waitForText(card("cap. 10.5"))
    }

    @Test
    fun theErrorScreenSkipsToTheNextOfTheNewOrder() {
        File(series, "Cap 10.5.cbz").writeBytes(ByteArray(2_000) { 7 })
        scan()
        useTheOldOrder()
        launchAndOpen("Cap 10.5")
        waitForText(context.getString(R.string.reader_error_skip, "cap. 10_extra"))

        scan()

        waitForText(context.getString(R.string.reader_error_skip, "cap. 11"))
    }

    /** What the card says is what opens: it does not change once it is on screen. */
    @Test
    fun theCardOnScreenDoesNotChange() {
        openOnTheLastPageButOne("Cap 10.5")
        turnToTheLastPage("Cap 10.5")
        assertTheCardStaysWhileAScanChangesTheOrder { swipeLeft() }
        compose.mainClock.autoAdvance = true

        waitUntil { !isShown(card("cap. 10_extra")) }
        turnTo(1, "Cap 10_extra")
    }

    @Test
    fun theCardMovingOnScreenDoesNotChangeInVerticalMode() {
        runBlocking { app.readingSettings().setMode(document("Cap 10.5").folderId, ReadingMode.VERTICAL) }
        openOnTheLastPageButOne("Cap 10.5")
        scrollToJustAboveTheCard()
        assertTheCardStaysWhileAScanChangesTheOrder { swipeUpToTheCard() }
        compose.mainClock.autoAdvance = true
    }

    /** Waiting is for a new order: a chapter that left the series is not opened, the one after it is. */
    @Test
    fun theCardOnScreenLeavesADeletedChapter() {
        openOnTheLastPageButOne("Cap 10.5")
        turnToTheLastPage("Cap 10.5")
        deleteWhileTheCardIsOnScreen("Cap 10_extra") { swipeLeft() }

        waitForText(card("cap. 11"))
        waitUntil { !isShown(card("cap. 11")) }
        turnTo(1, "Cap 11")
    }

    @Test
    fun theCardOnScreenLeavesADeletedChapterInVerticalMode() {
        runBlocking { app.readingSettings().setMode(document("Cap 10.5").folderId, ReadingMode.VERTICAL) }
        openOnTheLastPageButOne("Cap 10.5")
        scrollToJustAboveTheCard()
        deleteWhileTheCardIsOnScreen("Cap 10_extra") { swipeUpToTheCard() }

        waitForText(card("cap. 11"))
        assertNoErrorScreen()
    }

    @Test
    fun theCardGoesAwayWhenNoChapterIsLeftAfterThisOne() {
        openOnTheLastPageButOne("Cap 10.5")
        turnToTheLastPage("Cap 10.5")
        deleteWhileTheCardIsOnScreen("Cap 10_extra", "Cap 11") { swipeLeft() }

        assertTheCardGoesAwayAndTheChapterStays()
    }

    @Test
    fun theCardGoesAwayWhenNoChapterIsLeftAfterThisOneInVerticalMode() {
        runBlocking { app.readingSettings().setMode(document("Cap 10.5").folderId, ReadingMode.VERTICAL) }
        openOnTheLastPageButOne("Cap 10.5")
        scrollToJustAboveTheCard()
        deleteWhileTheCardIsOnScreen("Cap 10_extra", "Cap 11") { swipeUpToTheCard() }

        assertTheCardGoesAwayAndTheChapterStays()
    }

    private fun deleteWhileTheCardIsOnScreen(vararg chapters: String, swipe: () -> Unit) {
        bringTheCard(swipe)
        chapters.forEach { assertTrue(File(series, "$it.cbz").delete()) }
        scan()
        // The state reaches the screen before the clock lets the reader move on.
        repeat(6) {
            Thread.sleep(50)
            compose.mainClock.advanceTimeByFrame()
        }
        assertFalse(isShown(card("cap. 10_extra")))
        compose.mainClock.autoAdvance = true
    }

    private fun assertTheCardGoesAwayAndTheChapterStays() {
        waitUntil { !isShown(card("cap. 10_extra")) && !isShown(card("cap. 11")) }
        // Longer than the card waits before it opens a chapter.
        repeat(3) { settle() }
        assertNoErrorScreen()
        assertEquals(LAST_PAGE, savedPage("Cap 10.5"))
    }

    private fun assertNoErrorScreen() = assertFalse(isShown(context.getString(R.string.reader_error_not_found)))

    /** The card just below the screen, whatever the screen and page sizes: any drag up brings it. */
    private fun scrollToJustAboveTheCard() {
        // The chapter may still be opening on a slow device: a gesture before the strip is there is lost.
        waitUntil { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size == 1 }
        val strip = compose.onNode(hasScrollToIndexAction())
        strip.performScrollToIndex(LAST_PAGE - 1)
        settle()
        fun scrollBy(px: Float) {
            strip.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, px) }
            compose.waitForIdle()
        }
        val step = strip.fetchSemanticsNode().size.height / 20f
        for (i in 1..100) {
            if (isShown(card("cap. 10_extra"))) break
            scrollBy(step)
        }
        assertTrue(isShown(card("cap. 10_extra")))
        scrollBy(-step)
        assertFalse(isShown(card("cap. 10_extra")))
    }

    private fun swipeUpToTheCard() {
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.1f, durationMillis = 100) }
    }

    /** [swipe] brings the card; the clock stands still, frame by frame, while the scan ends. */
    private fun assertTheCardStaysWhileAScanChangesTheOrder(swipe: () -> Unit) {
        bringTheCard(swipe)
        scan()
        repeat(6) {
            Thread.sleep(50)
            compose.mainClock.advanceTimeByFrame()
            assertTrue(isShown(card("cap. 10_extra")))
            assertFalse(isShown(card("cap. 11")))
        }
    }

    private fun bringTheCard(swipe: () -> Unit) {
        compose.mainClock.autoAdvance = false
        swipe()
        for (frame in 1..200) {
            if (isShown(card("cap. 10_extra"))) break
            compose.mainClock.advanceTimeByFrame()
        }
        assertTrue(isShown(card("cap. 10_extra")))
    }

    private fun openOnTheLastPageButOne(chapter: String) {
        runBlocking { app.reader().saveProgress(document(chapter).id, LAST_PAGE - 1, LAST_PAGE + 1) }
        useTheOldOrder()
        launchAndOpen(chapter)
        waitUntil {
            Thread.sleep(1_500)
            !isShown(chapter)
        }
    }

    private fun turnToTheLastPage(chapter: String) = turnTo(LAST_PAGE, chapter)

    /** The only key v0.2.0 stored differently. After it no scan runs until the test asks for one. */
    private fun useTheOldOrder() = runBlocking {
        app.database().documentDao().upsert(document("Cap 10.5").copy(sortKey = "cap 0210.015"))
    }

    private fun launchAndOpen(chapter: String) {
        activity = ActivityScenario.launch(MainActivity::class.java)
        waitForText(SERIES)
        // Opening the library and coming back to the app scan on their own, the second up to 10 s later.
        // A full scan asked for now takes the place of both; then its order is undone.
        scan()
        useTheOldOrder()
        compose.onAllNodesWithText(SERIES).onFirst().performClick()
        waitForText(chapter)
        compose.onAllNodesWithText(chapter).onFirst().performClick()
    }

    private fun turnTo(page: Int, chapter: String) {
        repeat(5) {
            swipeLeft()
            val deadline = System.currentTimeMillis() + 2_000
            while (savedPage(chapter) != page && System.currentTimeMillis() < deadline) {
                compose.waitForIdle()
                Thread.sleep(50)
            }
            if (savedPage(chapter) == page) return
        }
        assertEquals(page, savedPage(chapter))
    }

    private fun swipeLeft() {
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
    }

    private fun settle() = repeat(10) {
        Thread.sleep(50)
        compose.waitForIdle()
    }

    private fun scan() = runBlocking {
        val before = app.database().libraryRootDao().getById(rootId)!!.lastScanAt
        delay(5) // last_scan_at has millisecond resolution
        app.scanner().requestScan(null)
        withTimeout(20_000) { while (app.database().libraryRootDao().getById(rootId)!!.lastScanAt == before) delay(10) }
        waitForScans()
        // The background pass reads each new file once; done before anything is counted.
        withTimeout(20_000) {
            while (app.database().documentDao().getByRoot(rootId).any { it.fingerprint == null && !it.fingerprintFailed }) delay(10)
        }
    }

    private suspend fun waitForScans() = withTimeout(20_000) {
        delay(50)
        app.scanner().state.first { it is ScanState.Idle }
    }

    private fun card(chapter: String) = context.getString(R.string.reader_next_chapter, chapter)

    private fun isShown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = waitUntil { isShown(text) }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private fun document(chapter: String): Document =
        runBlocking { app.database().documentDao().getByRoot(rootId) }.single { it.name == "$chapter.cbz" }

    private fun timesRead(chapter: String) = FolderDocumentsProvider.opened.count { it.endsWith("/$chapter.cbz") }

    private fun savedPage(chapter: String): Int? = runBlocking {
        app.database().readingProgressDao().observeByRoot(rootId).first()
            .firstOrNull { it.documentUri.endsWith(Uri.encode("/$chapter.cbz")) }?.page
    }

    private companion object {
        const val SERIES = "Lua de Sal"
        const val LAST_PAGE = 10
    }
}
