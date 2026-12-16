package dev.tiago.tankoreader.ui.folders

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.domain.model.AddRootResult
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Root folders: add (ACTION_OPEN_DOCUMENT_TREE), remove, reorder, section direction.
 * Used by "Pastas da biblioteca" (screen and Settings pane) and by the onboarding. Owner: #13.
 */
@HiltViewModel
class LibraryFoldersViewModel @Inject constructor(
    private val roots: LibraryRootsRepository,
    private val readingSettings: ReadingSettingsRepository,
    scanner: LibraryScanner,
    library: LibraryRepository,
) : ViewModel() {

    private data class Messages(
        val justAddedRootId: Long? = null,
        val addFailed: Boolean = false,
        val alreadyAddedRootId: Long? = null,
    )

    private val messages = MutableStateFlow(Messages())

    /** Order chosen by drag, applied until the repository emits it (no jump back while saving). */
    private val pendingOrder = MutableStateFlow<List<Long>?>(null)

    val uiState: StateFlow<LibraryFoldersUiState> = combine(
        // Once the saved order comes back from the repository, the pending one is no longer needed.
        roots.observeRoots().onEach { list ->
            if (list.map { it.rootId } == pendingOrder.value) pendingOrder.value = null
        },
        pendingOrder,
        scanner.state,
        messages,
    ) { list, pending, scan, msg ->
        LibraryFoldersUiState(
            loading = false,
            roots = applyPendingOrder(list, pending),
            justAddedRootId = msg.justAddedRootId,
            addFailed = msg.addFailed,
            alreadyAddedRootId = msg.alreadyAddedRootId,
            scanState = scan,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LibraryFoldersUiState())

    /** Library sections, for the rail of the screen on medium/expanded widths (13a). */
    val sections: StateFlow<List<LibrarySection>> = library.observeSections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Result of the system folder picker. */
    fun addRoot(treeUri: Uri) {
        viewModelScope.launch {
            messages.value = when (val result = roots.addRoot(treeUri)) {
                is AddRootResult.Added -> Messages(justAddedRootId = result.rootId)
                is AddRootResult.AlreadyAdded -> Messages(alreadyAddedRootId = result.rootId)
                AddRootResult.Failed -> Messages(addFailed = true)
            }
        }
    }

    /** After the confirmation dialog (12c). No file is touched; progress is kept (#12). */
    fun removeRoot(rootId: Long) {
        viewModelScope.launch { roots.removeRoot(rootId) }
    }

    /** Direction chip: left → right ↔ right → left. */
    fun toggleDirection(root: LibraryRootFolder) {
        viewModelScope.launch { readingSettings.setSectionDirection(root.rootId, root.defaultDirection.opposite()) }
    }

    /** Snackbar "Trocar direção" right after adding a folder (it always starts left → right). */
    fun switchDirection(rootId: Long) {
        val root = uiState.value.roots.firstOrNull { it.rootId == rootId }
        val target = root?.defaultDirection?.opposite() ?: ReadingDirection.RTL
        viewModelScope.launch { readingSettings.setSectionDirection(rootId, target) }
    }

    /** Drag and drop / accessibility actions: moves [rootId] to [toIndex] in the section order. */
    fun moveRoot(rootId: Long, toIndex: Int) {
        val ids = uiState.value.roots.map { it.rootId }
        val newOrder = reorder(ids, rootId, toIndex) ?: return
        pendingOrder.value = newOrder
        viewModelScope.launch { roots.reorderRoots(newOrder) }
    }

    /** The snackbar for the last add was shown. */
    fun onMessageShown() {
        messages.update { Messages() }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        private fun ReadingDirection.opposite(): ReadingDirection =
            if (this == ReadingDirection.LTR) ReadingDirection.RTL else ReadingDirection.LTR

        /** [ids] with [id] moved to [toIndex]; null when nothing changes. */
        internal fun reorder(ids: List<Long>, id: Long, toIndex: Int): List<Long>? {
            val from = ids.indexOf(id)
            if (from < 0) return null
            val target = toIndex.coerceIn(0, ids.lastIndex)
            if (target == from) return null
            return ids.toMutableList().apply { add(target, removeAt(from)) }
        }

        /**
         * Applies the drag order while the repository catches up. Ignored once the set of roots
         * changes (a folder added or removed meanwhile).
         */
        internal fun applyPendingOrder(list: List<LibraryRootFolder>, pending: List<Long>?): List<LibraryRootFolder> {
            if (pending == null || pending.toSet() != list.map { it.rootId }.toSet()) return list
            val byId = list.associateBy { it.rootId }
            return pending.mapNotNull(byId::get)
        }
    }
}
