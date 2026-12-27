package dev.tiago.tankoreader.ui.settings

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.model.AddRootResult
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val scanner = FakeScanner()
    private val roots = FakeRoots()

    private fun TestScope.viewModel(): SettingsViewModel {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile("prefs.preferences_pb") }
        val vm = SettingsViewModel(UserPreferencesRepository(dataStore), scanner, roots, FakeLibrary)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `summary lists roots in section order and sums their series`() = runTest {
        roots.value = listOf(root(1, "Mangá", 10), root(2, "HQ", 6))
        val vm = viewModel()

        val state = vm.uiState.first { it.rootNames.isNotEmpty() }
        assertEquals(listOf("Mangá", "HQ"), state.rootNames)
        assertEquals(16, state.seriesCount)
        assertEquals(FakeLibrary.sections, state.sections)
    }

    @Test
    fun `rescan asks the scanner for every root`() = runTest {
        val vm = viewModel()

        vm.rescan()

        assertEquals(listOf<Long?>(null), scanner.requests)
    }

    @Test
    fun `rescan is ignored while a scan is running`() = runTest {
        scanner.mutableState.value = ScanState.Scanning(rootId = null)
        val vm = viewModel()
        vm.uiState.first { it.scanning }

        vm.rescan()

        assertTrue(scanner.requests.isEmpty())
    }

    @Test
    fun `an automatic scan neither shows nor blocks the button`() = runTest {
        scanner.mutableState.value = ScanState.Scanning(rootId = null, automatic = true)
        val vm = viewModel()
        assertFalse(vm.uiState.first { it.sections.isNotEmpty() }.scanning)

        vm.rescan()

        assertEquals(listOf<Long?>(null), scanner.requests)
    }

    @Test
    fun `scanning shows while the scan runs and the last scan comes back when it ends`() = runTest {
        val vm = viewModel()
        vm.uiState.first { it.sections.isNotEmpty() && !it.scanning }

        scanner.mutableState.value = ScanState.Scanning(rootId = null)
        vm.uiState.first { it.scanning }

        scanner.lastScanAt.value = System.currentTimeMillis()
        scanner.mutableState.value = ScanState.Idle
        val done = vm.uiState.first { !it.scanning && it.lastScan is LastScanLabel.Today }
        assertFalse(done.scanning)
    }

    @Test
    fun `last scan comes from the scanner`() = runTest {
        val vm = viewModel()
        assertEquals(LastScanLabel.Never, vm.uiState.first { it.sections.isNotEmpty() }.lastScan)

        scanner.lastScanAt.value = System.currentTimeMillis()

        vm.uiState.first { it.lastScan is LastScanLabel.Today }
    }

    @Test
    fun `theme and dynamic accent are saved`() = runTest {
        val vm = viewModel()

        vm.setThemeMode(ThemeMode.SYSTEM)
        vm.setDynamicAccent(true)

        val state = vm.uiState.first { it.themeMode == ThemeMode.SYSTEM && it.dynamicAccent }
        assertFalse(state.scanning)
    }

    private fun root(id: Long, name: String, series: Int) = LibraryRootFolder(
        rootId = id,
        name = name,
        pathLabel = "Armazenamento interno › $name",
        seriesCount = series,
        defaultDirection = ReadingDirection.LTR,
        accessible = true,
    )
}

private class FakeScanner : LibraryScanner {
    val mutableState = MutableStateFlow<ScanState>(ScanState.Idle)
    val lastScanAt = MutableStateFlow<Long?>(null)
    val requests = mutableListOf<Long?>()

    override val state: StateFlow<ScanState> = mutableState
    override fun observeLastScanAt(): Flow<Long?> = lastScanAt
    override fun requestScan(rootId: Long?) {
        requests += rootId
    }
    override suspend fun awaitPendingScan() = false
    override fun onAppBackground() = Unit
    override fun onAppForeground() = Unit
}

private class FakeRoots : LibraryRootsRepository {
    var value: List<LibraryRootFolder>
        get() = flow.value
        set(v) {
            flow.value = v
        }
    private val flow = MutableStateFlow<List<LibraryRootFolder>>(emptyList())

    override fun observeRoots(): Flow<List<LibraryRootFolder>> = flow
    override suspend fun addRoot(treeUri: Uri): AddRootResult = AddRootResult.Failed
    override suspend fun removeRoot(rootId: Long) = Unit
    override suspend fun reorderRoots(orderedRootIds: List<Long>) = Unit
}

private object FakeLibrary : LibraryRepository {
    val sections = listOf(
        LibrarySection(rootId = 1, name = "Mangá", seriesCount = 10, defaultDirection = ReadingDirection.RTL, accessible = true),
    )

    override fun observeSections(): Flow<List<LibrarySection>> = flowOf(sections)
    override fun observeSection(rootId: Long): Flow<SectionContent?> = flowOf(null)
    override fun observeGroup(folderId: Long): Flow<GroupDetail?> = flowOf(null)
    override fun observeSeries(folderId: Long): Flow<SeriesDetail?> = flowOf(null)
    override suspend fun setSeriesSort(rootId: Long, sort: SeriesSort) = Unit
}
