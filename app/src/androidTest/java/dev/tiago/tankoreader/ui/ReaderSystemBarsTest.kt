package dev.tiago.tankoreader.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import dev.tiago.tankoreader.MainActivity
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.prefs.ThemeMode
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
 * Issue #109 on the real app: the reader is black in both themes, so the system bar icons over it
 * are light, and go back to the theme's when it closes.
 */
@RunWith(AndroidJUnit4::class)
class ReaderSystemBarsTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java)
    private val disk = FolderDocumentsProvider.folder(context)
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
        val series = File(disk, "Quadrinhos/$SERIES")
        Fixtures.copy("Quadrinhos/$SERIES", series)
        // Two chapters in a row that do not open: "Pular para" goes from one error screen to the other.
        Fixtures.copy("truncado.cbr", File(series, "Cap 05.cbr"))
        Fixtures.copy("senha.cbr", File(series, "Cap 06.cbr"))
        val treeUri = FolderDocumentsProvider.treeUri(context, "Quadrinhos")
        val persistable = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        context.grantUriPermission(context.packageName, treeUri, persistable)
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runBlocking {
            waitForScans()
            app.database().clearAllTables()
            app.preferences().setOnboardingCompleted(true)
            app.database().libraryRootDao().insert(LibraryRoot(treeUri = treeUri.toString(), displayName = "Quadrinhos", position = 0))
        }
    }

    @After
    fun tearDown() {
        if (::activity.isInitialized) activity.close()
        runBlocking {
            app.preferences().setThemeMode(ThemeMode.DARK)
            waitForScans()
        }
        app.database().clearAllTables()
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    @Test
    fun inTheLightThemeTheErrorScreenHasLightIconsUntilItCloses() {
        openSeries(ThemeMode.LIGHT)
        assertTrue(darkIcons())

        openChapter("Cap 05")
        waitForText(BACK)
        waitUntil { !darkIcons() }

        // The next error screen arrives before the first one leaves.
        compose.onNodeWithText("Pular para", substring = true).performClick()
        waitForText("Cap 06.cbr")
        waitUntil { compose.onAllNodesWithText("Cap 05.cbr").fetchSemanticsNodes().isEmpty() }
        assertFalse(darkIcons())

        compose.onNodeWithText(BACK).performClick()
        waitForText("Cap 01")
        waitUntil { darkIcons() }
    }

    @Test
    fun inTheLightThemeTheReaderControlsHaveLightIcons() {
        openSeries(ThemeMode.LIGHT)
        openChapter("Cap 04")
        waitUntil { compose.onAllNodesWithText("Cap 04").fetchSemanticsNodes().isEmpty() }
        Thread.sleep(1_000) // the first page is on screen
        compose.onRoot().performTouchInput { click(center) }
        waitForText("Encaixe")
        assertFalse(darkIcons())
    }

    @Test
    fun inTheDarkThemeTheIconsAreAlwaysLight() {
        openSeries(ThemeMode.DARK)
        assertFalse(darkIcons())
        openChapter("Cap 05")
        waitForText(BACK)
        assertFalse(darkIcons())
        compose.onNodeWithText(BACK).performClick()
        waitForText("Cap 01")
        assertFalse(darkIcons())
    }

    /** Dark icons, for a light background; both bars always agree. */
    private fun darkIcons(): Boolean {
        val (status, navigation) = activity.withActivity {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        }
        assertEquals("status and navigation bar", status, navigation)
        return status
    }

    private fun <T> ActivityScenario<MainActivity>.withActivity(block: MainActivity.() -> T): T {
        var result: T? = null
        onActivity { result = it.block() }
        return result!!
    }

    private fun openSeries(theme: ThemeMode) {
        runBlocking { app.preferences().setThemeMode(theme) }
        activity = ActivityScenario.launch(MainActivity::class.java)
        app.scanner().requestScan(null)
        waitForText(SERIES)
        runBlocking { waitForScans() }
        compose.onAllNodesWithText(SERIES).onFirst().performClick()
        waitForText("Cap 01")
    }

    private fun openChapter(title: String) {
        // On a wide window the chapters are in the second pane.
        compose.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText(title))
        compose.onAllNodesWithText(title).onFirst().performClick()
    }

    private fun waitForText(text: String) = waitUntil { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private suspend fun waitForScans() = withTimeout(20_000) {
        delay(50)
        app.scanner().state.first { it is ScanState.Idle }
    }

    private companion object {
        const val SERIES = "Maré de Papel"
        const val BACK = "Voltar para a série"
    }
}
