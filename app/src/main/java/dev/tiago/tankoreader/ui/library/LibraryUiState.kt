package dev.tiago.tankoreader.ui.library

import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SectionContent

/**
 * Library screen (mockups 01, 02a, 02b, 09a, 10). Owner: #13. Fed by LibraryRepository and
 * LibraryScanner (#12).
 */
sealed interface LibraryUiState {
    data object Loading : LibraryUiState

    /** No root folder in the library: the empty state leads to "Pastas da biblioteca". */
    data object NoSections : LibraryUiState

    data class Ready(
        /** Tabs (compact) / rail items (medium, expanded), in the user's order. */
        val sections: List<LibrarySection>,
        val selectedRootId: Long,
        /** Null while the selected section loads. Empty items = "Nenhum PDF ou quadrinho por aqui" (09a). */
        val content: SectionContent?,
        /** Sync icon spins while a scan runs. */
        val isScanning: Boolean,
        /** Expanded (02b): series shown in the detail pane; null = first "Continuar lendo" or first series. */
        val selectedSeriesId: Long? = null,
    ) : LibraryUiState
}
