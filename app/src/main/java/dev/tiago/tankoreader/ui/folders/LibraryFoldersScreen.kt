package dev.tiago.tankoreader.ui.folders

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.MutedIconButton
import dev.tiago.tankoreader.ui.library.libraryLayout
import dev.tiago.tankoreader.ui.theme.Spacing

/** Layout variants of the folder list. */
enum class FoldersStyle {
    /** 12a: own screen on the phone, title in the app bar. */
    COMPACT,

    /** 13a: own screen next to the rail, back + headline. */
    MEDIUM,

    /** 13b: Settings detail pane on expanded windows (embedded by #15). */
    PANE,
}

/** Callbacks of the folder list. */
class FoldersActions(
    val onAddFolder: () -> Unit = {},
    val onRemove: (rootId: Long) -> Unit = {},
    val onToggleDirection: (LibraryRootFolder) -> Unit = {},
    val onMove: (rootId: Long, toIndex: Int) -> Unit = { _, _ -> },
)

/** Compact and medium: own screen with back (12a, 13a). Owner: #13. */
@Composable
fun LibraryFoldersScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSection: (rootId: Long) -> Unit,
    modifier: Modifier = Modifier,
    sections: List<LibrarySection>? = null,
    viewModel: LibraryFoldersViewModel = hiltViewModel(),
) {
    val railSections by viewModel.sections.collectAsStateWithLifecycle()
    val compact = libraryLayout() == LibraryLayout.COMPACT
    // Wide windows: rail with "Ajustes" active (mockup 13a).
    RailLayout(
        selected = RailDestination.SETTINGS,
        onOpenSettings = onOpenSettings,
        sections = sections ?: railSections,
        onOpenSection = onOpenSection,
        modifier = modifier,
    ) {
        LibraryFoldersRoute(
            style = if (compact) FoldersStyle.COMPACT else FoldersStyle.MEDIUM,
            onBack = onBack,
            viewModel = viewModel,
        )
    }
}

/**
 * Contract (Phase 4): the folder list itself — add, remove with confirmation, reorder by drag,
 * direction chip per folder. Stateful (own [LibraryFoldersViewModel]) so it can be embedded as is
 * by Settings in the expanded detail pane, next to the settings list (mockup 13b, #15).
 * With [showTitle] it draws the "Pastas da biblioteca" headline of 13b. It scrolls by itself.
 *
 * Owner: #13. The signature is shared; keep it, or agree a change with #15.
 */
@Composable
fun LibraryFoldersPane(modifier: Modifier = Modifier, showTitle: Boolean = true) {
    LibraryFoldersRoute(style = FoldersStyle.PANE, onBack = null, modifier = modifier, showTitle = showTitle)
}

@Composable
private fun LibraryFoldersRoute(
    style: FoldersStyle,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    viewModel: LibraryFoldersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.addRoot(uri)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    FoldersMessages(state, snackbarHostState, onSwitchDirection = viewModel::switchDirection, onShown = viewModel::onMessageShown)
    LibraryFoldersContent(
        state = state,
        style = style,
        actions = FoldersActions(
            onAddFolder = { picker.launch(null) },
            onRemove = viewModel::removeRoot,
            onToggleDirection = viewModel::toggleDirection,
            onMove = viewModel::moveRoot,
        ),
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        showTitle = showTitle,
        modifier = modifier,
    )
}

/** Snackbars after adding a folder: "Webtoon adicionada · esquerda → direita" + "Trocar direção" (13a). */
@Composable
fun FoldersMessages(
    state: LibraryFoldersUiState,
    snackbarHostState: SnackbarHostState,
    onSwitchDirection: (rootId: Long) -> Unit,
    onShown: () -> Unit,
) {
    val added = state.justAddedRootId?.let { id -> state.roots.firstOrNull { it.rootId == id } }
    val already = state.alreadyAddedRootId?.let { id -> state.roots.firstOrNull { it.rootId == id } }
    val addedText = added?.let { stringResource(R.string.folders_added, it.name) }
    val switchLabel = stringResource(R.string.folders_switch_direction)
    val alreadyText = already?.let { stringResource(R.string.folders_already_added, it.name) }
    val failedText = if (state.addFailed) stringResource(R.string.folders_add_failed) else null
    LaunchedEffect(addedText, alreadyText, failedText) {
        when {
            added != null && addedText != null -> {
                val result = snackbarHostState.showSnackbar(addedText, actionLabel = switchLabel, duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) onSwitchDirection(added.rootId)
                onShown()
            }
            alreadyText != null -> {
                snackbarHostState.showSnackbar(alreadyText)
                onShown()
            }
            failedText != null -> {
                snackbarHostState.showSnackbar(failedText)
                onShown()
            }
        }
    }
}

/** Stateless "Pastas da biblioteca". */
@Composable
fun LibraryFoldersContent(
    state: LibraryFoldersUiState,
    style: FoldersStyle,
    actions: FoldersActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: (() -> Unit)? = null,
    showTitle: Boolean = true,
    dragState: FolderDragState = rememberFolderDragState(),
) {
    var removing by rememberSaveable { mutableStateOf<Long?>(null) }
    val compact = style == FoldersStyle.COMPACT
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(
                if (style == FoldersStyle.PANE) {
                    Modifier
                } else {
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + if (compact) WindowInsetsSides.Horizontal else WindowInsetsSides.End,
                        ),
                    )
                },
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            if (compact) {
                // 12a app bar: back + title in titleLarge.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = Spacing.space1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) BackButton(onBack)
                    Text(
                        stringResource(R.string.folders_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = Spacing.space1),
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(
                        start = if (compact) 0.dp else if (style == FoldersStyle.PANE) Spacing.space8 else Spacing.space4,
                        end = if (compact) 0.dp else Spacing.space8,
                        top = if (compact) 0.dp else Spacing.space6,
                        bottom = 96.dp,
                    ),
            ) {
                if (!compact) WideHeader(style, showTitle, onBack)
                val maxWidth = if (style == FoldersStyle.PANE) 680.dp else 640.dp
                Text(
                    stringResource(if (compact) R.string.folders_lead else R.string.folders_lead_wide),
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (compact) {
                        Modifier.padding(start = Spacing.space6, end = Spacing.space6, bottom = Spacing.space5)
                    } else {
                        Modifier
                            .widthIn(max = 520.dp)
                            .padding(top = Spacing.space2, bottom = Spacing.space6)
                    },
                )
                Column(
                    modifier = Modifier
                        .then(if (compact) Modifier.padding(horizontal = Spacing.space4) else Modifier.widthIn(max = maxWidth))
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                ) {
                    if (!state.loading) {
                        ReorderableFolderList(
                            roots = state.roots,
                            dragState = dragState,
                            isScanning = state::isScanning,
                            onMove = actions.onMove,
                            onToggleDirection = actions.onToggleDirection,
                            onRemove = { removing = it.rootId },
                            roomy = style == FoldersStyle.MEDIUM,
                        )
                        AddFolderButton(onClick = actions.onAddFolder)
                    }
                }
                val dragHint = dragHintText(state.roots, dragState)
                if (dragHint != null) {
                    DragHintBar(
                        dragHint,
                        Modifier
                            .then(if (compact) Modifier.padding(horizontal = Spacing.space4) else Modifier.widthIn(max = maxWidth))
                            .padding(top = Spacing.space5),
                    )
                } else {
                    FoldersNote(
                        text = stringResource(if (style == FoldersStyle.MEDIUM) R.string.folders_note_wide else R.string.folders_note),
                        icon = R.drawable.ic_info,
                        modifier = Modifier
                            .then(if (compact) Modifier.padding(horizontal = Spacing.space6) else Modifier.widthIn(max = maxWidth).padding(start = Spacing.space2))
                            .padding(top = Spacing.space5),
                    )
                }
            }
        }
        SnackbarHost(
            snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = Spacing.space4, end = Spacing.space4, bottom = if (compact) Spacing.space4 else Spacing.space8)
                .widthIn(max = 560.dp),
        ) { TankoSnackbar(it) }
    }
    val toRemove = removing?.let { id -> state.roots.firstOrNull { it.rootId == id } }
    if (toRemove != null) {
        RemoveFolderDialog(
            root = toRemove,
            onConfirm = {
                removing = null
                actions.onRemove(toRemove.rootId)
            },
            onDismiss = { removing = null },
        )
    }
}

/** 13a: back + headlineMedium; 13b: headlineMedium only. */
@Composable
private fun WideHeader(style: FoldersStyle, showTitle: Boolean, onBack: (() -> Unit)?) {
    if (style == FoldersStyle.PANE && !showTitle) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(Modifier.offset(x = (-12).dp)) { BackButton(onBack) }
        }
        Text(
            stringResource(R.string.folders_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (onBack != null) Modifier.offset(x = (-4).dp) else Modifier,
        )
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    MutedIconButton(
        icon = R.drawable.ic_arrow_back,
        contentDescription = stringResource(R.string.action_back),
        onClick = onBack,
        tint = MaterialTheme.colorScheme.onSurface,
    )
}

/** "Solte para mover HQ para a 1ª posição. A aba HQ passa a vir antes de Mangá." */
@Composable
private fun dragHintText(roots: List<LibraryRootFolder>, drag: FolderDragState): String? {
    if (!drag.isMoving) return null
    val dragged = roots.getOrNull(drag.fromIndex) ?: return null
    val neighbour = roots.getOrNull(drag.targetIndex) ?: return null
    val position = drag.targetIndex + 1
    return if (drag.targetIndex < drag.fromIndex) {
        stringResource(R.string.folders_drag_hint_before, dragged.name, position, neighbour.name)
    } else {
        stringResource(R.string.folders_drag_hint_after, dragged.name, position, neighbour.name)
    }
}
