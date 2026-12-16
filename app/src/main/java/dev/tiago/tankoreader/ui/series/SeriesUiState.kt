package dev.tiago.tankoreader.ui.series

import dev.tiago.tankoreader.domain.model.SeriesDetail

/** Chapter list order ("Crescente" in mockups 02b and 03). Not persisted. */
enum class ChapterOrder { ASCENDING, DESCENDING }

/** Series screen (03) and detail pane (02b). Owner: #13. */
sealed interface SeriesUiState {
    data object Loading : SeriesUiState

    /** The folder left the library (rescan or root removed). */
    data object NotFound : SeriesUiState

    data class Ready(
        val detail: SeriesDetail,
        val chapterOrder: ChapterOrder = ChapterOrder.ASCENDING,
    ) : SeriesUiState
}
