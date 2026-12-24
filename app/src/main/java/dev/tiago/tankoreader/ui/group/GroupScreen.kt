package dev.tiago.tankoreader.ui.group

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.ui.components.Overline
import dev.tiago.tankoreader.ui.library.DetailAppBar
import dev.tiago.tankoreader.ui.library.DetailFrame
import dev.tiago.tankoreader.ui.library.DirectionChip
import dev.tiago.tankoreader.ui.library.ErrorIcon
import dev.tiago.tankoreader.ui.library.LabelAction
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.LibraryMessageState
import dev.tiago.tankoreader.ui.library.LocalCoverLoader
import dev.tiago.tankoreader.ui.library.ProgressLine
import dev.tiago.tankoreader.ui.library.SeriesCover
import dev.tiago.tankoreader.ui.library.SmallCoverShape
import dev.tiago.tankoreader.ui.library.coverSeriesId
import dev.tiago.tankoreader.ui.library.fraction
import dev.tiago.tankoreader.ui.library.isCompleted
import dev.tiago.tankoreader.ui.library.libraryLayout
import dev.tiago.tankoreader.ui.library.unitCountText
import dev.tiago.tankoreader.ui.series.ChapterOrder
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTheme

/** Group (04): a folder with subfolders; each subfolder is an arc (series) or another group. */
@Composable
fun GroupScreen(
    folderId: Long,
    /** A group can contain other groups (any depth, AGENTS.md §4.5). */
    onOpenGroup: (folderId: Long) -> Unit,
    onOpenSeries: (folderId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSection: ((rootId: Long) -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: GroupViewModel = hiltViewModel(),
) {
    LaunchedEffect(folderId) { viewModel.show(folderId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalCoverLoader provides viewModel.coverLoader) {
        GroupContent(
            state = state,
            layout = libraryLayout(),
            sections = sections,
            onOpenGroup = onOpenGroup,
            onOpenSeries = onOpenSeries,
            onBack = onBack,
            onToggleOrder = viewModel::toggleChildOrder,
            onOpenSection = onOpenSection,
            onOpenSettings = onOpenSettings,
            modifier = modifier,
        )
    }
}

/** Stateless group screen. */
@Composable
fun GroupContent(
    state: GroupUiState,
    layout: LibraryLayout,
    sections: List<LibrarySection>,
    onOpenGroup: (Long) -> Unit,
    onOpenSeries: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleOrder: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSection: ((Long) -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    val ready = state as? GroupUiState.Ready
    val compact = layout == LibraryLayout.COMPACT
    DetailFrame(
        sections = sections,
        sectionName = ready?.detail?.sectionName,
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
            DetailAppBar(onBack = onBack)
            Box(Modifier.weight(1f)) {
                when (state) {
                    GroupUiState.Loading -> Unit
                    GroupUiState.NotFound -> LibraryMessageState(
                        illustration = { ErrorIcon(R.drawable.ic_folder_off) },
                        title = stringResource(R.string.group_not_found_title),
                        body = buildAnnotatedString { append(stringResource(R.string.group_not_found_body)) },
                        onPrimary = onBack,
                        onSecondary = null,
                        primaryText = stringResource(R.string.action_back),
                        primaryIcon = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                    is GroupUiState.Ready -> GroupBody(
                        state = state,
                        onOpenGroup = onOpenGroup,
                        onOpenSeries = onOpenSeries,
                        onToggleOrder = onToggleOrder,
                        // Wide windows: keep the 04 list readable instead of stretching it.
                        modifier = if (compact) Modifier else Modifier.widthIn(max = 720.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupBody(
    state: GroupUiState.Ready,
    onOpenGroup: (Long) -> Unit,
    onOpenSeries: (Long) -> Unit,
    onToggleOrder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = state.detail
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val looseSeriesName = stringResource(R.string.scanner_loose_series)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottom)) {
        item(key = "crumbs") { Breadcrumbs(detail) }
        item(key = "stack") { GroupHeader(detail) }
        item(key = "head") {
            Row(
                modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space2, top = Spacing.space8, bottom = Spacing.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Overline(stringResource(R.string.group_arcs_overline), Modifier.weight(1f))
                val ascending = state.childOrder == ChapterOrder.ASCENDING
                LabelAction(
                    text = stringResource(R.string.group_order_name),
                    icon = if (ascending) R.drawable.ic_arrow_downward else R.drawable.ic_arrow_upward,
                    onClick = onToggleOrder,
                )
            }
        }
        items(state.orderedChildren(looseSeriesName), key = { it.folderId }) { child ->
            ArcRow(child) {
                when (child) {
                    is LibraryItem.Series -> onOpenSeries(child.folderId)
                    is LibraryItem.Group -> onOpenGroup(child.folderId)
                }
            }
        }
        item(key = "footer") {
            Row(
                modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space6, bottom = Spacing.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space1),
            ) {
                Icon(
                    painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = TankoTheme.colors.onSurfaceFaint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    stringResource(R.string.group_folder_hint, detail.breadcrumbs.joinToString("/") { it.name }),
                    style = MaterialTheme.typography.bodySmall,
                    color = TankoTheme.colors.onSurfaceFaint,
                )
            }
        }
    }
}

/** "HQ › Capitã Aurora": labelMedium muted, the group itself in onSurface. */
@Composable
private fun Breadcrumbs(detail: GroupDetail) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space1),
    ) {
        detail.breadcrumbs.forEachIndexed { index, crumb ->
            if (index > 0) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = TankoTheme.colors.onSurfaceFaint,
                    modifier = Modifier.size(16.dp),
                )
            }
            val last = index == detail.breadcrumbs.lastIndex
            Text(
                crumb.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Stacked covers (first child in front) + name, counts and the section direction chip (04 `.stack`). */
@Composable
private fun GroupHeader(detail: GroupDetail) {
    val summary = detail.summary
    val ids = summary.coverSeriesIds.take(3)
    Box(
        Modifier
            .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space6)
            .fillMaxWidth()
            .height(180.dp),
    ) {
        // Back to front: third, second, first.
        if (ids.size > 2) StackCover(ids[2], x = 0, y = 12, rotation = -6f, alpha = 0.55f)
        if (ids.size > 1) StackCover(ids[1], x = 40, y = 12, rotation = -2f, alpha = 0.8f)
        StackCover(ids.firstOrNull(), x = 80, y = 4, rotation = 0f, alpha = 1f)
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 208.dp),
        ) {
            Text(
                summary.name,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(R.plurals.library_arcs, summary.childCount, summary.childCount) +
                    stringResource(R.string.library_separator) + unitCountText(summary.unit, summary.documentCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.space1),
            )
            DirectionChip(detail.direction, long = false, modifier = Modifier.padding(top = Spacing.space3))
        }
    }
}

@Composable
private fun StackCover(seriesId: Long?, x: Int, y: Int, rotation: Float, alpha: Float) {
    SeriesCover(
        seriesId,
        Modifier
            .offset(x = x.dp, y = y.dp)
            .width(104.dp)
            .rotate(rotation)
            .alpha(alpha),
    )
}

/** Arc row (04 `.arc`): cover 64, name, state line, progress, chevron. */
@Composable
private fun ArcRow(item: LibraryItem, onClick: () -> Unit) {
    val completed = item.isCompleted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeriesCover(item.coverSeriesId, Modifier.width(64.dp), shape = SmallCoverShape)
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
                color = if (completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ArcStateLine(item, Modifier.padding(top = 2.dp))
            ProgressLine(item.fraction, Modifier.padding(top = Spacing.space3), done = completed)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = TankoTheme.colors.onSurfaceFaint)
    }
}

/** "6 volumes · concluído", "Lendo vol 4 · pág. 17" (accent), "5 volumes · não iniciado". */
@Composable
private fun ArcStateLine(item: LibraryItem, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodySmall
    when (item) {
        is LibraryItem.Series -> {
            val summary = item.summary
            val count = unitCountText(summary.unit, summary.chapterCount)
            val resume = summary.resume
            when {
                summary.status == SeriesStatus.COMPLETED -> Text(
                    stringResource(R.string.group_arc_done, count),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = modifier,
                )
                summary.status == SeriesStatus.READING && resume != null -> Text(
                    stringResource(R.string.group_arc_reading, resume.chapterTitle, resume.page + 1),
                    style = style,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = modifier,
                )
                else -> Text(
                    stringResource(R.string.group_arc_not_started, count),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = modifier,
                )
            }
        }
        is LibraryItem.Group -> Text(
            pluralStringResource(R.plurals.library_arcs, item.summary.childCount, item.summary.childCount) +
                stringResource(R.string.library_separator) + unitCountText(item.summary.unit, item.summary.documentCount),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}
