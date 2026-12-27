package dev.tiago.tankoreader.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import dev.tiago.tankoreader.MainActivity
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import dev.tiago.tankoreader.testing.TestEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Issue #56 on the real app: files change while the app is in the background, and coming back is
 * enough to see it. Nothing here restarts the process or touches "Procurar arquivos novos".
 */
@RunWith(AndroidJUnit4::class)
class ReturnToAppTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val app = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java)
    private val disk = FolderDocumentsProvider.folder(context)
    private val root = File(disk, "Mangá")
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        addChapter("Série 01", "Cap 01.pdf")
        addChapter("Série 01", "Cap 02.pdf")
        val treeUri = FolderDocumentsProvider.treeUri(context, "Mangá")
        val persistable = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        context.grantUriPermission(context.packageName, treeUri, persistable)
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runBlocking {
            waitForScans()
            app.database().clearAllTables()
            app.preferences().setOnboardingCompleted(true)
            app.database().libraryRootDao().insert(LibraryRoot(treeUri = treeUri.toString(), displayName = "Mangá", position = 0))
        }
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
    fun seriesAddedInTheBackgroundAppearsOnReturn() {
        openLibrary()

        inBackground { addChapter("Série nova", "Cap 01.pdf") }

        waitForText("Série nova")
    }

    @Test
    fun returningKeepsTheScrollPosition() {
        for (i in 2..40) addChapter("Série %02d".format(i), "Cap 01.pdf")
        openLibrary()
        seriesList().performScrollToNode(hasText("Série 40"))
        compose.onNodeWithText("Série 40").assertIsDisplayed()

        // Longer than the 5 s the screens keep their data flowing without anyone watching.
        inBackground(forMs = 6_000) { addChapter("Série 40", "Cap 02.pdf") }

        compose.onNodeWithText("Série 40").assertIsDisplayed()
        waitUntil { documentNames().count { it == "Cap 02.pdf" } == 2 }
        compose.onNodeWithText("Série 40").assertIsDisplayed()
    }

    @Test
    fun returningToTheReaderKeepsChapterAndPage() {
        openLibrary()
        openReaderOnPage2("Cap 02")

        inBackground(forMs = 6_000) { addChapter("Série 01", "Cap 01b.pdf") }
        waitUntil { "Cap 01b.pdf" in documentNames() }

        compose.onRoot().performTouchInput { click(center) }
        waitForText("Cap 02")
        assertEquals(1, savedPage("Cap 02.pdf"))
        nextPage()
        waitUntil { savedPage("Cap 02.pdf") == 2 }
    }

    @Test
    fun openChapterDeletedInTheBackgroundShowsTheErrorScreen() {
        openLibrary()
        openReaderOnPage2("Cap 02")

        inBackground { assertTrue(File(root, "Série 01/Cap 02.pdf").delete()) }

        waitForText(context.getString(R.string.reader_error_not_found))
        activity.close()
        assertEquals(null, savedPage("Cap 02.pdf"))
    }

    @Test
    fun openChapterRenamedInTheBackgroundKeepsSavingItsPage() {
        openLibrary()
        openReaderOnPage2("Cap 02")

        inBackground { assertTrue(File(root, "Série 01/Cap 02.pdf").renameTo(File(root, "Série 01/Cap 2.pdf"))) }
        waitUntil { "Cap 2.pdf" in documentNames() }

        nextPage()
        waitUntil { savedPage("Cap 2.pdf") == 2 }
    }

    /** Issue #108: tapped right after the return, when its scan is still waiting for the interval. */
    @Test
    fun chapterRenumberedInTheBackgroundOpensItsOwnFileOnReturn() {
        openLibrary()
        seriesInList("Série 01").performClick()
        waitForText("Cap 02")

        inBackground {
            assertTrue(File(root, "Série 01/Cap 02.pdf").renameTo(File(root, "Série 01/Cap 03.pdf")))
            addChapter("Série 01", "Cap 02.pdf", fixture = "HQ/Capitã Aurora/Especial.pdf") // 4 pages
        }
        compose.onNodeWithText("Cap 02").performClick()
        waitUntil { "Cap 03.pdf" in documentNames() }
        Thread.sleep(1_000) // the first page is on screen
        nextPage()

        waitUntil { savedPage("Cap 03.pdf") == 1 }
        assertEquals(6, runBlocking { documents().single { it.name == "Cap 03.pdf" }.pageCount })
        assertEquals(null, savedPage("Cap 02.pdf"))
    }

    private fun openLibrary() {
        activity = ActivityScenario.launch(MainActivity::class.java)
        app.scanner().requestScan(null)
        waitForText("Série 01")
        runBlocking { waitForScans() }
    }

    // On a wide window the library has two panes: the series list, then the detail of the selected
    // series, which repeats its name and scrolls too. The list comes first; on a phone it is the only one.
    private fun seriesList() = compose.onAllNodes(hasScrollToNodeAction()).onFirst()

    private fun seriesInList(name: String) = compose.onAllNodesWithText(name).onFirst()

    private fun openReaderOnPage2(chapter: String) {
        seriesInList("Série 01").performClick()
        waitForText(chapter)
        compose.onNodeWithText(chapter).performClick()
        waitUntil { savedPage("$chapter.pdf") != null || compose.onAllNodesWithText(chapter).fetchSemanticsNodes().isEmpty() }
        Thread.sleep(1_000) // the first page is on screen
        nextPage()
        waitUntil { savedPage("$chapter.pdf") == 1 }
    }

    /** Starts away from the edge, which belongs to the system's back gesture. */
    private fun nextPage() {
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
    }

    private fun inBackground(forMs: Long = 0, change: () -> Unit) {
        activity.moveToState(Lifecycle.State.CREATED)
        change()
        Thread.sleep(forMs)
        activity.moveToState(Lifecycle.State.RESUMED)
    }

    private fun waitForText(text: String) =
        waitUntil { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** Longer than the minimum interval between automatic scans. */
    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private suspend fun waitForScans() = withTimeout(20_000) {
        delay(50)
        app.scanner().state.first { it is ScanState.Idle }
    }

    private fun documentNames(): List<String> = runBlocking { documents().map { it.name } }

    private suspend fun documents() =
        app.database().libraryRootDao().getAll().flatMap { app.database().documentDao().getByRoot(it.id) }

    private fun savedPage(fileName: String): Int? = runBlocking {
        val db = app.database()
        db.libraryRootDao().getAll().flatMap { db.readingProgressDao().observeByRoot(it.id).first() }
            .firstOrNull { it.documentUri.endsWith(Uri.encode("/$fileName")) }?.page
    }

    private var salt = 0

    /** A page set of tools/fixtures; each copy has its own content, so none looks like a renamed file. */
    private fun addChapter(series: String, name: String, fixture: String = "Mangá/Lâmina do Vento/Cap 01.pdf") {
        val file = File(root, "$series/$name").apply { parentFile!!.mkdirs() }
        instrumentation.context.assets.open(fixture).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        file.appendText("%${salt++}\n")
    }
}
