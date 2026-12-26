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
        /**
         * Children in the chosen order. The generated "Avulsos" series comes last from #12
         * (decision 7) and stays last in any order.
         */
        val orderedChildren: List<LibraryItem>
            get() {
                if (childOrder == ChapterOrder.ASCENDING) return detail.children
                val (loose, folders) = detail.children.partition { it is LibraryItem.Series && it.summary.isLoose }
                return folders.asReversed() + loose
            }
    }
}
