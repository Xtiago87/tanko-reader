package dev.tiago.tankoreader.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** From one chapter to the next on the real app, when something is in the way (issues #104 and #97). */
@RunWith(AndroidJUnit4::class)
class NextChapterTest {

    /** Most tests here stop the clock: one that waits for ever fails with a message instead of holding the whole suite. */
    @get:Rule(order = 0)
    val timeout: Timeout = Timeout.seconds(120)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java)
    private val disk = FolderDocumentsProvider.folder(context)
    private val series = File(disk, "Quadrinhos/$SERIES")
    private var rootId = 0L
    private lateinit var activity: ActivityScenario<MainActivity>

    /** Compose time of the end of the tap that opened a chapter. */
    private var tappedAt = 0L

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        series.mkdirs()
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
    }

    @After
    fun tearDown() {
        // Closing waits until nothing draws, and an animation held by a stopped clock can draw for ever.
        compose.mainClock.autoAdvance = true
        if (::activity.isInitialized) activity.close()
        runBlocking { waitForScans() }
        app.database().clearAllTables()
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    // Issue #104, item 1: the next chapter was deleted and no scan has noticed yet.

    @Test
    fun aDeletedPdfShowsThatItLeftTheLibrary() = aDeletedChapterShowsThatItLeftTheLibrary("Mangá/Lâmina do Vento/Cap 02.pdf", "pdf")

    @Test
    fun aDeletedComicShowsThatItLeftTheLibrary() = aDeletedChapterShowsThatItLeftTheLibrary("Quadrinhos/Maré de Papel/Cap 02.cb7", "cb7")

    private fun aDeletedChapterShowsThatItLeftTheLibrary(fixture: String, extension: String) {
        for (chapter in 1..3) add(fixture, "Cap 0$chapter.$extension")
        openOnTheLastPage("Cap 01", "Cap 01.$extension")

        assertTrue(File(series, "Cap 02.$extension").delete())
        swipeLeft()

        waitForText(context.getString(R.string.reader_error_not_found))
        assertTrue("no scan noticed it", documents().any { it.name == "Cap 02.$extension" })
        click(skip("cap. 03"))
        turnTo(1, "Cap 03.$extension")
    }

    @Test
    fun theCoverOfADeletedChapterIsJustMissing() = runBlocking {
        add("Mangá/Lâmina do Vento/Cap 02.pdf", "Cap 01.pdf")
        scan()
        val folder = documents().single().folderId
        assertTrue(File(series, "Cap 01.pdf").delete())

        assertNull(app.covers().cover(folder, 360))
    }

    // Issue #104, item 2: the user leaves the app as the card comes in.

    @Test
    fun theCardStillLeadsToTheNextChapterAfterLeavingTheApp() {
        for (chapter in 1..3) add("Mangá/Lâmina do Vento/Cap 02.pdf", "Cap 0$chapter.pdf")
        leaveTheAppOnTheCard { swipeLeft() }
    }

    @Test
    fun theCardStillLeadsToTheNextChapterAfterLeavingTheAppInVerticalMode() {
        for (chapter in 1..3) add("Mangá/Lâmina do Vento/Cap 02.pdf", "Cap 0$chapter.pdf")
        scan()
        runBlocking { app.readingSettings().setMode(documents().first().folderId, ReadingMode.VERTICAL) }
        leaveTheAppOnTheCard {
            for (swipe in 1..20) {
                if (isShown(card("cap. 02"))) break
                swipeUp()
            }
            // To the very end of the strip, where the card opens the chapter.
            repeat(3) {
                compose.onRoot().performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.05f, durationMillis = 100) }
                // Past the end the system stretches the strip, and draws without a pause until the clock lets it go.
                frames(5)
            }
        }
    }

    private fun leaveTheAppOnTheCard(goToTheCard: () -> Unit) {
        openOnTheLastPage("Cap 01", "Cap 01.pdf")
        val reads = timesRead("Cap 02.pdf")
        val readsOfTheOneAfter = timesRead("Cap 03.pdf")
        compose.mainClock.autoAdvance = false
        goToTheCard()
        frames(30)
        assertTrue(isShown(card("cap. 02")))
        assertEquals("not opened yet", reads, timesRead("Cap 02.pdf"))

        activity.moveToState(Lifecycle.State.CREATED)
        // Longer than the card waits before it opens the chapter.
        frames(150)
        assertEquals("not opened in the background", reads, timesRead("Cap 02.pdf"))
        activity.moveToState(Lifecycle.State.RESUMED)
        compose.mainClock.autoAdvance = true

        waitUntil { timesRead("Cap 02.pdf") > reads && !isShown(card("cap. 02")) }
        settle()
        assertEquals("only one chapter", readsOfTheOneAfter, timesRead("Cap 03.pdf"))
    }

    // Issue #108: the files are renumbered and the scan has not ended.

    @Test
    fun theNextChapterRenumberedDuringAScanOpensItsOwnFile() {
        for (chapter in 1..2) add("Mangá/Lâmina do Vento/Cap 02.pdf", "Cap 0$chapter.pdf")
        openOnTheLastPage("Cap 01", "Cap 01.pdf")
        assertTrue(File(series, "Cap 02.pdf").renameTo(File(series, "Cap 03.pdf")))
        add("HQ/Capitã Aurora/Especial.pdf", "Cap 02.pdf") // 4 pages
        val scanMayGoOn = CountDownLatch(1)
        FolderDocumentsProvider.onList = { scanMayGoOn.await(30, TimeUnit.SECONDS) }
        app.scanner().requestScan(null)

        swipeLeft()
        waitForText(card("cap. 02"))
        waitUntil { !isShown(card("cap. 02")) } // the card went on to the chapter, which waits
        assertTrue(documents().none { it.name == "Cap 03.pdf" })
        scanMayGoOn.countDown()
        waitUntil { documents().any { it.name == "Cap 03.pdf" } }

        turnTo(1, "Cap 03.pdf")
        assertEquals(LAST_PAGE + 1, documents().single { it.name == "Cap 03.pdf" }.pageCount)
        assertNull(savedPage("Cap 02.pdf"))
    }

    // Issue #97, item 1: "Pular para" while the error screen is still coming in.

    /** The chapter was tapped on the list a moment ago, elsewhere on the screen: not a double tap. */
    @Test
    fun skippingWorksAsSoonAsTheButtonAppears() {
        val onTheList = openTheFirstOfTwoBrokenChapters()
        val openedAt = compose.mainClock.currentTime

        val onTheButton = tapNow(skip("cap. 03"))
        assertTrue("as quick as a double tap", openedAt - tappedAt < DOUBLE_TAP_MS)
        assertTrue("elsewhere", (onTheButton - onTheList).getDistance() > 48 * context.resources.displayMetrics.density)
        settle()

        waitForText(skip("cap. 04"))
        assertFalse(isShown(skip("cap. 03")))
    }

    @Test
    fun aDoubleTapSkipsOneChapterOnly() {
        openTheFirstOfTwoBrokenChapters()
        val place = tapNow(skip("cap. 03"))
        // The next chapter is broken too: the second tap lands on its button, in the same place.
        framesUntil { isShown(skip("cap. 04")) }

        compose.onRoot().performTouchInput { click(place) }
        settle()

        assertTrue(isShown(skip("cap. 04")))
        // A later tap is not part of the double tap.
        click(skip("cap. 04"))
        waitUntil { !isShown(skip("cap. 04")) }
        turnTo(1, "Cap 04.pdf")
    }

    /** The button of the error screen comes in right under the finger that is double tapping the list. */
    @Test
    fun aDoubleTapOnTheListDoesNotSkipTheChapterItOpens() {
        val chapters = (10..40).toList()
        for (chapter in chapters) File(series, "Cap $chapter.pdf").writeBytes(ByteArray(2_000) { chapter.toByte() })
        fun shownSkip() = chapters.firstOrNull { isShown(skip("cap. $it")) }
        scan()
        openSeries()
        click("Cap 10")
        waitForText(skip("cap. 11"))
        settle()
        val button = compose.onAllNodesWithText(skip("cap. 11")).fetchSemanticsNodes().first().boundsInRoot.center
        activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText("Cap 10")
        settle()
        compose.mainClock.autoAdvance = false

        compose.onRoot().performTouchInput { click(button) }
        tappedAt = compose.mainClock.currentTime
        framesUntil { shownSkip() != null }
        val offered = shownSkip()!!
        assertTrue("as quick as a double tap", compose.mainClock.currentTime - tappedAt < DOUBLE_TAP_MS)
        compose.onRoot().performTouchInput { click(button) }
        settle()

        assertEquals("still on the chapter tapped", offered, shownSkip())
        // A later tap in the same place is a new one.
        compose.onRoot().performTouchInput { click(button) }
        waitForText(skip("cap. ${offered + 1}"))
    }

    /**
     * Leaves the clock stopped on the first frames of the error screen of Cap 02, just tapped on the
     * list; tells where. Cap 03 is broken too.
     */
    private fun openTheFirstOfTwoBrokenChapters(): Offset {
        for (chapter in listOf(1, 4)) add("Mangá/Lâmina do Vento/Cap 02.pdf", "Cap 0$chapter.pdf")
        for (chapter in 2..3) File(series, "Cap 0$chapter.pdf").writeBytes(ByteArray(2_000) { chapter.toByte() })
        scan()
        openSeries()
        waitForText("Cap 02")
        settle()
        compose.mainClock.autoAdvance = false
        val place = tapNow("Cap 02")
        tappedAt = compose.mainClock.currentTime
        framesUntil { isShown(skip("cap. 03")) }
        return place
    }

    /** Taps [text] without waiting for any animation, and tells where. */
    private fun tapNow(text: String): Offset {
        val place = compose.onAllNodesWithText(text).fetchSemanticsNodes().first().boundsInRoot.center
        compose.onRoot().performTouchInput { click(place) }
        return place
    }

    // Issue #97, item 2: the owner decided on 2026-12-26 that reaching the last page finishes the chapter, even if it fails.

    @Test
    fun aChapterWhoseLastPageFailsCountsAsRead() {
        openTheChapterWithABrokenLastPage(ReadingMode.PAGED)
        swipeLeft()
        assertTheBrokenLastPageCountsAsRead()
    }

    @Test
    fun aChapterWhoseLastPageFailsCountsAsReadInVerticalMode() {
        openTheChapterWithABrokenLastPage(ReadingMode.VERTICAL)
        repeat(4) { swipeUp() }
        assertTheBrokenLastPageCountsAsRead()
    }

    private fun openTheChapterWithABrokenLastPage(mode: ReadingMode) {
        add("bomba-bytes.cbz", "Cap 01.cbz")
        scan()
        runBlocking { app.readingSettings().setMode(documents().single().folderId, mode) }
        openChapter("Cap 01")
        assertNull("not read yet", savedPage("Cap 01.cbz"))
    }

    private fun assertTheBrokenLastPageCountsAsRead() {
        waitForText(context.getString(R.string.reader_page_error))
        waitUntil { savedPage("Cap 01.cbz") == 1 }
        activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText(context.getString(R.string.series_chapter_read))
    }

    // Issue #91: a chapter shorter than the screen, in vertical mode.

    /** The card is on screen from the start: it says what is next, and opens it only once the user scrolls to it. */
    @Test
    fun aChapterShorterThanTheScreenWaitsForTheUserInVerticalMode() {
        for (chapter in 1..2) add("Quadrinhos/Brisa Curta/Cap 0$chapter.pdf", "Cap 0$chapter.pdf")
        scan()
        runBlocking { app.readingSettings().setMode(documents().first().folderId, ReadingMode.VERTICAL) }
        openChapter("Cap 01")
        val reads = timesRead("Cap 02.pdf")
        waitForText(card("cap. 02"))
        repeat(3) { settle() }
        assertEquals("nobody touched it", reads, timesRead("Cap 02.pdf"))

        repeat(3) { compose.onRoot().performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.05f, durationMillis = 100) } }

        waitUntil { timesRead("Cap 02.pdf") > reads && !isShown(card("cap. 02")) }
        waitUntil { savedPage("Cap 01.pdf") == 0 }
    }

    private fun add(fixture: String, name: String) {
        val file = Fixtures.copy(fixture, File(series, name))
        // Its own content, so no chapter looks like another one renamed. Not in a comic, which could break.
        if (name.endsWith(".pdf")) file.appendText("%$name\n")
    }

    private fun openSeries() {
        activity = ActivityScenario.launch(MainActivity::class.java)
        waitForText(SERIES)
        // Opening the library and coming back to the app scan on their own, the second up to 10 s later.
        // A full scan asked for now takes the place of both, so none runs behind the test.
        scan()
        compose.onAllNodesWithText(SERIES).onFirst().performClick()
    }

    private fun openChapter(title: String) {
        openSeries()
        waitForText(title)
        compose.onAllNodesWithText(title).onFirst().performClick()
        waitUntil {
            Thread.sleep(1_500)
            !isShown(title)
        }
    }

    private fun openOnTheLastPage(title: String, file: String) {
        scan()
        val document = documents().single { it.name == file }
        runBlocking { app.reader().saveProgress(document.id, LAST_PAGE - 1, LAST_PAGE + 1) }
        openChapter(title)
        if (runBlocking { app.readingSettings().observeSeriesSettings(document.folderId).first()?.effective?.mode } != ReadingMode.VERTICAL) {
            turnTo(LAST_PAGE, file)
            settle()
        }
    }

    private fun turnTo(page: Int, file: String) {
        repeat(5) {
            swipeLeft()
            val deadline = System.currentTimeMillis() + 2_000
            while (savedPage(file) != page && System.currentTimeMillis() < deadline) {
                compose.waitForIdle()
                Thread.sleep(50)
            }
            if (savedPage(file) == page) return
        }
        assertEquals(page, savedPage(file))
    }

    private fun swipeLeft() {
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
    }

    private fun swipeUp() {
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.3f) }
    }

    private fun click(text: String) {
        waitForText(text)
        settle()
        compose.onAllNodesWithText(text).onFirst().performClick()
    }

    /** With the clock stopped: [count] frames, leaving the background work real time to follow. */
    private fun frames(count: Int) = repeat(count) {
        Thread.sleep(5)
        compose.mainClock.advanceTimeByFrame()
    }

    /** With the clock stopped: goes on only while [condition] is false, almost without moving the animations. */
    private fun framesUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (!condition()) {
            assertTrue("timed out", System.currentTimeMillis() < deadline)
            Thread.sleep(50) // The file is read in real time; the clock moves one frame.
            compose.mainClock.advanceTimeByFrame()
        }
    }

    private fun settle() {
        compose.mainClock.autoAdvance = true
        repeat(10) {
            Thread.sleep(50)
            compose.mainClock.advanceTimeBy(100)
            compose.waitForIdle()
        }
    }

    private fun scan() = runBlocking {
        val before = app.database().libraryRootDao().getById(rootId)!!.lastScanAt
        delay(5) // last_scan_at has millisecond resolution
        app.scanner().requestScan(null)
        withTimeout(20_000) { while (app.database().libraryRootDao().getById(rootId)!!.lastScanAt == before) delay(10) }
        waitForScans()
        // The background pass reads each new file once; done before any read is counted.
        withTimeout(20_000) { while (documents().any { it.fingerprint == null && !it.fingerprintFailed }) delay(10) }
    }

    private suspend fun waitForScans() = withTimeout(20_000) {
        delay(50)
        app.scanner().state.first { it is ScanState.Idle }
    }

    private fun card(chapter: String) = context.getString(R.string.reader_next_chapter, chapter)

    private fun skip(chapter: String) = context.getString(R.string.reader_error_skip, chapter)

    private fun isShown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = waitUntil { isShown(text) }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private fun documents(): List<Document> = runBlocking { app.database().documentDao().getByRoot(rootId) }

    private fun timesRead(name: String) = FolderDocumentsProvider.opened.toList().count { it.endsWith("/$name") }

    private fun savedPage(name: String): Int? = runBlocking {
        app.database().readingProgressDao().observeByRoot(rootId).first()
            .firstOrNull { it.documentUri.endsWith(Uri.encode("/$name")) }?.page
    }

    private companion object {
        const val SERIES = "Lua de Sal"
        const val LAST_PAGE = 5
        const val DOUBLE_TAP_MS = 300L
    }
}
