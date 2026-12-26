package dev.tiago.tankoreader.ui.series

import androidx.lifecycle.SavedStateHandle
import dev.tiago.tankoreader.domain.model.Breadcrumb
import dev.tiago.tankoreader.domain.model.Chapter
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.ui.library.FakeLibraryRepository
import dev.tiago.tankoreader.ui.library.FakeReadingSettingsRepository
import dev.tiago.tankoreader.ui.library.NoCovers
import dev.tiago.tankoreader.ui.library.Samples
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SeriesViewModelTest {

    private val library = FakeLibraryRepository()
    private val settings = FakeReadingSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun detail(id: Long, chapters: Int = 3) = SeriesDetail(
        summary = Samples.summary(id),
        rootId = 1,
        sectionName = "Mangá",
        breadcrumbs = listOf(Breadcrumb(null, "Mangá"), Breadcrumb(id, "Series $id")),
        totalPages = null,
        chapters = (1..chapters).map { Chapter(id * 100 + it, "Cap $it", "cap $it.pdf", null, 0, ChapterState.Unread) },
    )

    private fun TestScope.viewModel(folderId: Long?): SeriesViewModel {
        val handle = SavedStateHandle(if (folderId != null) mapOf(SeriesViewModel.ARG_FOLDER_ID to folderId) else emptyMap())
        val vm = SeriesViewModel(handle, library, settings, NoCovers)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `joins library data and reading settings`() = runTest {
        library.series.value = mapOf(5L to detail(5))
        val vm = viewModel(5)
        val withoutSettings = vm.uiState.value as SeriesUiState.Ready
        assertNull(withoutSettings.settings)

        val readingSettings = SeriesReadingSettings(5, "Mangá", ReadingSettings(direction = ReadingDirection.RTL))
        settings.settings.value = mapOf(5L to readingSettings)
        assertEquals(readingSettings, (vm.uiState.value as SeriesUiState.Ready).settings)
    }

    @Test
    fun `missing series is not found`() = runTest {
        val vm = viewModel(5)
        assertEquals(SeriesUiState.NotFound, vm.uiState.value)
    }

    @Test
    fun `order toggles and reverses the chapters`() = runTest {
        library.series.value = mapOf(5L to detail(5))
        val vm = viewModel(5)
        vm.toggleChapterOrder()
        val state = vm.uiState.value as SeriesUiState.Ready
        assertEquals(ChapterOrder.DESCENDING, state.chapterOrder)
        assertEquals(listOf("Cap 3", "Cap 2", "Cap 1"), state.orderedChapters.map { it.title })
    }

    @Test
    fun `detail pane waits for show and resets the order when the series changes`() = runTest {
        library.series.value = mapOf(5L to detail(5), 6L to detail(6))
        val vm = viewModel(null)
        assertEquals(SeriesUiState.Loading, vm.uiState.value)
        vm.show(5)
        vm.toggleChapterOrder()
        vm.show(6)
        val state = vm.uiState.value as SeriesUiState.Ready
        assertEquals(6L, state.detail.summary.folderId)
        assertEquals(ChapterOrder.ASCENDING, state.chapterOrder)
    }

    @Test
    fun `coming back after a while in the background never blanks the chapters`() = runTest {
        library.series.value = mapOf(5L to detail(5))
        val readingSettings = SeriesReadingSettings(5, "Mangá", ReadingSettings(direction = ReadingDirection.RTL))
        settings.settings.value = mapOf(5L to readingSettings)
        val vm = SeriesViewModel(SavedStateHandle(mapOf(SeriesViewModel.ARG_FOLDER_ID to 5L)), library, settings, NoCovers)
        val screen = launch { vm.uiState.collect {} }
        delay(100)
        screen.cancel()
        delay(60_000)

        library.latencyMs = 50
        library.series.value = mapOf(5L to detail(5, chapters = 4))
        val seen = mutableListOf<SeriesUiState>()
        val back = launch { vm.uiState.collect { seen += it } }
        delay(100)
        back.cancel()

        assertEquals(listOf(3, 4), seen.map { (it as SeriesUiState.Ready).detail.chapters.size })
        assertEquals(listOf(readingSettings, readingSettings), seen.map { (it as SeriesUiState.Ready).settings })
    }

    @Test
    fun `another series still starts loading`() = runTest {
        library.series.value = mapOf(5L to detail(5), 6L to detail(6))
        val vm = viewModel(5)
        library.latencyMs = 50

        vm.show(6)

        assertEquals(SeriesUiState.Loading, vm.uiState.value)
    }
}
