package dev.tiago.tankoreader.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Issue #53: a state change that leaves the section as it was (a scan starts, then ends) must not
 * recompose its items. Counts what the Compose compiler reports for the real [LibraryScreen].
 *
 * [LibraryScreen] reads the state inside its content, not in its own body, so it does not run again
 * and [LibraryActions] stays the same object. Reading the state in the body would break this.
 */
@OptIn(InternalComposeTracingApi::class)
@RunWith(AndroidJUnit4::class)
class LibraryRecompositionTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    private val scans = mutableListOf<Long?>()
    private val opened = mutableListOf<String>()
    private val counts = sortedMapOf<String, Int>()

    /** Only groups: in the expanded layout a series would open its own pane, which needs Hilt. */
    private val content = SectionContent(
        section = LibrarySampleData.hq,
        continueReading = emptyList(),
        items = List(ITEMS) { LibraryItem.Group(LibrarySampleData.capitaAurora.copy(folderId = 500L + it, name = "Grupo $it")) },
    )

    private val library = object : LibraryRepository {
        override fun observeSections(): Flow<List<LibrarySection>> = flowOf(listOf(LibrarySampleData.hq))
        override fun observeSection(rootId: Long): Flow<SectionContent?> = flowOf(content)
        override fun observeGroup(folderId: Long): Flow<GroupDetail?> = flowOf(null)
        override fun observeSeries(folderId: Long): Flow<SeriesDetail?> = flowOf(null)
        override suspend fun setSeriesSort(rootId: Long, sort: SeriesSort) = Unit
    }

    private val scanner = object : LibraryScanner {
        override val state = scanState
        override fun observeLastScanAt(): Flow<Long?> = flowOf(null)
        override fun requestScan(rootId: Long?) {
            scans += rootId
        }
        override suspend fun awaitPendingScan() = false
        override fun onAppBackground() = Unit
        override fun onAppForeground() = Unit
    }

    @After
    fun tearDown() = compose.runOnUiThread { Composer.setTracer(null) }

    @Test
    fun aScanDoesNotRecomposeTheGridOfThePhone() = aScanDoesNotRecompose("ItemTile", DpSize(411.dp, 900.dp))

    @Test
    fun aScanDoesNotRecomposeTheGridOfTheTabletInPortrait() = aScanDoesNotRecompose("ItemTile", DpSize(800.dp, 1200.dp))

    @Test
    fun aScanDoesNotRecomposeTheListOfTheTabletInLandscape() = aScanDoesNotRecompose("ListRow", DpSize(1280.dp, 800.dp))

    @Test
    fun theLibraryAlwaysCallsTheLatestCallbacks() {
        val name = mutableStateOf("first")
        show(DpSize(411.dp, 900.dp)) {
            // Read here, so every value gives the screen new callbacks.
            val current = name.value
            Screen(onOpenGroup = { opened += "$current group $it" }, onOpenSettings = { opened += "$current settings" })
        }
        openEverything()
        scan()
        openEverything()
        compose.runOnIdle { name.value = "second" }
        openEverything()

        assertEquals(
            listOf("first", "first", "second").flatMap { listOf("$it group 500", "$it settings") },
            opened,
        )
        assertEquals(listOf<Long?>(null, null, null), scans)
    }

    private fun openEverything() {
        compose.onNodeWithText("Grupo 0").performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.action_settings)).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.library_rescan)).performClick()
        compose.waitForIdle()
    }

    private fun aScanDoesNotRecompose(item: String, window: DpSize) {
        show(window) { Screen(onOpenGroup = {}, onOpenSettings = {}) }
        assertTrue("$counts", counts.getValue(item) >= ITEMS)

        scan()

        // The content did get both states...
        assertEquals("$counts", 2, counts["LibraryContent"])
        // ...with the same actions, and no item was drawn again for them.
        assertEquals("$counts", 0, counts["LibraryScreen"] ?: 0)
        assertEquals("$counts", 0, counts[item] ?: 0)
    }

    /** A scan starts and ends; [counts] has what was recomposed meanwhile. */
    private fun scan() {
        // Paused, or the sync icon that spins would never let the test be idle.
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { counts.clear() }
        for (state in listOf(ScanState.Scanning(null), ScanState.Idle)) {
            compose.runOnUiThread { scanState.value = state }
            repeat(5) { compose.mainClock.advanceTimeByFrame() }
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    private fun show(window: DpSize, screen: @Composable () -> Unit) {
        compose.runOnUiThread { Composer.setTracer(Counter()) }
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(window)) { LibraryPreviewTheme(content = screen) }
        }
        compose.waitForIdle()
    }

    private val viewModel by lazy { LibraryViewModel(SavedStateHandle(), library, scanner, NoCovers) }

    @Composable
    private fun Screen(onOpenGroup: (Long) -> Unit, onOpenSettings: () -> Unit) = LibraryScreen(
        onOpenGroup = onOpenGroup,
        onOpenSeries = {},
        onOpenChapter = {},
        onOpenSettings = onOpenSettings,
        onOpenLibraryFolders = {},
        viewModel = viewModel,
    )

    /** Called for each composable that runs, never for one that is skipped. */
    private inner class Counter : CompositionTracer {
        override fun isTraceInProgress() = true
        override fun traceEventEnd() = Unit
        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
            // "dev.tiago.tankoreader.ui.library.ItemTile (LibraryScreen.kt:496)"
            val name = info.substringBefore(" (")
            if (name.startsWith(PACKAGE)) counts.merge(name.removePrefix(PACKAGE), 1, Int::plus)
        }
    }

    private companion object {
        const val PACKAGE = "dev.tiago.tankoreader.ui.library."
        const val ITEMS = 6
    }
}
