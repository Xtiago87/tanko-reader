package dev.tiago.tankoreader.ui.readingsettings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingSettingsViewModelTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val settings = FakeReadingSettingsRepository()

    private fun TestScope.viewModel(): Pair<ReadingSettingsViewModel, UserPreferencesRepository> {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile("prefs.preferences_pb") }
        val prefs = UserPreferencesRepository(dataStore)
        val vm = ReadingSettingsViewModel(seriesFolderId = 10, readingSettings = settings, preferences = prefs, libraryRepository = EmptyLibrary)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm to prefs
    }

    @Test
    fun `gone series is Missing so the sheet closes`() = runTest {
        val (vm, _) = viewModel()
        assertEquals(ReadingSettingsUiState.Missing, vm.uiState.first { it != ReadingSettingsUiState.Loading })
    }

    @Test
    fun `ready state combines series settings and the global lock`() = runTest {
        settings.current.value = laminaDoVento()
        val (vm, prefs) = viewModel()

        vm.setLockOrientation(true)

        val state = vm.uiState.first { it is ReadingSettingsUiState.Ready && it.lockOrientation } as ReadingSettingsUiState.Ready
        assertEquals(laminaDoVento(), state.settings)
        assertTrue(prefs.preferences.first().lockOrientation)
    }

    @Test
    fun `choices and restore go to the repository for this series`() = runTest {
        settings.current.value = laminaDoVento()
        val (vm, _) = viewModel()

        vm.setDirection(ReadingDirection.LTR)
        vm.setMode(ReadingMode.VERTICAL)
        vm.setFit(FitMode.HEIGHT)
        val expected = ReadingSettings(ReadingDirection.LTR, ReadingMode.VERTICAL, FitMode.HEIGHT)
        vm.uiState.first { it is ReadingSettingsUiState.Ready && it.settings.effective == expected }

        vm.restore()
        vm.uiState.first { it is ReadingSettingsUiState.Ready && it.settings == laminaDoVento() }
    }

    private fun laminaDoVento() = SeriesReadingSettings(
        seriesFolderId = 10,
        sectionName = "Mangá",
        sectionDefault = ReadingSettings(direction = ReadingDirection.RTL),
    )
}

private class FakeReadingSettingsRepository : ReadingSettingsRepository {
    val current = MutableStateFlow<SeriesReadingSettings?>(null)

    override fun observeSeriesSettings(seriesFolderId: Long): Flow<SeriesReadingSettings?> =
        current.map { it?.takeIf { s -> s.seriesFolderId == seriesFolderId } }

    override suspend fun setDirection(seriesFolderId: Long, direction: ReadingDirection?) {
        current.value = current.value?.copy(directionOverride = direction)
    }

    override suspend fun setMode(seriesFolderId: Long, mode: ReadingMode?) {
        current.value = current.value?.copy(modeOverride = mode)
    }

    override suspend fun setFit(seriesFolderId: Long, fit: FitMode?) {
        current.value = current.value?.copy(fitOverride = fit)
    }

    override suspend fun resetSeries(seriesFolderId: Long) {
        current.value = current.value?.copy(directionOverride = null, modeOverride = null, fitOverride = null)
    }

    override suspend fun setSectionDirection(rootId: Long, direction: ReadingDirection) = Unit
}

private object EmptyLibrary : LibraryRepository {
    override fun observeSections(): Flow<List<LibrarySection>> = flowOf(emptyList())
    override fun observeSection(rootId: Long): Flow<SectionContent?> = flowOf(null)
    override fun observeGroup(folderId: Long): Flow<GroupDetail?> = flowOf(null)
    override fun observeSeries(folderId: Long): Flow<SeriesDetail?> = flowOf(null)
    override suspend fun setSeriesSort(rootId: Long, sort: SeriesSort) = Unit
}
