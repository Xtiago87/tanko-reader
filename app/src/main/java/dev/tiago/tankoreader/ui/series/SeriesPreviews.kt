package dev.tiago.tankoreader.ui.series

import androidx.compose.runtime.Composable
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.ui.library.LibraryPreviewTheme
import dev.tiago.tankoreader.ui.library.LibraryPreviews
import dev.tiago.tankoreader.ui.library.LibrarySampleData
import dev.tiago.tankoreader.ui.library.PhonePreview
import dev.tiago.tankoreader.ui.library.libraryLayout

@Composable
private fun SampleSeries(state: SeriesUiState) {
    SeriesContent(
        state = state,
        layout = libraryLayout(),
        sections = LibrarySampleData.sections,
        onOpenChapter = {},
        onBack = {},
        onToggleOrder = {},
        onOpenReadingSettings = {},
        onOpenSection = {},
        onOpenSettings = {},
    )
}

/** 03 (phone); tablets use the detail layout of 02b, with the rail. */
@LibraryPreviews
@Composable
private fun SeriesScreenPreview() {
    LibraryPreviewTheme {
        SampleSeries(SeriesUiState.Ready(LibrarySampleData.laminaDoVentoDetail, LibrarySampleData.laminaDoVentoSettings))
    }
}

/** Volumes in webtoon mode, descending order, never opened. */
@PhonePreview
@Composable
private fun SeriesVolumesPreview() {
    val detail = LibrarySampleData.laminaDoVentoDetail
    val notStarted = detail.copy(
        summary = detail.summary.copy(
            name = "Hanami",
            unit = ChapterUnit.VOLUME,
            readCount = 0,
            fraction = 0f,
            status = SeriesStatus.NOT_STARTED,
            resume = detail.summary.resume?.copy(chapterTitle = "Vol 01", page = 0),
        ),
        totalPages = null,
        chapters = detail.chapters.take(8).mapIndexed { i, c ->
            c.copy(title = "Vol %02d".format(i + 1), state = dev.tiago.tankoreader.domain.model.ChapterState.Unread, pageCount = null)
        },
    )
    val settings = LibrarySampleData.laminaDoVentoSettings.copy(modeOverride = ReadingMode.VERTICAL)
    LibraryPreviewTheme {
        SampleSeries(SeriesUiState.Ready(notStarted, settings, ChapterOrder.DESCENDING))
    }
}

/** The series left the library. */
@PhonePreview
@Composable
private fun SeriesNotFoundPreview() {
    LibraryPreviewTheme { SampleSeries(SeriesUiState.NotFound) }
}
