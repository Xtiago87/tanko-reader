package dev.tiago.tankoreader.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import dev.tiago.tankoreader.MainActivity
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.testing.Fixtures
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.TestEntryPoint
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

/** Comics (#72) on the real app: a series with CBZ, CBR, CB7, CBT and PDF behaves like one of PDFs only. */
@RunWith(AndroidJUnit4::class)
class ComicsTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java)
    private val disk = FolderDocumentsProvider.folder(context)
    private val series = File(disk, "Quadrinhos/Maré de Papel")
    private var rootId = 0L
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        Fixtures.copy("Quadrinhos", File(disk, "Quadrinhos"))
        val treeUri = FolderDocumentsProvider.treeUri(context, "Quadrinhos")
        val persistable = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        context.grantUriPermission(context.packageName, treeUri, persistable)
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
    fun everyFormatIsAChapterAndEverySeriesHasACover() = runBlocking {
        assertEquals(
            listOf(
                "Cap 01.cbr", "Cap 01.cbz", "Cap 01.pdf", "Cap 02.CBR", "Cap 02.cb7", "Cap 02.pdf", "Cap 03.CBT", "Cap 03.cbr",
                "Cap 04.cbr", "Cap 04.pdf", "Cap 05.cbz", "Ep 01.cbz", "Ep 02.cbz",
            ),
            documents().map { it.name }.sorted(),
        )
        for (folder in documents().map { it.folderId }.distinct()) {
            val cover = app.covers().cover(folder, 360)
            assertNotNull(cover)
            // A strip of 1:10 shows its top; it is not squeezed into the cover.
            assertTrue(cover!!.height <= cover.width * 3)
        }
    }

    /** PDF covers go through the same new path as the strips (CoverFrame): they still show the whole first page. */
    @Test
    fun theCoverOfAPdfIsItsWholeFirstPage() = runBlocking {
        for (name in listOf("Cap 01.cbz", "Cap 02.cb7", "Cap 03.CBT")) assertTrue(File(series, name).delete())
        scan()
        val pdf = document("Cap 04.pdf")

        val cover = app.covers().cover(pdf.folderId, 720)!!

        assertEquals(720 to 1440, cover.width to cover.height)
        val page = SystemPdfPageRenderer(context).open(Uri.parse(pdf.documentUri)).use { it.renderPage(0, 720, 1440) }
        for (y in 20 until 1440 step 40) for (x in 20 until 720 step 40) {
            val (a, b) = cover.getPixel(x, y) to page.getPixel(x, y)
            // JPEG blurs the edges of the letters: only where the page is flat.
            if (page.getPixel(x - 8, y) != b || page.getPixel(x + 8, y) != b || page.getPixel(x, y - 8) != b || page.getPixel(x, y + 8) != b) continue
            val difference = listOf(Color.red(a) - Color.red(b), Color.green(a) - Color.green(b), Color.blue(a) - Color.blue(b)).maxOf { abs(it) }
            assertTrue("$x,$y: $difference", difference < 24)
        }
    }

    @Test
    fun everyFormatReopensOnTheSavedPage() {
        for ((chapter, file) in listOf("Cap 01" to "Cap 01.cbz", "Cap 02" to "Cap 02.cb7", "Cap 03" to "Cap 03.CBT")) reopensOnTheSavedPage(chapter, file)
    }

    @Test
    fun everyKindOfCbrReopensOnTheSavedPage() {
        for ((chapter, file) in listOf("Cap 01" to "Cap 01.cbr", "Cap 02" to "Cap 02.CBR", "Cap 03" to "Cap 03.cbr", "Cap 04" to "Cap 04.cbr")) {
            reopensOnTheSavedPage(chapter, file, series = "Farol de Sal")
        }
    }

    private fun reopensOnTheSavedPage(chapter: String, file: String, series: String = "Maré de Papel") {
        runBlocking { app.reader().saveProgress(document(file).id, 3, 6) }
        openChapter(chapter, series)
        turnTo(4, file)
        activity.close()
    }

    @Test
    fun theCoverOfACbrIsItsFirstPage() = runBlocking {
        // Each chapter in turn is the first of the series: one of every kind of RAR.
        val colors = listOf(Color.rgb(191, 38, 51), Color.rgb(38, 89, 191), Color.rgb(26, 140, 76), Color.rgb(128, 76, 153))
        for ((name, color) in listOf("Cap 01.cbr", "Cap 02.CBR", "Cap 03.cbr", "Cap 04.cbr").zip(colors)) {
            val cover = app.covers().cover(document(name).folderId, 720)!!
            assertEquals(name, 720 to 1440, cover.width to cover.height)
            val pixel = cover.getPixel(100, 200)
            val difference = listOf(Color.red(pixel) - Color.red(color), Color.green(pixel) - Color.green(color), Color.blue(pixel) - Color.blue(color)).maxOf { abs(it) }
            assertTrue("$name: $difference", difference < 24)
            assertTrue(File(disk, "Quadrinhos/Farol de Sal/$name").delete())
            scan()
        }
    }

    /** Solid, page by page to the end; then a CBR that is not solid, by itself. */
    @Test
    fun aCbrTurnsPagesSavesProgressAndLeadsToTheNextOne() {
        openChapter("Cap 03", series = "Farol de Sal")
        for (page in 1..5) turnTo(page, "Cap 03.cbr")
        assertLeadsTo("cap. 04")
        turnTo(1, "Cap 04.cbr")
    }

    @Test
    fun aCbrLeadsToACbz() {
        runBlocking { app.reader().saveProgress(document("Cap 04.cbr").id, 4, 6) }
        openChapter("Cap 04", series = "Farol de Sal")
        turnTo(5, "Cap 04.cbr")
        assertLeadsTo("cap. 05")
        turnTo(1, "Cap 05.cbz")
    }

    @Test
    fun aCbrRightToLeftTurnsTheOtherWay() {
        runBlocking { app.readingSettings().setDirection(document("Cap 01.cbr").folderId, ReadingDirection.RTL) }
        openChapter("Cap 01", series = "Farol de Sal")
        turnTo(1, "Cap 01.cbr") {
            compose.onRoot().performTouchInput { swipeRight(startX = width * 0.2f, endX = width * 0.8f) }
        }
    }

    /** With zoom a swipe moves the page; without it, turns. */
    @Test
    fun aCbrZoomsWithADoubleTap() {
        openChapter("Cap 01", series = "Farol de Sal")
        turnTo(1, "Cap 01.cbr")
        settle()
        compose.onRoot().performTouchInput { doubleClick(center) }
        settle()
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.6f, endX = width * 0.4f) }
        settle()
        assertEquals(1, savedPage("Cap 01.cbr"))
        compose.onRoot().performTouchInput { doubleClick(center) }
        settle()
        turnTo(2, "Cap 01.cbr")
    }

    @Test
    fun hostileCbrFilesShowTheFriendlyErrors() {
        val file = File(disk, "Quadrinhos/Farol de Sal/Cap 01.cbr")
        for ((name, message) in listOf(
            "senha.cbr" to R.string.reader_error_password,
            "senha-nomes-rar4.cbr" to R.string.reader_error_password,
            "truncado.cbr" to R.string.reader_error_corrupted,
            "parte1.cbr" to R.string.reader_error_corrupted,
            "dicionario.cbr" to R.string.reader_error_corrupted,
        )) {
            Fixtures.copy(name, file)
            scan()
            openChapter("Cap 01", series = "Farol de Sal", waitForPage = false)
            waitForText(context.getString(message))
            activity.close()
        }
    }

    @Test
    fun thePagesOfASolidComicLeaveTheCacheWhenTheChapterCloses() {
        val cache = File(context.cacheDir, "comics")
        for ((series, chapter, file) in listOf(Triple("Maré de Papel", "Cap 02", "Cap 02.cb7"), Triple("Farol de Sal", "Cap 03", "Cap 03.cbr"))) {
            openChapter(chapter, series)
            turnTo(1, file)
            assertEquals(file, listOf(6), cache.listFiles()!!.map { it.list()!!.size })

            activity.close()

            waitUntil { cache.listFiles()!!.isEmpty() }
        }
    }

    @Test
    fun renamedComicsKeepTheirProgress() {
        for ((old, new) in listOf("Cap 01.cbz" to "Capítulo 1.cbz", "Cap 02.cb7" to "Capítulo 2.cb7", "Cap 03.CBT" to "Capítulo 3.cbt", "Cap 01.cbr" to "Capítulo 1.cbr")) {
            waitUntil { document(old).fingerprint != null }
            runBlocking { app.reader().saveProgress(document(old).id, 3, 6) }
            val folder = if (old.endsWith(".cbr")) File(disk, "Quadrinhos/Farol de Sal") else series
            assertTrue(File(folder, old).renameTo(File(folder, new)))
            scan()
            assertEquals(new, 3, savedPage(new))
        }
    }

    @Test
    fun aComicTurnsPagesSavesProgressAndLeadsToTheNextFormat() {
        openChapter("Cap 02")
        for (page in 1..5) turnTo(page, "Cap 02.cb7")

        assertLeadsTo("cap. 03")
        turnTo(1, "Cap 03.CBT")
    }

    /** After the last page, "Próximo" stays for a moment and opens the next chapter by itself. */
    private fun assertLeadsTo(next: String) {
        val card = context.getString(R.string.reader_next_chapter, next)
        nextPage()
        waitForText(card)
        waitUntil { compose.onAllNodesWithText(card).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun rightToLeftTurnsTheOtherWay() {
        runBlocking { app.readingSettings().setDirection(document("Cap 01.cbz").folderId, ReadingDirection.RTL) }
        openChapter("Cap 01")
        turnTo(1, "Cap 01.cbz") {
            compose.onRoot().performTouchInput { swipeRight(startX = width * 0.2f, endX = width * 0.8f) }
        }
    }

    @Test
    fun verticalModeScrollsThroughTheStrips() {
        runBlocking { app.readingSettings().setMode(document("Ep 01.cbz").folderId, ReadingMode.VERTICAL) }
        openChapter("Ep 01", series = "Torre de Neblina")
        repeat(12) {
            if (savedPage("Ep 01.cbz") != 1) {
                compose.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.1f) }
            }
        }
        waitUntil { (savedPage("Ep 01.cbz") ?: 0) >= 1 }
    }

    @Test
    fun aBrokenComicShowsTheFriendlyErrorAndTheWayOut() {
        File(series, "Cap 01.cbz").writeBytes(ByteArray(2_000) { 7 })
        scan()
        openChapter("Cap 01", waitForPage = false)
        waitForText(context.getString(R.string.reader_error_title))
        compose.onNodeWithText(context.getString(R.string.reader_error_corrupted)).assertIsDisplayed()
        compose.onNodeWithText("Cap 01.cbz").assertIsDisplayed()
    }

    @Test
    fun aComicWithPasswordShowsTheFriendlyError() {
        val file = File(series, "Cap 01.cbz")
        file.writeBytes(encrypted(file.readBytes()))
        scan()
        openChapter("Cap 01", waitForPage = false)
        waitForText(context.getString(R.string.reader_error_password))
    }

    @Test
    fun aComicWithoutImagesShowsTheFriendlyError() {
        ZipOutputStream(File(series, "Cap 01.cbz").outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("ComicInfo.xml"))
            zip.write("<ComicInfo/>".toByteArray())
        }
        scan()
        openChapter("Cap 01", waitForPage = false)
        waitForText(context.getString(R.string.reader_error_corrupted))
    }

    /** Sets the "encrypted" flag of every entry of a [zip], in the local headers and in the central directory. */
    private fun encrypted(zip: ByteArray): ByteArray = zip.copyOf().also { bytes ->
        for (i in 0 until bytes.size - 10) {
            if (bytes[i] != 'P'.code.toByte() || bytes[i + 1] != 'K'.code.toByte()) continue
            val flag = when (bytes[i + 2].toInt() to bytes[i + 3].toInt()) {
                3 to 4 -> i + 6
                1 to 2 -> i + 8
                else -> continue
            }
            bytes[flag] = (bytes[flag].toInt() or 1).toByte()
        }
    }

    @Test
    fun aboutShowsTheThirdPartyLicenses() {
        launch()
        openSettings()
        val title = context.getString(R.string.settings_licenses)
        waitForText(title)
        compose.onNodeWithText(title).performClick()
        waitForText("Apache Commons Compress")
        for (library in listOf("XZ for Java", "junrar", "SLF4J")) compose.onNodeWithText(library).assertExists()
        compose.onNodeWithText("The code of junrar and UnRAR may not be used to develop a RAR (WinRAR) compatible archiver.").assertExists()
        // Once for the four Apache libraries.
        compose.onNodeWithText("This product includes software developed at The Apache Software Foundation (https://www.apache.org/).").assertExists()
        waitUntil { compose.onAllNodesWithText("TERMS AND CONDITIONS FOR USE", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openSettings() {
        val label = context.getString(R.string.settings_title)
        val icons = compose.onAllNodes(hasContentDescription(label))
        if (icons.fetchSemanticsNodes().isNotEmpty()) icons.onFirst().performClick() else compose.onNodeWithText("Ajustes").performClick()
    }

    private fun launch() {
        activity = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Maré de Papel")
    }

    private fun openChapter(chapter: String, series: String = "Maré de Papel", waitForPage: Boolean = true) {
        launch()
        compose.onAllNodesWithText(series).onFirst().performClick()
        waitForText(chapter)
        compose.onAllNodesWithText(chapter).onFirst().performClick()
        if (waitForPage) waitUntil { isReading(chapter) }
    }

    /** The reader saves nothing until the page changes, so the open file tells that it got there. */
    private fun isReading(chapter: String): Boolean {
        Thread.sleep(1_500)
        return compose.onAllNodesWithText(chapter).fetchSemanticsNodes().isEmpty()
    }

    /** Lets animations end and what was loaded in the background reach the screen: the test clock only runs when asked to. */
    private fun settle() = repeat(10) {
        Thread.sleep(50)
        compose.mainClock.advanceTimeBy(100)
        compose.waitForIdle()
    }

    /** Repeats [swipe] when it is lost because the chapter was still opening. */
    private fun turnTo(page: Int, fileName: String, swipe: () -> Unit = ::nextPage) {
        repeat(5) {
            swipe()
            val deadline = System.currentTimeMillis() + 2_000
            while (savedPage(fileName) != page && System.currentTimeMillis() < deadline) {
                compose.waitForIdle()
                Thread.sleep(50)
            }
            if (savedPage(fileName) == page) return
        }
        assertEquals(page, savedPage(fileName))
    }

    private fun nextPage() {
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
    }

    private fun scan() = runBlocking {
        val before = app.database().libraryRootDao().getById(rootId)!!.lastScanAt
        delay(5) // last_scan_at has millisecond resolution
        app.scanner().requestScan(rootId)
        withTimeout(20_000) { while (app.database().libraryRootDao().getById(rootId)!!.lastScanAt == before) delay(10) }
        waitForScans()
    }

    private suspend fun waitForScans() = withTimeout(20_000) {
        delay(50)
        app.scanner().state.first { it is ScanState.Idle }
    }

    private fun waitForText(text: String) = waitUntil { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private fun documents(): List<Document> = runBlocking { app.database().documentDao().getByRoot(rootId) }

    private fun document(name: String) = documents().single { it.name == name }

    private fun savedPage(fileName: String): Int? = runBlocking {
        app.database().readingProgressDao().observeByRoot(rootId).first()
            .firstOrNull { it.documentUri.endsWith(Uri.encode("/$fileName")) }?.page
    }
}
