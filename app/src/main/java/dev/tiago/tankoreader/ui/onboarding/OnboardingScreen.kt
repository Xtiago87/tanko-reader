package dev.tiago.tankoreader.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.folders.AddFolderButton
import dev.tiago.tankoreader.ui.folders.FolderCard
import dev.tiago.tankoreader.ui.folders.FolderCountStyle
import dev.tiago.tankoreader.ui.folders.FoldersMessages
import dev.tiago.tankoreader.ui.folders.FoldersNote
import dev.tiago.tankoreader.ui.folders.LibraryFoldersUiState
import dev.tiago.tankoreader.ui.folders.LibraryFoldersViewModel
import dev.tiago.tankoreader.ui.folders.RemoveFolderDialog
import dev.tiago.tankoreader.ui.folders.TankoSnackbar
import dev.tiago.tankoreader.ui.library.LibrarySampleData
import dev.tiago.tankoreader.ui.library.PillButton
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme
import dev.tiago.tankoreader.ui.theme.inLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    private val _completed = MutableStateFlow(false)

    /** True once onboarding is saved as done; the screen then navigates exactly once. */
    val completed: StateFlow<Boolean> = _completed.asStateFlow()

    private var saving = false

    /** Idempotent: a double tap on "Abrir biblioteca" saves and navigates only once. */
    fun complete() {
        if (saving) return
        saving = true
        viewModelScope.launch {
            preferences.setOnboardingCompleted(true)
            _completed.value = true
        }
    }
}

@Composable
fun OnboardingRoute(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
    foldersViewModel: LibraryFoldersViewModel = hiltViewModel(),
) {
    val completed by viewModel.completed.collectAsStateWithLifecycle()
    val folders by foldersViewModel.uiState.collectAsStateWithLifecycle()
    val currentOnFinished by rememberUpdatedState(onFinished)
    LaunchedEffect(completed) {
        if (completed) currentOnFinished()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) foldersViewModel.addRoot(uri)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    FoldersMessages(
        state = folders,
        snackbarHostState = snackbarHostState,
        onSwitchDirection = foldersViewModel::switchDirection,
        onShown = foldersViewModel::onMessageShown,
    )
    OnboardingScreen(
        folders = folders,
        onAddFolder = { picker.launch(null) },
        onRemoveFolder = foldersViewModel::removeRoot,
        onToggleDirection = foldersViewModel::toggleDirection,
        onOpenLibrary = viewModel::complete,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Onboarding (08): pick the root folders (each becomes a section), then "Abrir biblioteca".
 * Folder cards as in "Pastas da biblioteca", without handle and path; removing asks first.
 */
@Composable
fun OnboardingScreen(
    folders: LibraryFoldersUiState,
    onAddFolder: () -> Unit,
    onRemoveFolder: (rootId: Long) -> Unit,
    onToggleDirection: (LibraryRootFolder) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var removing by rememberSaveable { mutableStateOf<Long?>(null) }
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            // One scrolling column; the foot sits at the bottom when everything fits (08 `.foot`
            // margin-top: auto) and after the folder tree when it doesn't, never on top of it.
            BoxWithConstraints(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight),
                ) {
                    Column(Modifier.padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space12)) {
                        OnboardingWordmark()
                        Text(
                            text = stringResource(R.string.onboarding_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = Spacing.space6),
                        )
                        Text(
                            text = stringResource(R.string.onboarding_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.space3),
                        )
                    }
                    Column(
                        Modifier.padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space6),
                        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                    ) {
                        folders.roots.forEach { root ->
                            FolderCard(
                                root = root,
                                scanning = folders.isScanning(root.rootId),
                                countStyle = FolderCountStyle.ONBOARDING,
                                onToggleDirection = { onToggleDirection(root) },
                                onRemove = { removing = root.rootId },
                                showPath = false,
                            )
                        }
                        AddFolderButton(onClick = onAddFolder)
                    }
                    FoldersNote(
                        text = stringResource(R.string.onboarding_direction_note),
                        icon = R.drawable.ic_swap_horiz,
                        modifier = Modifier.padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space5),
                    )
                    FolderTree(Modifier.padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space4, bottom = Spacing.space6))
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.padding(start = Spacing.space4, end = Spacing.space4, bottom = Spacing.space2)) {
                        PillButton(
                            text = stringResource(R.string.onboarding_open_library),
                            onClick = onOpenLibrary,
                            modifier = Modifier.fillMaxWidth(),
                            // Nothing to show before the first folder is added.
                            enabled = folders.roots.isNotEmpty(),
                        )
                        Text(
                            text = stringResource(R.string.onboarding_footer),
                            style = MaterialTheme.typography.bodySmall,
                            color = TankoTheme.colors.onSurfaceFaint,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.space3),
                        )
                    }
                }
            }
            SnackbarHost(
                snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = Spacing.space4, end = Spacing.space4, bottom = 96.dp),
            ) { TankoSnackbar(it) }
        }
    }
    val toRemove = removing?.let { id -> folders.roots.firstOrNull { it.rootId == id } }
    if (toRemove != null) {
        RemoveFolderDialog(
            root = toRemove,
            onConfirm = {
                removing = null
                onRemoveFolder(toRemove.rootId)
            },
            onDismiss = { removing = null },
        )
    }
}

/** Wordmark at 16 sp (08 `.intro .wordmark`): "Tanko" in onSurface + "Reader" in onSurfaceFaint. */
@Composable
private fun OnboardingWordmark() {
    val faint = TankoTheme.colors.onSurfaceFaint
    Text(
        text = buildAnnotatedString {
            append(stringResource(R.string.wordmark_tanko))
            withStyle(SpanStyle(color = faint)) { append(stringResource(R.string.wordmark_reader)) }
        },
        style = TankoTextStyles.wordmark.copy(fontSize = 16.sp, lineHeight = 20.sp),
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/** How folders become the library (08 `.tree`): monospace, names in onSurfaceVariant, roles on the right. */
@Composable
private fun FolderTree(modifier: Modifier = Modifier) {
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 20.sp).inLayout(LocalLayoutDirection.current)
    val faint = TankoTheme.colors.onSurfaceFaint
    val strong = SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
    // Width of the branch "└ " that starts a tree line.
    val measurer = rememberTextMeasurer()
    val branch = with(LocalDensity.current) { (measurer.measure("└ M", mono).size.width - measurer.measure("M", mono).size.width).toSp() }
    val lines = listOf(
        buildAnnotatedString { withStyle(strong) { append(stringResource(R.string.onboarding_tree_section)) } } to
            stringResource(R.string.onboarding_tree_section_label),
        buildAnnotatedString {
            append(stringResource(R.string.onboarding_tree_series).take(2))
            withStyle(strong) { append(stringResource(R.string.onboarding_tree_series).drop(2)) }
        } to stringResource(R.string.onboarding_tree_series_label),
        buildAnnotatedString { append(stringResource(R.string.onboarding_tree_file)) } to
            stringResource(R.string.onboarding_tree_file_label),
        buildAnnotatedString {
            append(stringResource(R.string.onboarding_tree_group).take(2))
            withStyle(strong) { append(stringResource(R.string.onboarding_tree_group).drop(2)) }
            append(stringResource(R.string.onboarding_tree_group_child))
            // Wraps with a large font: the next lines stay under the name, past the branch.
            addStyle(ParagraphStyle(textIndent = TextIndent(restLine = branch)), 0, length)
        } to stringResource(R.string.onboarding_tree_group_label),
    )
    Column(modifier) {
        lines.forEach { (left, right) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Wraps with large system fonts, so the example never loses its end.
                Text(left, style = mono, color = faint, modifier = Modifier.weight(1f))
                Text(right, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp), color = faint)
            }
        }
    }
}

@TankoPreviews
@Composable
private fun OnboardingScreenPreview() {
    TankoReaderTheme {
        OnboardingScreen(
            folders = LibraryFoldersUiState(
                loading = false,
                roots = LibrarySampleData.roots.map { it.copy(defaultDirection = ReadingDirection.LTR) }
                    .mapIndexed { i, r -> if (i == 1) r.copy(seriesCount = 3) else r },
                scanState = ScanState.Scanning(LibrarySampleData.HQ_ID),
            ),
            onAddFolder = {},
            onRemoveFolder = {},
            onToggleDirection = {},
            onOpenLibrary = {},
        )
    }
}

@TankoPreviews
@Composable
private fun OnboardingEmptyPreview() {
    TankoReaderTheme {
        OnboardingScreen(
            folders = LibraryFoldersUiState(loading = false),
            onAddFolder = {},
            onRemoveFolder = {},
            onToggleDirection = {},
            onOpenLibrary = {},
        )
    }
}
