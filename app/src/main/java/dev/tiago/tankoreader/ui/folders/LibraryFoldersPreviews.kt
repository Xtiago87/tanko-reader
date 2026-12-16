package dev.tiago.tankoreader.ui.folders

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.LibraryPreviewTheme
import dev.tiago.tankoreader.ui.library.LibrarySampleData
import dev.tiago.tankoreader.ui.library.PaneDivider
import dev.tiago.tankoreader.ui.library.PhonePreview
import dev.tiago.tankoreader.ui.library.libraryLayout
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

private val sampleState = LibraryFoldersUiState(loading = false, roots = LibrarySampleData.roots)

@Composable
private fun SampleFoldersScreen(state: LibraryFoldersUiState, dragState: FolderDragState = rememberFolderDragState()) {
    val compact = libraryLayout() == LibraryLayout.COMPACT
    RailLayout(selected = RailDestination.SETTINGS, onOpenSettings = {}, sections = LibrarySampleData.sections) {
        LibraryFoldersContent(
            state = state,
            style = if (compact) FoldersStyle.COMPACT else FoldersStyle.MEDIUM,
            actions = FoldersActions(),
            onBack = {},
            dragState = dragState,
        )
    }
}

/** 12a (phone) and 13a (tablet in portrait, a folder being read). */
@Preview(name = "Celular", device = "id:pixel_7", showBackground = true, backgroundColor = 0xFF000000)
@Preview(name = "Tablet em pé", device = "spec:width=800dp,height=1280dp,dpi=320", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LibraryFoldersScreenPreview() {
    val webtoon = LibraryRootFolder(3, "Webtoon", "Armazenamento interno › Download › Webtoon", 3, ReadingDirection.LTR, true)
    TankoReaderTheme {
        SampleFoldersScreen(
            sampleState.copy(roots = sampleState.roots + webtoon, scanState = ScanState.Scanning(3)),
        )
    }
}

/** 12b: dragging HQ to the first position. */
@PhonePreview
@Composable
private fun LibraryFoldersDragPreview() {
    val drag = FolderDragState().apply {
        draggingId = LibrarySampleData.HQ_ID
        fromIndex = 1
        targetIndex = 0
    }
    TankoReaderTheme { SampleFoldersScreen(sampleState, drag) }
}

/** 13b: the pane as Settings embeds it on expanded windows (list of settings on the left, #15). */
@Preview(name = "Tablet deitado", device = "spec:width=1280dp,height=800dp,dpi=320", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LibraryFoldersPanePreview() {
    LibraryPreviewTheme {
        RailLayout(selected = RailDestination.SETTINGS, onOpenSettings = {}, sections = LibrarySampleData.sections) {
            Row {
                androidx.compose.foundation.layout.Spacer(Modifier.width(400.dp))
                PaneDivider()
                LibraryFoldersContent(state = sampleState, style = FoldersStyle.PANE, actions = FoldersActions())
            }
        }
    }
}

/** 12c: remove confirmation. */
@PhonePreview
@Composable
private fun RemoveFolderDialogPreview() {
    TankoReaderTheme { RemoveFolderDialog(LibrarySampleData.roots[1], onConfirm = {}, onDismiss = {}) }
}
