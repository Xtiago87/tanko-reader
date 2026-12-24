package dev.tiago.tankoreader.ui.group

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.ui.library.CoverLoader
import dev.tiago.tankoreader.ui.series.ChapterOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Group screen (04): the folder from `Route.Group.folderId` (SavedStateHandle). Owner: #13. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GroupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    library: LibraryRepository,
    /** Exposed for [dev.tiago.tankoreader.ui.library.LocalCoverLoader]. */
    val coverLoader: CoverLoader,
) : ViewModel() {

    private val folderId = MutableStateFlow(savedStateHandle.get<Long>(ARG_FOLDER_ID))
    private val childOrder = MutableStateFlow(ChapterOrder.ASCENDING)

    /** Library sections, for the rail on medium/expanded widths. */
    val sections: StateFlow<List<LibrarySection>> = library.observeSections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val uiState: StateFlow<GroupUiState> = folderId.filterNotNull().flatMapLatest { id ->
        combine(library.observeGroup(id), childOrder) { detail, order ->
            if (detail == null) GroupUiState.NotFound else GroupUiState.Ready(detail, order)
        }.onStart { if (!isOnScreen(id)) emit(GroupUiState.Loading) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GroupUiState.Loading)

    /** [id] is already shown: when the flows restart after the background, it stays until the new data arrives (#56). */
    private fun isOnScreen(id: Long): Boolean = (uiState.value as? GroupUiState.Ready)?.detail?.summary?.folderId == id

    /** Keeps the ViewModel in step with the screen argument. */
    fun show(groupFolderId: Long) {
        if (folderId.value == groupFolderId) return
        childOrder.value = ChapterOrder.ASCENDING
        folderId.value = groupFolderId
    }

    fun toggleChildOrder() {
        childOrder.value = when (childOrder.value) {
            ChapterOrder.ASCENDING -> ChapterOrder.DESCENDING
            ChapterOrder.DESCENDING -> ChapterOrder.ASCENDING
        }
    }

    companion object {
        /** Argument name of `Route.Group.folderId`. */
        const val ARG_FOLDER_ID = "folderId"
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
