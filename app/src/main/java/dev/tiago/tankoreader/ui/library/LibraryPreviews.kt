package dev.tiago.tankoreader.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.ui.series.SeriesBody
import dev.tiago.tankoreader.ui.series.SeriesUiState
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme

/** Phone, tablet in portrait (medium) and tablet in landscape (expanded), dark by default. */
@Preview(name = "Celular", device = Devices.PIXEL_7, showBackground = true, backgroundColor = 0xFF000000)
@Preview(
    name = "Tablet em pé",
    device = "spec:width=800dp,height=1280dp,dpi=320",
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Preview(
    name = "Tablet deitado",
    device = "spec:width=1280dp,height=800dp,dpi=320",
    showBackground = true,
    backgroundColor = 0xFF000000,
)
annotation class LibraryPreviews

@Preview(name = "Celular", device = Devices.PIXEL_7, showBackground = true, backgroundColor = 0xFF000000)
annotation class PhonePreview

/** Sample covers + theme for the previews of the library screens. */
@Composable
internal fun LibraryPreviewTheme(themeMode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    TankoReaderTheme(themeMode = themeMode) {
        CompositionLocalProvider(LocalCoverLoader provides LibrarySampleData.covers, content = content)
    }
}

@Composable
private fun SampleLibrary(
    content: SectionContent,
    sections: List<LibrarySection> = LibrarySampleData.sections,
    scanning: Boolean = false,
    detail: SeriesUiState.Ready = SeriesUiState.Ready(LibrarySampleData.laminaDoVentoDetail, LibrarySampleData.laminaDoVentoSettings),
) {
    LibraryContent(
        state = LibraryUiState.Ready(
            sections = sections,
            selectedRootId = content.section.rootId,
            content = content,
            isScanning = scanning,
            selectedSeriesId = LibraryViewModel.resolveSeriesId(content, null),
        ),
        actions = LibraryActions(),
        layout = libraryLayout(),
        seriesPane = {
            SeriesBody(
                state = detail,
                wide = true,
                onOpenChapter = {},
                onToggleOrder = {},
                onOpenReadingSettings = {},
                onBack = null,
            )
        },
    )
}

/** 01 (phone), 02a (tablet in portrait), 02b (tablet in landscape). */
@LibraryPreviews
@Composable
private fun LibraryMangaPreview() {
    LibraryPreviewTheme { SampleLibrary(LibrarySampleData.mangaContent) }
}

/** 10: light theme on the phone. */
@PhonePreview
@Composable
private fun LibraryLightPreview() {
    LibraryPreviewTheme(ThemeMode.LIGHT) { SampleLibrary(LibrarySampleData.mangaContent) }
}

/** HQ section: a group (Capitã Aurora) and loose series; on 02b the detail shows Arco 2, being read. */
@LibraryPreviews
@Composable
private fun LibraryHqPreview() {
    LibraryPreviewTheme {
        SampleLibrary(
            LibrarySampleData.hqContent,
            detail = SeriesUiState.Ready(LibrarySampleData.arc2Detail, LibrarySampleData.arc2Settings),
        )
    }
}

/** Root that is itself a series folder: one series named after it (decision 7). */
@PhonePreview
@Composable
private fun LibrarySingleSeriesPreview() {
    LibraryPreviewTheme {
        SampleLibrary(
            LibrarySampleData.singleSeriesContent,
            sections = listOf(LibrarySampleData.singleSeriesSection),
        )
    }
}

/** 09a: the section has no PDF. */
@LibraryPreviews
@Composable
private fun LibraryEmptySectionPreview() {
    LibraryPreviewTheme {
        SampleLibrary(
            LibrarySampleData.emptyContent,
            sections = listOf(LibrarySampleData.manga.copy(seriesCount = 0)),
        )
    }
}

/** No root folder at all. */
@PhonePreview
@Composable
private fun LibraryNoFoldersPreview() {
    LibraryPreviewTheme {
        LibraryContent(state = LibraryUiState.NoSections, actions = LibraryActions(), layout = libraryLayout())
    }
}

/** The folder permission is gone (folder moved, SD card removed). */
@PhonePreview
@Composable
private fun LibraryNoAccessPreview() {
    val section = LibrarySampleData.hq.copy(accessible = false)
    LibraryPreviewTheme {
        SampleLibrary(
            LibrarySampleData.hqContent.copy(section = section),
            sections = listOf(LibrarySampleData.manga, section),
        )
    }
}
