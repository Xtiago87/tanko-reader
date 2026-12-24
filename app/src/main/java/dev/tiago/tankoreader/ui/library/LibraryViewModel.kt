package dev.tiago.tankoreader.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Library (01, 02a, 02b, 09a). Shows one section at a time; the section comes from
 * `Route.Library.rootId` (SavedStateHandle) and then from the tabs / rail. Owner: #13.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val library: LibraryRepository,
    private val scanner: LibraryScanner,
    /** Exposed for [LocalCoverLoader]. */
    val coverLoader: CoverLoader,
) : ViewModel() {

    private val requestedRootId: StateFlow<Long?> =
        savedStateHandle.getStateFlow(KEY_SELECTED_ROOT, savedStateHandle.get<Long>(ARG_ROOT_ID))

    private val requestedSeriesId = MutableStateFlow<Long?>(null)

    private val sections = library.observeSections()

    /** Section actually shown: the requested one if it still exists, else the first. */
    private val shownRootId = combine(sections, requestedRootId) { list, requested ->
        resolveRootId(list, requested)
    }.distinctUntilChanged()

    /** Content tagged with its root, so a section never shows the content of the previous one. */
    private val content = shownRootId.flatMapLatest { rootId ->
        if (rootId == null) {
            flowOf(null)
        } else {
            library.observeSection(rootId)
                .map { rootId to it }
                .onStart { emit(rootId to contentOnScreen(rootId)) }
        }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        sections,
        shownRootId,
        content,
        scanner.state,
        requestedSeriesId,
    ) { list, rootId, tagged, scan, seriesId ->
        if (list.isEmpty() || rootId == null) {
            LibraryUiState.NoSections
        } else {
            val sectionContent = tagged?.takeIf { it.first == rootId }?.second
            LibraryUiState.Ready(
                sections = list,
                selectedRootId = rootId,
                content = sectionContent,
                isScanning = scan.isVisible,
                selectedSeriesId = resolveSeriesId(sectionContent, seriesId),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LibraryUiState.Loading)

    /**
     * What the screen already shows of [rootId]. After some seconds in the background the flows
     * restart; starting them from null would blank the list and lose its scroll position (#56).
     */
    private fun contentOnScreen(rootId: Long): SectionContent? =
        (uiState.value as? LibraryUiState.Ready)?.takeIf { it.selectedRootId == rootId }?.content

    /** Tab (compact) or rail item (medium/expanded). */
    fun selectSection(rootId: Long) {
        if (savedStateHandle.get<Long>(KEY_SELECTED_ROOT) == rootId) return
        savedStateHandle[KEY_SELECTED_ROOT] = rootId
        requestedSeriesId.value = null
    }

    /** Expanded (02b): series shown in the detail pane. */
    fun selectSeries(folderId: Long) {
        requestedSeriesId.value = folderId
    }

    /** Sort menu (decision 6): saved per section by #12. */
    fun setSort(sort: SeriesSort) {
        val state = uiState.value as? LibraryUiState.Ready ?: return
        viewModelScope.launch { library.setSeriesSort(state.selectedRootId, sort) }
    }

    /** Sync icon: every root. */
    fun rescanAll() = scanner.requestScan(null)

    /** "Procurar de novo" in the empty / error state of a section. */
    fun rescanSection(rootId: Long) = scanner.requestScan(rootId)

    companion object {
        /** Argument name of `Route.Library.rootId`. */
        const val ARG_ROOT_ID = "rootId"
        private const val KEY_SELECTED_ROOT = "selectedRootId"
        private const val STOP_TIMEOUT_MS = 5_000L

        internal fun resolveRootId(sections: List<LibrarySection>, requested: Long?): Long? =
            sections.firstOrNull { it.rootId == requested }?.rootId ?: sections.firstOrNull()?.rootId

        /**
         * Expanded detail pane: the requested series if it is in this section, else the first
         * "Continuar lendo" entry, else the first series at the top level. Null if there is none.
         */
        internal fun resolveSeriesId(content: SectionContent?, requested: Long?): Long? {
            if (content == null) return null
            val ids = content.continueReading.map { it.series.folderId } +
                content.items.filterIsInstance<LibraryItem.Series>().map { it.folderId }
            return ids.firstOrNull { it == requested } ?: ids.firstOrNull()
        }
    }
}
