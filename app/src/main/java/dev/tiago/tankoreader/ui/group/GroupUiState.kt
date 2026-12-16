package dev.tiago.tankoreader.ui.group

import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.ui.series.ChapterOrder

/** Group screen (mockup 04). Owner: #13. */
sealed interface GroupUiState {
    data object Loading : GroupUiState

    data object NotFound : GroupUiState

    data class Ready(
        val detail: GroupDetail,
        /** "Nome ↓" in 04: natural order from #12, or reversed. Only on screen, not saved. */
        val childOrder: ChapterOrder = ChapterOrder.ASCENDING,
    ) : GroupUiState {
        val orderedChildren: List<LibraryItem>
            get() = if (childOrder == ChapterOrder.ASCENDING) detail.children else detail.children.asReversed()
    }
}
