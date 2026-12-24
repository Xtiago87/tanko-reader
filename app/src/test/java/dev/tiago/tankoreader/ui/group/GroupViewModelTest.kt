package dev.tiago.tankoreader.ui.group

import androidx.lifecycle.SavedStateHandle
import dev.tiago.tankoreader.domain.model.Breadcrumb
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.GroupSummary
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.ui.library.FakeLibraryRepository
import dev.tiago.tankoreader.ui.library.NoCovers
import dev.tiago.tankoreader.ui.library.Samples
import dev.tiago.tankoreader.ui.series.ChapterOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GroupViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the group, keeps the repository order and reverses on toggle`() = runTest {
        val library = FakeLibraryRepository()
        val children = listOf(Samples.summary(11, "Arco 1"), Samples.summary(12, "Arco 2"), Samples.summary(13, "Avulsos"))
            .map(LibraryItem::Series)
        library.groups.value = mapOf(
            1L to GroupDetail(
                summary = GroupSummary(1, "Capitã Aurora", 3, 30, listOf(11, 12), 0, 0f, SeriesStatus.NOT_STARTED, ChapterUnit.VOLUME),
                sectionName = "HQ",
                breadcrumbs = listOf(Breadcrumb(null, "HQ"), Breadcrumb(1, "Capitã Aurora")),
                children = children,
                direction = ReadingDirection.LTR,
            ),
        )
        val vm = GroupViewModel(SavedStateHandle(mapOf(GroupViewModel.ARG_FOLDER_ID to 1L)), library, NoCovers)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val ready = vm.uiState.value as GroupUiState.Ready
        // "Avulsos" stays where #12 puts it (last, decision 7).
        assertEquals(listOf("Arco 1", "Arco 2", "Avulsos"), ready.orderedChildren("Avulsos").map { it.name })

        vm.toggleChildOrder()
        val reversed = vm.uiState.value as GroupUiState.Ready
        assertEquals(ChapterOrder.DESCENDING, reversed.childOrder)
        // "Avulsos" stays last in any order (decision 7).
        assertEquals(listOf("Arco 2", "Arco 1", "Avulsos"), reversed.orderedChildren("Avulsos").map { it.name })

        library.groups.value = emptyMap()
        assertEquals(GroupUiState.NotFound, vm.uiState.value)
    }

    @Test
    fun `reverses every child when the last one is not the loose series`() {
        val children = listOf(Samples.summary(11, "Arco 1"), Samples.summary(12, "Arco 2")).map(LibraryItem::Series)
        val state = GroupUiState.Ready(
            detail = GroupDetail(
                summary = GroupSummary(1, "Capitã Aurora", 2, 20, listOf(11, 12), 0, 0f, SeriesStatus.NOT_STARTED, ChapterUnit.VOLUME),
                sectionName = "HQ",
                breadcrumbs = listOf(Breadcrumb(null, "HQ"), Breadcrumb(1, "Capitã Aurora")),
                children = children,
                direction = ReadingDirection.LTR,
            ),
            childOrder = ChapterOrder.DESCENDING,
        )
        assertEquals(listOf("Arco 2", "Arco 1"), state.orderedChildren("Avulsos").map { it.name })
    }

    @Test
    fun `coming back after a while in the background never blanks the group`() = runTest {
        val library = FakeLibraryRepository()
        library.groups.value = mapOf(1L to group(listOf(11)))
        val vm = GroupViewModel(SavedStateHandle(mapOf(GroupViewModel.ARG_FOLDER_ID to 1L)), library, NoCovers)
        val screen = launch { vm.uiState.collect {} }
        delay(100)
        screen.cancel()
        delay(60_000)

        library.latencyMs = 50
        library.groups.value = mapOf(1L to group(listOf(11, 12)))
        val seen = mutableListOf<GroupUiState>()
        val back = launch { vm.uiState.collect { seen += it } }
        delay(100)
        back.cancel()

        assertEquals(listOf(1, 2), seen.map { (it as GroupUiState.Ready).detail.children.size })
    }

    private fun group(seriesIds: List<Long>) = GroupDetail(
        summary = GroupSummary(1, "Capitã Aurora", seriesIds.size, 30, seriesIds, 0, 0f, SeriesStatus.NOT_STARTED, ChapterUnit.VOLUME),
        sectionName = "HQ",
        breadcrumbs = listOf(Breadcrumb(null, "HQ"), Breadcrumb(1, "Capitã Aurora")),
        children = seriesIds.map { LibraryItem.Series(Samples.summary(it)) },
        direction = ReadingDirection.LTR,
    )
}
