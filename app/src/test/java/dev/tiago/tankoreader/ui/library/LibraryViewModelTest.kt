package dev.tiago.tankoreader.ui.library

import androidx.lifecycle.SavedStateHandle
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SeriesSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val library = FakeLibraryRepository()
    private val scanner = FakeLibraryScanner()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(rootId: Long? = null): LibraryViewModel {
        val handle = SavedStateHandle(if (rootId != null) mapOf(LibraryViewModel.ARG_ROOT_ID to rootId) else emptyMap())
        val vm = LibraryViewModel(handle, library, scanner, NoCovers)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun ready(vm: LibraryViewModel) = vm.uiState.value as LibraryUiState.Ready

    @Test
    fun `no roots shows the no-sections state`() = runTest {
        val vm = viewModel()
        assertEquals(LibraryUiState.NoSections, vm.uiState.value)
    }

    @Test
    fun `first section is shown by default`() = runTest {
        val a = Samples.section(1)
        val b = Samples.section(2)
        library.sections.value = listOf(a, b)
        library.contents.value = mapOf(1L to Samples.content(a, seriesIds = listOf(10)), 2L to Samples.content(b))
        val vm = viewModel()
        assertEquals(1L, ready(vm).selectedRootId)
        assertEquals(listOf(10L), ready(vm).content!!.items.map { it.folderId })
    }

    @Test
    fun `route argument selects the section, and an unknown one falls back to the first`() = runTest {
        val a = Samples.section(1)
        val b = Samples.section(2)
        library.sections.value = listOf(a, b)
        assertEquals(2L, ready(viewModel(rootId = 2)).selectedRootId)
        assertEquals(1L, ready(viewModel(rootId = 99)).selectedRootId)
    }

    @Test
    fun `selecting a tab shows that section's content, never the previous one`() = runTest {
        val a = Samples.section(1)
        val b = Samples.section(2)
        library.sections.value = listOf(a, b)
        library.contents.value = mapOf(1L to Samples.content(a, seriesIds = listOf(10)))
        val vm = viewModel()
        vm.selectSection(2)
        // Section 2 has not emitted yet: no content of section 1 leaks into it.
        assertEquals(2L, ready(vm).selectedRootId)
        assertNull(ready(vm).content)
        library.contents.value = library.contents.value + (2L to Samples.content(b, seriesIds = listOf(20)))
        assertEquals(listOf(20L), ready(vm).content!!.items.map { it.folderId })
    }

    @Test
    fun `removed section falls back to the first one`() = runTest {
        val a = Samples.section(1)
        val b = Samples.section(2)
        library.sections.value = listOf(a, b)
        val vm = viewModel()
        vm.selectSection(2)
        library.sections.value = listOf(a)
        assertEquals(1L, ready(vm).selectedRootId)
    }

    @Test
    fun `scanning state drives the sync icon`() = runTest {
        library.sections.value = listOf(Samples.section(1))
        val vm = viewModel()
        assertEquals(false, ready(vm).isScanning)
        scanner.scanState.value = ScanState.Scanning(null)
        assertTrue(ready(vm).isScanning)
        // Coming back to the app must not make the icon twitch.
        scanner.scanState.value = ScanState.Scanning(null, automatic = true)
        assertEquals(false, ready(vm).isScanning)
    }

    @Test
    fun `sort is saved for the shown section`() = runTest {
        library.sections.value = listOf(Samples.section(1), Samples.section(2))
        val vm = viewModel(rootId = 2)
        vm.setSort(SeriesSort.RECENTLY_READ)
        assertEquals(listOf(2L to SeriesSort.RECENTLY_READ), library.savedSorts)
    }

    @Test
    fun `rescans go to the scanner`() = runTest {
        val vm = viewModel()
        vm.rescanAll()
        vm.rescanSection(3)
        assertEquals(listOf(null, 3L), scanner.requests)
    }

    @Test
    fun `detail pane defaults to the first continue-reading series, then honours the selection`() = runTest {
        val a = Samples.section(1)
        library.sections.value = listOf(a)
        library.contents.value = mapOf(1L to Samples.content(a, continueIds = listOf(30), seriesIds = listOf(10, 30)))
        val vm = viewModel()
        assertEquals(30L, ready(vm).selectedSeriesId)
        vm.selectSeries(10)
        assertEquals(10L, ready(vm).selectedSeriesId)
        // A series that is not in the section is ignored.
        vm.selectSeries(999)
        assertEquals(30L, ready(vm).selectedSeriesId)
    }

    @Test
    fun `detail pane falls back to the first series when nothing is being read`() {
        val content = Samples.content(Samples.section(1), seriesIds = listOf(10, 11))
        assertEquals(10L, LibraryViewModel.resolveSeriesId(content, null))
        assertNull(LibraryViewModel.resolveSeriesId(Samples.content(Samples.section(1)), null))
        assertNull(LibraryViewModel.resolveSeriesId(null, 10))
    }

    @Test
    fun `coming back after a while in the background never blanks the list`() = runTest {
        val a = Samples.section(1)
        library.sections.value = listOf(a)
        library.contents.value = mapOf(1L to Samples.content(a, seriesIds = listOf(10)))
        val vm = LibraryViewModel(SavedStateHandle(), library, scanner, NoCovers)
        val screen = launch { vm.uiState.collect {} }
        delay(100)
        screen.cancel()
        delay(60_000) // the screen stopped watching: the flows are restarted on return

        library.latencyMs = 50
        library.contents.value = mapOf(1L to Samples.content(a, seriesIds = listOf(10, 11)))
        val seen = mutableListOf<List<Long>?>()
        val back = launch { vm.uiState.collect { state -> seen += (state as LibraryUiState.Ready).content?.items?.map { it.folderId } } }
        delay(100)
        back.cancel()

        assertEquals(listOf<List<Long>?>(listOf(10L), listOf(10L, 11L)), seen)
    }
}
