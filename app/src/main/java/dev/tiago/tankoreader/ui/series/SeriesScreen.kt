package dev.tiago.tankoreader.ui.series

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.Chapter
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.domain.progress.SeriesProgress
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.library.DetailAppBar
import dev.tiago.tankoreader.ui.library.DetailFrame
import dev.tiago.tankoreader.ui.library.DirectionChip
import dev.tiago.tankoreader.ui.library.FitChip
import dev.tiago.tankoreader.ui.library.InfoChip
import dev.tiago.tankoreader.ui.library.LabelAction
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.LibraryMessageState
import dev.tiago.tankoreader.ui.library.ErrorIcon
import dev.tiago.tankoreader.ui.library.LocalCoverLoader
import dev.tiago.tankoreader.ui.library.MutedIconButton
import dev.tiago.tankoreader.ui.library.PillButton
import dev.tiago.tankoreader.ui.library.ProgressLine
import dev.tiago.tankoreader.ui.library.SeriesCover
import dev.tiago.tankoreader.ui.library.formatCount
import dev.tiago.tankoreader.ui.library.libraryLayout
import dev.tiago.tankoreader.ui.library.unitCountText
import dev.tiago.tankoreader.ui.readingsettings.ReadingSettingsSheet
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme
import androidx.compose.ui.text.buildAnnotatedString

/**
 * Series screen. Compact = mockup 03; medium/expanded = the detail layout of 02b, with the rail
 * when [onOpenSection] and [onOpenSettings] are given (see [DetailFrame]).
 */
@Composable
fun SeriesScreen(
    folderId: Long,
    onOpenChapter: (documentId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSection: ((rootId: Long) -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: SeriesViewModel = hiltViewModel(),
) {
    // folderId also reaches the ViewModel through SavedStateHandle; show() keeps both in step.
    LaunchedEffect(folderId) { viewModel.show(folderId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    CompositionLocalProvider(LocalCoverLoader provides viewModel.coverLoader) {
        SeriesContent(
            state = state,
            layout = libraryLayout(),
            sections = sections,
            onOpenChapter = onOpenChapter,
            onBack = onBack,
            onToggleOrder = viewModel::toggleChapterOrder,
            onOpenReadingSettings = { sheetOpen = true },
            onOpenSection = onOpenSection,
            onOpenSettings = onOpenSettings,
            modifier = modifier,
        )
    }
    if (sheetOpen) ReadingSettingsSheet(seriesFolderId = folderId, onDismiss = { sheetOpen = false })
}

/** Stateless series screen. */
@Composable
fun SeriesContent(
    state: SeriesUiState,
    layout: LibraryLayout,
    sections: List<LibrarySection>,
    onOpenChapter: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleOrder: () -> Unit,
    onOpenReadingSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSection: ((Long) -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    val ready = state as? SeriesUiState.Ready
    val compact = layout == LibraryLayout.COMPACT
    DetailFrame(
        sections = sections,
        sectionRootId = ready?.detail?.rootId,
        onOpenSection = onOpenSection.takeUnless { compact },
        onOpenSettings = onOpenSettings.takeUnless { compact },
        modifier = modifier,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + if (compact) WindowInsetsSides.Horizontal else WindowInsetsSides.End,
                    ),
                ),
        ) {
            DetailAppBar(
                onBack = onBack,
                // 03: the section name next to back; the wide layout shows it as an overline in the hero.
                title = ready?.detail?.sectionName?.takeIf { compact },
                actions = {
                    if (ready != null && compact) {
                        MutedIconButton(R.drawable.ic_tune, stringResource(R.string.series_reading_settings), onOpenReadingSettings)
                    }
                },
            )
            Box(Modifier.weight(1f)) {
                SeriesBody(
                    state = state,
                    wide = !compact,
                    onOpenChapter = onOpenChapter,
                    onToggleOrder = onToggleOrder,
                    onOpenReadingSettings = onOpenReadingSettings,
                    onBack = onBack,
                )
            }
        }
    }
}

/**
 * Detail pane of the expanded library (02b): own [SeriesViewModel], shows [seriesId].
 * The library provides the cover loader.
 */
@Composable
fun SeriesDetailPaneRoute(seriesId: Long, onOpenChapter: (Long) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SeriesViewModel = hiltViewModel(key = "library_series_pane")
    LaunchedEffect(seriesId) { viewModel.show(seriesId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var sheetFor by rememberSaveable { mutableStateOf<Long?>(null) }
    SeriesBody(
        state = state,
        wide = true,
        onOpenChapter = onOpenChapter,
        onToggleOrder = viewModel::toggleChapterOrder,
        onOpenReadingSettings = { sheetFor = seriesId },
        onBack = null,
        modifier = modifier,
    )
    sheetFor?.let { id -> ReadingSettingsSheet(seriesFolderId = id, onDismiss = { sheetFor = null }) }
}

/** Hero + chapter list; [wide] = 02b detail layout, else 03. */
@Composable
fun SeriesBody(
    state: SeriesUiState,
    wide: Boolean,
    onOpenChapter: (Long) -> Unit,
    onToggleOrder: () -> Unit,
    onOpenReadingSettings: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    when (state) {
        SeriesUiState.Loading -> Box(modifier.fillMaxSize())
        SeriesUiState.NotFound -> LibraryMessageState(
            illustration = { ErrorIcon(R.drawable.ic_folder_off) },
            title = stringResource(R.string.series_not_found_title),
            body = buildAnnotatedString { append(stringResource(R.string.series_not_found_body)) },
            onPrimary = onBack,
            onSecondary = null,
            primaryText = stringResource(R.string.action_back),
            primaryIcon = null,
            modifier = modifier.fillMaxSize(),
        )
        is SeriesUiState.Ready -> BoxWithConstraints(modifier.fillMaxSize()) {
            val columns = if (wide && maxWidth >= 600.dp) 2 else 1
            ReadySeries(state, wide, columns, onOpenChapter, onToggleOrder, onOpenReadingSettings)
        }
    }
}

@Composable
private fun ReadySeries(
    state: SeriesUiState.Ready,
    wide: Boolean,
    columns: Int,
    onOpenChapter: (Long) -> Unit,
    onToggleOrder: () -> Unit,
    onOpenReadingSettings: () -> Unit,
) {
    val detail = state.detail
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        // 02b: chapter columns with 24 dp side padding and a 24 dp gap.
        contentPadding = PaddingValues(
            start = if (wide) Spacing.space6 else 0.dp,
            end = if (wide) Spacing.space6 else 0.dp,
            bottom = bottom + Spacing.space6,
        ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space6),
    ) {
        item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
            if (wide) {
                WideHero(state, onOpenChapter, onOpenReadingSettings, Modifier.padding(horizontal = Spacing.space2))
            } else {
                CompactHero(state, onOpenChapter)
            }
        }
        item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.padding(
                    start = if (wide) Spacing.space2 else Spacing.space4,
                    end = if (wide) Spacing.space2 else Spacing.space2,
                    top = if (wide) Spacing.space8 else Spacing.space6,
                    bottom = Spacing.space2,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Overline(
                    if (wide) {
                        unitCountText(detail.summary.unit, detail.chapters.size)
                    } else {
                        stringResource(
                            if (detail.summary.unit == ChapterUnit.VOLUME) R.string.series_volumes_overline else R.string.series_chapters_overline,
                        )
                    },
                    Modifier.weight(1f),
                )
                val ascending = state.chapterOrder == ChapterOrder.ASCENDING
                LabelAction(
                    text = stringResource(if (ascending) R.string.series_order_ascending else R.string.series_order_descending),
                    icon = if (ascending) R.drawable.ic_arrow_downward else R.drawable.ic_arrow_upward,
                    onClick = onToggleOrder,
                )
            }
        }
        items(state.orderedChapters, key = { it.documentId }) { chapter ->
            ChapterRow(chapter, onClick = { onOpenChapter(chapter.documentId) })
        }
    }
}

/** Compact hero (03): cover 128 + name, counts, chips; then stats, bar and "Continuar". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactHero(state: SeriesUiState.Ready, onOpenChapter: (Long) -> Unit) {
    val detail = state.detail
    val summary = detail.summary
    Column {
        Row(
            modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space5),
            verticalAlignment = Alignment.Bottom,
        ) {
            SeriesCover(summary.folderId, Modifier.width(128.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    summary.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    countsLine(detail),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                SettingsChips(state, long = false, Modifier.padding(top = Spacing.space3))
            }
        }
        Row(
            modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space5, bottom = 6.dp),
        ) {
            Text(
                pluralStringResource(R.plurals.series_read_count, summary.chapterCount, summary.readCount, summary.chapterCount),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.series_percent, SeriesProgress.percent(summary.fraction, summary.status)),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                color = TankoTheme.colors.onSurfaceFaint,
            )
        }
        ProgressLine(
            fraction = summary.fraction,
            thick = true,
            done = summary.status == SeriesStatus.COMPLETED,
            modifier = Modifier.padding(horizontal = Spacing.space4),
        )
        ContinueButton(
            detail = detail,
            onOpenChapter = onOpenChapter,
            modifier = Modifier
                .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space5)
                .fillMaxWidth(),
        )
    }
}

/**
 * Wide hero (02b detail): cover 150 + overline, displaySmall name, chips, bar, actions. As tall as
 * the cover; grows when the text needs more (large system font, two-line name).
 */
@Composable
private fun WideHero(
    state: SeriesUiState.Ready,
    onOpenChapter: (Long) -> Unit,
    onOpenReadingSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = state.detail
    val summary = detail.summary
    Row(
        modifier = modifier.padding(top = Spacing.space6),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space6),
    ) {
        SeriesCover(summary.folderId, Modifier.width(150.dp))
        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 225.dp),
        ) {
            Overline(detail.sectionName)
            Text(
                summary.name,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.space1),
            )
            SettingsChips(state, long = true, Modifier.padding(top = Spacing.space3))
            ProgressLine(
                fraction = summary.fraction,
                thick = true,
                done = summary.status == SeriesStatus.COMPLETED,
                modifier = Modifier
                    .padding(top = Spacing.space5)
                    .widthIn(max = 360.dp),
            )
            val remaining = summary.chapterCount - summary.readCount
            Text(
                pluralStringResource(R.plurals.series_read_count, summary.chapterCount, summary.readCount, summary.chapterCount) +
                    stringResource(R.string.library_separator) + pluralStringResource(R.plurals.series_remaining_count, remaining, remaining),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.padding(top = Spacing.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
            ) {
                ContinueButton(detail, onOpenChapter, Modifier.weight(1f, fill = false))
                MutedIconButton(R.drawable.ic_tune, stringResource(R.string.series_reading_settings), onOpenReadingSettings)
            }
        }
    }
}

/** "52 capítulos · 1.986 páginas" (pages only when every page count is known). */
@Composable
private fun countsLine(detail: SeriesDetail): String {
    val count = unitCountText(detail.summary.unit, detail.chapters.size)
    val total = detail.totalPages ?: return count
    return count + stringResource(R.string.library_separator) +
        pluralStringResource(R.plurals.library_pages, total, formatCount(total))
}

/** Direction + fit chips (+ "Rolagem vertical" in webtoon mode), from the reading settings (#15). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsChips(state: SeriesUiState.Ready, long: Boolean, modifier: Modifier = Modifier) {
    val settings = state.settings?.effective ?: return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (long) Spacing.space2 else 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DirectionChip(settings.direction, long = long)
        if (settings.mode == ReadingMode.VERTICAL) {
            InfoChip(stringResource(R.string.chip_mode_vertical), R.drawable.ic_view_day)
        } else {
            FitChip(settings.fit)
        }
    }
}

/** "Continuar · Cap 47, pág. 12" / "Começar · Cap 01"; nothing when the series is all read (decision 2). */
@Composable
private fun ContinueButton(detail: SeriesDetail, onOpenChapter: (Long) -> Unit, modifier: Modifier = Modifier) {
    val resume = detail.summary.resume ?: return
    val text = if (detail.summary.status == SeriesStatus.NOT_STARTED) {
        stringResource(R.string.series_start_at, resume.chapterTitle)
    } else {
        stringResource(R.string.series_continue_at, resume.chapterTitle, resume.page + 1)
    }
    PillButton(
        text = text,
        icon = R.drawable.ic_play_arrow_fill,
        onClick = { onOpenChapter(resume.documentId) },
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------------------------
// Chapter rows (design-tokens.md §6 "Linha de capítulo")
// ---------------------------------------------------------------------------------------------

private val ChapterTitleStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    )

/**
 * Read = check + everything faint; unread = 10 dp ring; reading = accent ring on a raised row.
 * 60 dp (64 dp while reading); grows with the system font instead of cutting the text.
 */
@Composable
fun ChapterRow(chapter: Chapter, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val faint = TankoTheme.colors.onSurfaceFaint
    when (val chapterState = chapter.state) {
        is ChapterState.Reading -> Row(
            modifier = modifier
                .padding(horizontal = Spacing.space2, vertical = Spacing.space1)
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.space2, vertical = Spacing.space2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                val fraction = if (chapterState.pageCount <= 0) 0f else (chapterState.page + 1f) / chapterState.pageCount
                ProgressRing(fraction)
            }
            ChapterTexts(
                title = chapter.title,
                subtitle = stringResource(R.string.series_chapter_reading, chapterState.page + 1, chapterState.pageCount),
                titleColor = MaterialTheme.colorScheme.onSurface,
                subtitleColor = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_play_arrow_fill),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        else -> Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.space4, vertical = Spacing.space2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val read = chapterState is ChapterState.Read
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (read) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = faint, modifier = Modifier.size(18.dp))
                } else {
                    Box(
                        Modifier
                            .size(10.dp)
                            .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                    )
                }
            }
            ChapterTexts(
                title = chapter.title,
                subtitle = stringResource(if (read) R.string.series_chapter_read else R.string.series_chapter_unread),
                titleColor = if (read) faint else MaterialTheme.colorScheme.onSurface,
                subtitleColor = if (read) faint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            chapter.pageCount?.let { pages ->
                Text(
                    stringResource(R.string.series_chapter_pages, pages),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                    color = faint,
                )
            }
        }
    }
}

@Composable
private fun ChapterTexts(
    title: String,
    subtitle: String,
    titleColor: androidx.compose.ui.graphics.Color,
    subtitleColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    // One line as in the mockups; larger fonts fit less in a column, so there the text may wrap.
    val lines = if (LocalDensity.current.fontScale > 1f) 2 else 1
    Column(modifier) {
        Text(title, style = ChapterTitleStyle, color = titleColor, maxLines = lines, overflow = TextOverflow.Ellipsis)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
            color = subtitleColor,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** 18 dp progress ring, ~3 dp stroke: accent over the progress track. */
@Composable
fun ProgressRing(fraction: Float, modifier: Modifier = Modifier) {
    val track = TankoTheme.colors.progressTrack
    val accent = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.size(18.dp)) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(track, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
        drawArc(
            accent,
            startAngle = -90f,
            sweepAngle = 360f * fraction.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke),
        )
    }
}
