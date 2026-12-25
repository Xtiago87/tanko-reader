package dev.tiago.tankoreader.ui.reader

import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingSettings

/** Why a chapter could not be opened (mockup 09b). Maps from PageRendererException. */
enum class ReaderError { NOT_FOUND, PASSWORD_PROTECTED, CORRUPTED, UNREADABLE, NO_SPACE }

/**
 * Reader (05, 06, 07, 07b, 09b). Owner: #14. Bitmaps are not part of this state: they go through a
 * separate flow/cache so a page render never recomposes the pager (lesson from PR #32).
 */
sealed interface ReaderUiState {
    data object Loading : ReaderUiState

    /** [document] is null when the chapter was not in the library to begin with. "Pular para cap. N" uses document.next. */
    data class Error(val error: ReaderError, val document: ReaderDocument?) : ReaderUiState

    data class Ready(
        val document: ReaderDocument,
        val pageCount: Int,
        /** Zero-based. Survives rotation and process death (issue #14, item 3). */
        val currentPage: Int,
        /** Effective settings of the series (section default + overrides). */
        val settings: ReadingSettings,
        /** Global preference (DataStore), AGENTS.md §5. */
        val lockOrientation: Boolean,
    ) : ReaderUiState
}
