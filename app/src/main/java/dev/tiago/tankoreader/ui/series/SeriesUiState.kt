package dev.tiago.tankoreader.ui.series

import dev.tiago.tankoreader.domain.model.Chapter
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings

/** Chapter list order ("Crescente" in mockups 02b and 03). Not persisted. */
enum class ChapterOrder { ASCENDING, DESCENDING }

/** Series screen (03) and detail pane (02b). Owner: #13. */
sealed interface SeriesUiState {
    data object Loading : SeriesUiState

    /** The folder left the library (rescan or root removed). */
    data object NotFound : SeriesUiState

    data class Ready(
        /** Library data (#12, [dev.tiago.tankoreader.domain.repository.LibraryRepository]). */
        val detail: SeriesDetail,
        /**
         * Reading settings (#15, [dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository]),
         * combined by the ViewModel. Null until the settings flow emits.
         */
        val settings: SeriesReadingSettings? = null,
        val chapterOrder: ChapterOrder = ChapterOrder.ASCENDING,
    ) : SeriesUiState {
        /** Chapters in the order shown (natural order from #12, reversed for "Decrescente"). */
        val orderedChapters: List<Chapter>
            get() = if (chapterOrder == ChapterOrder.ASCENDING) detail.chapters else detail.chapters.asReversed()
    }
}
