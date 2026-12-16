package dev.tiago.tankoreader.ui.group

import dev.tiago.tankoreader.domain.model.GroupDetail

/** Group screen (mockup 04). Owner: #13. */
sealed interface GroupUiState {
    data object Loading : GroupUiState

    data object NotFound : GroupUiState

    data class Ready(val detail: GroupDetail) : GroupUiState
}
