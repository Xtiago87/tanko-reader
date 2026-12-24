package dev.tiago.tankoreader.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.ContinueReading
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.components.SettingsIconButton
import dev.tiago.tankoreader.ui.components.Wordmark
import dev.tiago.tankoreader.ui.series.SeriesDetailPaneRoute
import dev.tiago.tankoreader.ui.theme.Inter
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme

const val RENDERER_DEBUG_ENTRY_TAG = "renderer_debug_entry"

/** Library layout, from the window size class (never "is tablet"; works in split screen). */
enum class LibraryLayout { COMPACT, MEDIUM, EXPANDED }

@Composable
fun libraryLayout(): LibraryLayout {
    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return when {
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> LibraryLayout.EXPANDED
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> LibraryLayout.MEDIUM
        else -> LibraryLayout.COMPACT
    }
}

/** Everything the library can do; built once by [LibraryScreen]. */
class LibraryActions(
    val onSelectSection: (rootId: Long) -> Unit = {},
    val onSelectSeries: (folderId: Long) -> Unit = {},
    val onSetSort: (SeriesSort) -> Unit = {},
    val onRescanAll: () -> Unit = {},
    val onRescanSection: (rootId: Long) -> Unit = {},
    val onOpenGroup: (folderId: Long) -> Unit = {},
    val onOpenSeries: (folderId: Long) -> Unit = {},
    val onOpenChapter: (documentId: Long) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenLibraryFolders: () -> Unit = {},
    val onOpenRendererDebug: (() -> Unit)? = null,
)

/**
 * Library. Compact = app bar + section tabs + 3-column grid (01); medium = rail + 1 pane with a
 * 4-column grid (02a); expanded = rail + series list (400 dp) | series detail (02b).
 */
@Composable
fun LibraryScreen(
    onOpenGroup: (folderId: Long) -> Unit,
    onOpenSeries: (folderId: Long) -> Unit,
    onOpenChapter: (documentId: Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibraryFolders: () -> Unit,
    modifier: Modifier = Modifier,
    // Debug-only entry (long press on "Séries"); #14 moves the debug screen to src/debug but keeps this parameter.
    onOpenRendererDebug: (() -> Unit)? = null,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = LibraryActions(
        onSelectSection = viewModel::selectSection,
        onSelectSeries = viewModel::selectSeries,
        onSetSort = viewModel::setSort,
        onRescanAll = viewModel::rescanAll,
        onRescanSection = viewModel::rescanSection,
        onOpenGroup = onOpenGroup,
        onOpenSeries = onOpenSeries,
        onOpenChapter = onOpenChapter,
        onOpenSettings = onOpenSettings,
        onOpenLibraryFolders = onOpenLibraryFolders,
        onOpenRendererDebug = onOpenRendererDebug,
    )
    CompositionLocalProvider(LocalCoverLoader provides viewModel.coverLoader) {
        LibraryContent(
            state = state,
            actions = actions,
            layout = libraryLayout(),
            modifier = modifier,
            seriesPane = { seriesId -> SeriesDetailPaneRoute(seriesId = seriesId, onOpenChapter = onOpenChapter) },
        )
    }
}

/** Stateless library. [seriesPane] draws the detail pane of the expanded layout. */
@Composable
fun LibraryContent(
    state: LibraryUiState,
    actions: LibraryActions,
    layout: LibraryLayout,
    modifier: Modifier = Modifier,
    seriesPane: @Composable (seriesId: Long) -> Unit = {},
) {
    val ready = state as? LibraryUiState.Ready
    when (layout) {
        LibraryLayout.COMPACT -> CompactLibrary(state, actions, modifier)
        LibraryLayout.MEDIUM, LibraryLayout.EXPANDED -> RailLayout(
            selected = RailDestination.LIBRARY,
            onOpenSettings = actions.onOpenSettings,
            sections = ready?.sections.orEmpty(),
            selectedSectionId = ready?.selectedRootId,
            onOpenSection = actions.onSelectSection,
            modifier = modifier,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)),
            ) {
                if (layout == LibraryLayout.MEDIUM) MediumLibrary(state, actions) else ExpandedLibrary(state, actions, seriesPane)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Compact (01, 10)
// ---------------------------------------------------------------------------------------------

@Composable
private fun CompactLibrary(state: LibraryUiState, actions: LibraryActions, modifier: Modifier) {
    val ready = state as? LibraryUiState.Ready
    val content = ready?.content
    val hasItems = content != null && content.hasAnything
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        // App bar (64 dp): wordmark, sync (only with content, 09a), settings.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = Spacing.space4, end = Spacing.space1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark(Modifier.weight(1f))
            if (hasItems) RescanButton(scanning = ready.isScanning, onClick = actions.onRescanAll)
            SettingsIconButton(onClick = actions.onOpenSettings)
        }
        if (ready != null) {
            SectionTabs(sections = ready.sections, selectedRootId = ready.selectedRootId, onSelect = actions.onSelectSection)
        }
        when {
            state is LibraryUiState.NoSections -> NoFoldersState(actions, Modifier.weight(1f))
            ready == null || content == null -> Spacer(Modifier.weight(1f))
            !content.section.accessible -> NoAccessState(content.section, actions, Modifier.weight(1f))
            !content.hasAnything -> EmptySectionState(content.section, actions, Modifier.weight(1f))
            else -> CompactSectionGrid(content, actions, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CompactSectionGrid(content: SectionContent, actions: LibraryActions, modifier: Modifier) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyVerticalGrid(
        columns = EqualColumns(3),
        modifier = modifier.fillMaxWidth(),
        // Row gaps live on the tiles (see ItemTile), so the head is not pushed away from the grid.
        contentPadding = PaddingValues(start = Spacing.space4, end = Spacing.space4, bottom = bottom + Spacing.space6 - Spacing.space5),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
    ) {
        val continueReading = content.continueReading
        if (continueReading.isNotEmpty()) {
            fullSpan("continue") {
                Column {
                    Overline(
                        stringResource(R.string.library_continue_reading),
                        Modifier.padding(top = Spacing.space6, bottom = Spacing.space3),
                    )
                    ContinueHero(
                        entry = continueReading.first(),
                        coverWidth = 112.dp,
                        tonal = false,
                        onOpenSeries = actions.onOpenSeries,
                        onOpenChapter = actions.onOpenChapter,
                        modifier = Modifier.padding(top = Spacing.space2),
                    )
                    val more = continueReading.drop(1).take(2)
                    if (more.isNotEmpty()) {
                        Row(
                            modifier = Modifier.padding(top = Spacing.space5),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
                        ) {
                            more.forEach { ContinueMini(it, actions.onOpenChapter, Modifier.weight(1f)) }
                            if (more.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (content.items.isNotEmpty()) {
            fullSpan("head") {
                Row(
                    // 40 dp row with the overline centered: 12 dp under the text, as .head in 01.
                    modifier = Modifier.padding(top = if (continueReading.isEmpty()) Spacing.space6 else Spacing.space8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SeriesOverline(stringResource(R.string.library_overline_series), actions, Modifier.weight(1f))
                    SortMenu(current = content.section.seriesSort, onSelect = actions.onSetSort) { open ->
                        LabelAction(
                            text = sortLabel(content.section.seriesSort),
                            icon = R.drawable.ic_expand_more,
                            onClick = open,
                            onClickLabel = stringResource(R.string.library_sort),
                        )
                    }
                }
            }
            items(content.items, key = { it.folderId }) { item ->
                ItemTile(item, actions, Modifier.padding(bottom = Spacing.space5))
            }
        }
    }
}

private fun LazyGridScope.fullSpan(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private val SectionContent.hasAnything: Boolean
    get() = items.isNotEmpty() || continueReading.isNotEmpty()

/** "Séries" overline; long press opens the renderer debug screen (debug builds only). */
@Composable
private fun SeriesOverline(text: String, actions: LibraryActions, modifier: Modifier = Modifier) {
    val debug = actions.onOpenRendererDebug
    val tagged = if (debug != null) {
        Modifier
            .testTag(RENDERER_DEBUG_ENTRY_TAG)
            .pointerInput(debug) { detectTapGestures(onLongPress = { debug() }) }
    } else {
        Modifier
    }
    Box(modifier) { Overline(text, tagged) }
}

/**
 * Section tabs (design-tokens.md §6): titleLarge, active onSurface + 16×2 accent line, count in
 * superscript. Each tab is at least 48 dp tall (touch target) and grows with the system font; the
 * content sits at the bottom as in the mockups.
 */
@Composable
private fun SectionTabs(sections: List<LibrarySection>, selectedRootId: Long, onSelect: (Long) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space6),
        verticalAlignment = Alignment.Bottom,
    ) {
        sections.forEach { section ->
            val selected = section.rootId == selectedRootId
            val faint = TankoTheme.colors.onSurfaceFaint
            Column(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(section.rootId) })
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = buildAnnotatedString {
                        append(section.name)
                        withStyle(
                            SpanStyle(
                                fontFamily = Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                letterSpacing = 0.sp,
                                color = faint,
                                baselineShift = BaselineShift.Superscript,
                            ),
                        ) { append(" ${section.seriesCount}") }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else faint,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .size(width = 16.dp, height = 2.dp)
                        .background(
                            if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.background,
                            RoundedCornerShape(1.dp),
                        ),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// "Continuar lendo"
// ---------------------------------------------------------------------------------------------

/**
 * Big resume card (01, 02a): cover + position, name, chapter progress, "Continuar". As tall as the
 * cover; grows with the system font so the button never leaves the card.
 */
@Composable
private fun ContinueHero(
    entry: ContinueReading,
    coverWidth: Dp,
    tonal: Boolean,
    onOpenSeries: (Long) -> Unit,
    onOpenChapter: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val series = entry.series
    // TalkBack: the cover says what it opens (the series) and carries the series name once; the title
    // below does the same on touch, so it is hidden from TalkBack. Only the button resumes the chapter.
    val coverLabel = stringResource(R.string.library_open_series_named, series.name)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        SeriesCover(
            seriesFolderId = series.folderId,
            modifier = Modifier
                .width(coverWidth)
                .clip(RoundedCornerShape(6.dp))
                .clickable { onOpenSeries(series.folderId) }
                .semantics { contentDescription = coverLabel },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = coverWidth * 1.5f)
                .padding(vertical = 2.dp),
        ) {
            Text(
                resumePositionText(entry.resume),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                series.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clearAndSetSemantics {}
                    .clickable { onOpenSeries(series.folderId) },
            )
            ProgressLine(
                fraction = entry.resume.chapterFraction,
                thick = true,
                modifier = Modifier.padding(top = Spacing.space3, bottom = 6.dp),
            )
            Text(
                readOfTotalText(series.unit, series.readCount, series.chapterCount),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                color = TankoTheme.colors.onSurfaceFaint,
            )
            Spacer(Modifier.weight(1f))
            PillButton(
                text = stringResource(R.string.library_continue),
                icon = R.drawable.ic_play_arrow_fill,
                onClick = { onOpenChapter(entry.resume.documentId) },
                contentDescription = stringResource(R.string.library_continue_reading),
                small = true,
                tonal = tonal,
                // The spacer above is gone when large text outgrows the cover.
                modifier = if (LocalDensity.current.fontScale > 1f) Modifier.padding(top = Spacing.space2) else Modifier,
            )
        }
    }
}

/** Small resume entry under the hero (01): opens the chapter where it stopped. */
@Composable
private fun ContinueMini(entry: ContinueReading, onOpenChapter: (Long) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClickLabel = stringResource(R.string.library_continue)) { onOpenChapter(entry.resume.documentId) },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesCover(entry.series.folderId, Modifier.width(40.dp), shape = SmallCoverShape)
        Column(Modifier.weight(1f)) {
            Text(
                entry.series.name,
                style = TileTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                resumePositionText(entry.resume, short = true),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ProgressLine(entry.resume.chapterFraction, Modifier.padding(top = 6.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Grid tile (01, 02a)
// ---------------------------------------------------------------------------------------------

private val TileTitleStyle
    @Composable get() = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 18.sp)

@Composable
private fun ItemTile(item: LibraryItem, actions: LibraryActions, modifier: Modifier = Modifier) {
    val isNew = (item as? LibraryItem.Series)?.summary?.isNew == true
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable {
                when (item) {
                    is LibraryItem.Series -> actions.onOpenSeries(item.folderId)
                    is LibraryItem.Group -> actions.onOpenGroup(item.folderId)
                }
            },
    ) {
        SeriesCover(item.coverSeriesId, Modifier.fillMaxWidth()) {
            if (isNew) NewBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        ProgressLine(item.fraction, Modifier.padding(top = Spacing.space2), done = item.isCompleted)
        Text(
            item.name,
            style = TileTitleStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.space2),
        )
        Text(
            text = when (item) {
                is LibraryItem.Series -> tileSubtitle(item.summary)
                is LibraryItem.Group -> groupTileSubtitle(item.summary)
            },
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Medium (02a)
// ---------------------------------------------------------------------------------------------

@Composable
private fun MediumLibrary(state: LibraryUiState, actions: LibraryActions) {
    val ready = state as? LibraryUiState.Ready
    val content = ready?.content
    when {
        state is LibraryUiState.NoSections -> NoFoldersState(actions, Modifier.fillMaxSize())
        ready == null || content == null -> Unit
        !content.section.accessible -> NoAccessState(content.section, actions, Modifier.fillMaxSize())
        !content.hasAnything -> EmptySectionState(content.section, actions, Modifier.fillMaxSize())
        else -> MediumSectionGrid(content, ready.isScanning, actions)
    }
}

@Composable
private fun MediumSectionGrid(content: SectionContent, scanning: Boolean, actions: LibraryActions) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val section = content.section
    LazyVerticalGrid(
        columns = EqualColumns(4),
        modifier = Modifier.fillMaxSize(),
        // .main in 02a: 24 top, 16 start, 32 end; grid gap 32 vertical / 20 horizontal.
        // Row gaps live on the tiles (see ItemTile), so the head is not pushed away from the grid.
        contentPadding = PaddingValues(start = Spacing.space4, top = Spacing.space6, end = Spacing.space8, bottom = bottom),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space5),
    ) {
        fullSpan("top") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Overline(stringResource(R.string.library_section_overline))
                    Text(
                        section.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RescanButton(scanning = scanning, onClick = actions.onRescanAll)
                SortMenu(current = section.seriesSort, onSelect = actions.onSetSort) { open ->
                    MutedIconButton(R.drawable.ic_sort, stringResource(R.string.library_sort), open)
                }
            }
        }
        val continueReading = content.continueReading.take(2)
        if (continueReading.isNotEmpty()) {
            fullSpan("continue") {
                Column(Modifier.padding(top = Spacing.space8)) {
                    Overline(stringResource(R.string.library_continue_reading))
                    Row(
                        modifier = Modifier.padding(top = Spacing.space4),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.space6),
                    ) {
                        continueReading.forEachIndexed { index, entry ->
                            ContinueHero(
                                entry = entry,
                                coverWidth = 120.dp,
                                tonal = index > 0,
                                onOpenSeries = actions.onOpenSeries,
                                onOpenChapter = actions.onOpenChapter,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (continueReading.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        if (content.items.isNotEmpty()) {
            fullSpan("head") {
                Row(
                    // 40 dp above the head in 02a; 40 dp row with the overline centered leaves 12 dp under it.
                    modifier = Modifier.padding(top = Spacing.space8 + Spacing.space2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SeriesOverline(
                        pluralStringResource(R.plurals.library_series_count_overline, content.items.size, content.items.size),
                        actions,
                        Modifier.weight(1f),
                    )
                    SortMenu(current = section.seriesSort, onSelect = actions.onSetSort) { open ->
                        LabelAction(sortLabel(section.seriesSort), open, onClickLabel = stringResource(R.string.library_sort))
                    }
                }
            }
            items(content.items, key = { it.folderId }) { item ->
                ItemTile(item, actions, Modifier.padding(bottom = Spacing.space8))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Expanded (02b): series list | detail
// ---------------------------------------------------------------------------------------------

@Composable
private fun ExpandedLibrary(
    state: LibraryUiState,
    actions: LibraryActions,
    seriesPane: @Composable (Long) -> Unit,
) {
    val ready = state as? LibraryUiState.Ready
    val content = ready?.content
    when {
        state is LibraryUiState.NoSections -> NoFoldersState(actions, Modifier.fillMaxSize())
        ready == null || content == null -> Unit
        !content.section.accessible -> NoAccessState(content.section, actions, Modifier.fillMaxSize())
        !content.hasAnything -> EmptySectionState(content.section, actions, Modifier.fillMaxSize())
        else -> Row(Modifier.fillMaxSize()) {
            SeriesListPane(content, ready.isScanning, ready.selectedSeriesId, actions, Modifier.width(400.dp).fillMaxHeight())
            PaneDivider()
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val selected = ready.selectedSeriesId
                if (selected != null) {
                    seriesPane(selected)
                } else {
                    Text(
                        stringResource(R.string.series_select_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesListPane(
    content: SectionContent,
    scanning: Boolean,
    selectedSeriesId: Long?,
    actions: LibraryActions,
    modifier: Modifier,
) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val section = content.section
    LazyColumn(modifier, contentPadding = PaddingValues(top = Spacing.space4, bottom = bottom + Spacing.space4)) {
        item(key = "top") {
            Row(
                modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space2, bottom = Spacing.space3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    section.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                RescanButton(scanning = scanning, onClick = actions.onRescanAll)
                SortMenu(current = section.seriesSort, onSelect = actions.onSetSort) { open ->
                    MutedIconButton(R.drawable.ic_sort, stringResource(R.string.library_sort), open)
                }
            }
        }
        if (content.continueReading.isNotEmpty()) {
            item(key = "continue") {
                Overline(
                    stringResource(R.string.library_continue_reading),
                    Modifier.padding(horizontal = Spacing.space4, vertical = Spacing.space2),
                )
            }
            items(content.continueReading, key = { "c" + it.series.folderId }) { entry ->
                ListRow(
                    coverSeriesId = entry.series.folderId,
                    title = entry.series.name,
                    subtitle = { ListRowSubtitle(resumePositionText(entry.resume)) },
                    fraction = entry.series.fraction,
                    done = false,
                    selected = entry.series.folderId == selectedSeriesId,
                    chevron = false,
                    onClick = { actions.onSelectSeries(entry.series.folderId) },
                )
            }
        }
        item(key = "all") {
            SeriesOverline(
                stringResource(R.string.library_all_count, content.items.size),
                actions,
                Modifier.padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space5, bottom = Spacing.space2),
            )
        }
        items(content.items, key = { "i" + it.folderId }) { item ->
            when (item) {
                is LibraryItem.Series -> ListRow(
                    coverSeriesId = item.folderId,
                    title = item.name,
                    subtitle = { SeriesListSubtitle(item) },
                    fraction = item.summary.fraction,
                    done = item.isCompleted,
                    selected = item.folderId == selectedSeriesId,
                    chevron = false,
                    onClick = { actions.onSelectSeries(item.folderId) },
                )
                is LibraryItem.Group -> ListRow(
                    coverSeriesId = item.coverSeriesId,
                    title = item.name,
                    subtitle = { ListRowSubtitle(groupTileSubtitle(item.summary)) },
                    fraction = item.summary.fraction,
                    done = item.isCompleted,
                    selected = false,
                    chevron = true,
                    onClick = { actions.onOpenGroup(item.folderId) },
                )
            }
        }
    }
}

/** Row of the series list pane (`.sr` in 02b). */
@Composable
private fun ListRow(
    coverSeriesId: Long?,
    title: String,
    subtitle: @Composable () -> Unit,
    fraction: Float,
    done: Boolean,
    selected: Boolean,
    chevron: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(horizontal = Spacing.space2)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background)
            .selectable(selected = selected, onClick = onClick)
            .padding(horizontal = Spacing.space4, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesCover(coverSeriesId, Modifier.width(44.dp), shape = SmallCoverShape)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle()
            ProgressLine(fraction, Modifier.padding(top = Spacing.space2), done = done)
        }
        if (chevron) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = TankoTheme.colors.onSurfaceFaint,
            )
        }
    }
}

@Composable
private fun ListRowSubtitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** "16 capítulos", "24 capítulos · novo", "11 de 20", "Concluído" (02b). */
@Composable
private fun SeriesListSubtitle(item: LibraryItem.Series) {
    val summary = item.summary
    val base = when (summary.status) {
        SeriesStatus.NOT_STARTED -> unitCountText(summary.unit, summary.chapterCount)
        SeriesStatus.READING -> stringResource(R.string.library_read_of, summary.readCount, summary.chapterCount)
        SeriesStatus.COMPLETED -> stringResource(R.string.library_completed)
    }
    val newLabel = stringResource(R.string.library_new_inline)
    val separator = stringResource(R.string.library_separator)
    val accent = MaterialTheme.colorScheme.tertiary
    Text(
        text = buildAnnotatedString {
            append(base)
            if (summary.isNew) {
                append(separator)
                withStyle(SpanStyle(color = accent)) { append(newLabel) }
            }
        },
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// ---------------------------------------------------------------------------------------------
// Empty / error states (09a)
// ---------------------------------------------------------------------------------------------

@Composable
private fun EmptySectionState(section: LibrarySection, actions: LibraryActions, modifier: Modifier) {
    LibraryMessageState(
        illustration = { EmptyShelf() },
        title = stringResource(R.string.library_empty_title),
        body = boldName(stringResource(R.string.library_empty_body, section.name), section.name),
        onPrimary = actions.onOpenLibraryFolders,
        onSecondary = { actions.onRescanSection(section.rootId) },
        modifier = modifier,
    )
}

@Composable
private fun NoAccessState(section: LibrarySection, actions: LibraryActions, modifier: Modifier) {
    LibraryMessageState(
        illustration = { ErrorIcon(R.drawable.ic_folder_off) },
        title = stringResource(R.string.library_no_access_title, section.name),
        body = buildAnnotatedString { append(stringResource(R.string.library_no_access_body)) },
        onPrimary = actions.onOpenLibraryFolders,
        onSecondary = { actions.onRescanSection(section.rootId) },
        modifier = modifier,
    )
}

@Composable
private fun NoFoldersState(actions: LibraryActions, modifier: Modifier) {
    LibraryMessageState(
        illustration = { EmptyShelf() },
        title = stringResource(R.string.library_no_folders_title),
        body = buildAnnotatedString { append(stringResource(R.string.library_no_folders_body)) },
        onPrimary = actions.onOpenLibraryFolders,
        onSecondary = null,
        modifier = modifier,
    )
}

/** Bold (500, onSurface) folder name inside a message, as in 09a. */
@Composable
private fun boldName(text: String, name: String) = buildAnnotatedString {
    val start = text.indexOf(name)
    if (start < 0) {
        append(text)
    } else {
        append(text.substring(0, start))
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)) { append(name) }
        append(text.substring(start + name.length))
    }
}
