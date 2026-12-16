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
         * Children in the chosen order. #12 delivers the "Avulsos" series last (decision 7) and it
         * stays last in any order, so reversing keeps a last series named [looseSeriesName] at the
         * end. The domain model has no flag for it; a real folder with that name that #12 happened
         * to sort last also stays last, which is harmless.
         */
        fun orderedChildren(looseSeriesName: String): List<LibraryItem> {
            val children = detail.children
            if (childOrder == ChapterOrder.ASCENDING) return children
            val last = children.lastOrNull()
            val keepLast = last is LibraryItem.Series && last.name == looseSeriesName
            return if (keepLast) children.dropLast(1).asReversed() + last else children.asReversed()
        }
    }
}
