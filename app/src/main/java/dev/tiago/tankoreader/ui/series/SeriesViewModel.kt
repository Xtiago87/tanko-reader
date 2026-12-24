package dev.tiago.tankoreader.ui.series

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import dev.tiago.tankoreader.ui.library.CoverLoader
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

/**
 * Series screen (03) and the detail pane of the expanded library (02b). Joins the library data
 * (#12) with the reading settings (#15) in [SeriesUiState.Ready]. Owner: #13.
 *
 * The series comes from `Route.Series.folderId` (SavedStateHandle); the expanded library has no
 * such argument and calls [show] instead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SeriesViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val library: LibraryRepository,
    private val readingSettings: ReadingSettingsRepository,
    /** Exposed for [dev.tiago.tankoreader.ui.library.LocalCoverLoader]. */
    val coverLoader: CoverLoader,
) : ViewModel() {

    /** Library sections, for the rail on medium/expanded widths. */
    val sections: StateFlow<List<LibrarySection>> = library.observeSections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val folderId = MutableStateFlow(savedStateHandle.get<Long>(ARG_FOLDER_ID))
    private val chapterOrder = MutableStateFlow(ChapterOrder.ASCENDING)

    val uiState: StateFlow<SeriesUiState> = folderId.filterNotNull().flatMapLatest { id ->
        combine(
            library.observeSeries(id),
            readingSettings.observeSeriesSettings(id).onStart<SeriesReadingSettings?> { emit(onScreen(id)?.settings) },
            chapterOrder,
        ) { detail, settings, order ->
            if (detail == null) {
                SeriesUiState.NotFound
            } else {
                SeriesUiState.Ready(detail = detail, settings = settings, chapterOrder = order)
            }
        }.onStart { if (onScreen(id) == null) emit(SeriesUiState.Loading) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SeriesUiState.Loading)

    /** [id] if already shown: when the flows restart after the background, it stays until the new data arrives (#56). */
    private fun onScreen(id: Long): SeriesUiState.Ready? =
        (uiState.value as? SeriesUiState.Ready)?.takeIf { it.detail.summary.folderId == id }

    /** Expanded library: shows another series in the detail pane. The chapter order resets. */
    fun show(seriesFolderId: Long) {
        if (folderId.value == seriesFolderId) return
        chapterOrder.value = ChapterOrder.ASCENDING
        folderId.value = seriesFolderId
    }

    /** "Crescente" ↔ "Decrescente" (decision 5: only on screen, not saved). */
    fun toggleChapterOrder() {
        chapterOrder.value = when (chapterOrder.value) {
            ChapterOrder.ASCENDING -> ChapterOrder.DESCENDING
            ChapterOrder.DESCENDING -> ChapterOrder.ASCENDING
        }
    }

    companion object {
        /** Argument name of `Route.Series.folderId`. */
        const val ARG_FOLDER_ID = "folderId"
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
