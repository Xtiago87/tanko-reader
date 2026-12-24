package dev.tiago.tankoreader.ui.folders

import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.ui.library.FakeLibraryRepository
import dev.tiago.tankoreader.ui.library.FakeLibraryScanner
import dev.tiago.tankoreader.ui.library.FakeReadingSettingsRepository
import dev.tiago.tankoreader.ui.library.FakeRootsRepository
import dev.tiago.tankoreader.ui.library.Samples
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryFoldersViewModelTest {

    private val roots = FakeRootsRepository()
    private val settings = FakeReadingSettingsRepository()
    private val scanner = FakeLibraryScanner()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): LibraryFoldersViewModel {
        val vm = LibraryFoldersViewModel(roots, settings, scanner, FakeLibraryRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun LibraryFoldersViewModel.ids() = uiState.value.roots.map { it.rootId }

    @Test
    fun `moving a folder saves the new section order`() = runTest {
        roots.roots.value = listOf(Samples.root(1), Samples.root(2), Samples.root(3))
        val vm = viewModel()
        vm.moveRoot(rootId = 3, toIndex = 0)
        assertEquals(listOf(listOf(3L, 1L, 2L)), roots.reorders)
        assertEquals(listOf(3L, 1L, 2L), vm.ids())
    }

    @Test
    fun `dropped order shows at once while the save is pending`() = runTest {
        roots.applyReorder = false
        roots.roots.value = listOf(Samples.root(1), Samples.root(2))
        val vm = viewModel()
        vm.moveRoot(rootId = 2, toIndex = 0)
        assertEquals(listOf(2L, 1L), vm.ids())
        // A folder added meanwhile: the pending order no longer applies.
        roots.roots.value = listOf(Samples.root(1), Samples.root(2), Samples.root(3))
        assertEquals(listOf(1L, 2L, 3L), vm.ids())
    }

    @Test
    fun `moving to the same place does nothing`() = runTest {
        roots.roots.value = listOf(Samples.root(1), Samples.root(2))
        val vm = viewModel()
        vm.moveRoot(rootId = 1, toIndex = 0)
        vm.moveRoot(rootId = 9, toIndex = 0)
        assertTrue(roots.reorders.isEmpty())
    }

    @Test
    fun `direction chip toggles the section default`() = runTest {
        roots.roots.value = listOf(Samples.root(1), Samples.root(2, ReadingDirection.RTL))
        val vm = viewModel()
        vm.toggleDirection(vm.uiState.value.roots[0])
        vm.toggleDirection(vm.uiState.value.roots[1])
        assertEquals(listOf(1L to ReadingDirection.RTL, 2L to ReadingDirection.LTR), settings.sectionDirections)
    }

    @Test
    fun `snackbar action switches a new folder to right to left`() = runTest {
        roots.roots.value = listOf(Samples.root(1))
        val vm = viewModel()
        vm.switchDirection(1)
        assertEquals(listOf(1L to ReadingDirection.RTL), settings.sectionDirections)
    }

    @Test
    fun `remove goes to the repository`() = runTest {
        roots.roots.value = listOf(Samples.root(1), Samples.root(2))
        val vm = viewModel()
        vm.removeRoot(1)
        assertEquals(listOf(1L), roots.removed)
        assertEquals(listOf(2L), vm.ids())
    }

    @Test
    fun `scan state marks the folder being read`() = runTest {
        roots.roots.value = listOf(Samples.root(1), Samples.root(2))
        val vm = viewModel()
        scanner.scanState.value = ScanState.Scanning(2)
        assertFalse(vm.uiState.value.isScanning(1))
        assertTrue(vm.uiState.value.isScanning(2))
        scanner.scanState.value = ScanState.Scanning(null)
        assertTrue(vm.uiState.value.isScanning(1))
        scanner.scanState.value = ScanState.Scanning(null, automatic = true)
        assertFalse(vm.uiState.value.isScanning(1))
    }

    @Test
    fun `reorder helper`() {
        assertEquals(listOf(2L, 3L, 1L), LibraryFoldersViewModel.reorder(listOf(1, 2, 3), 1, 5))
        assertNull(LibraryFoldersViewModel.reorder(listOf(1, 2, 3), 2, 1))
        assertNull(LibraryFoldersViewModel.reorder(listOf(1, 2, 3), 7, 0))
    }

    @Test
    fun `drag target crosses a neighbour after half of it`() {
        val heights = listOf(100, 100, 100)
        assertEquals(1, dragTargetIndex(from = 1, offset = 40f, heights = heights, gapPx = 8f))
        assertEquals(2, dragTargetIndex(from = 1, offset = 60f, heights = heights, gapPx = 8f))
        assertEquals(0, dragTargetIndex(from = 1, offset = -60f, heights = heights, gapPx = 8f))
        assertEquals(0, dragTargetIndex(from = 2, offset = -500f, heights = heights, gapPx = 8f))
        assertEquals(2, dragTargetIndex(from = 0, offset = 500f, heights = heights, gapPx = 8f))
    }
}
