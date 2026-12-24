package dev.tiago.tankoreader.ui.group

import androidx.compose.runtime.Composable
import dev.tiago.tankoreader.ui.library.LibraryPreviewTheme
import dev.tiago.tankoreader.ui.library.LibraryPreviews
import dev.tiago.tankoreader.ui.library.LibrarySampleData
import dev.tiago.tankoreader.ui.library.libraryLayout

/** 04: Capitã Aurora with its arcs, "Avulsos" last (decision 7). */
@LibraryPreviews
@Composable
private fun GroupScreenPreview() {
    LibraryPreviewTheme {
        GroupContent(
            state = GroupUiState.Ready(LibrarySampleData.capitaAuroraDetail),
            layout = libraryLayout(),
            sections = LibrarySampleData.sections,
            onOpenGroup = {},
            onOpenSeries = {},
            onBack = {},
            onToggleOrder = {},
            onOpenSection = {},
            onOpenSettings = {},
        )
    }
}
