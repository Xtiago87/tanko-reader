package dev.tiago.tankoreader.ui.folders

import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.ScanState

/**
 * "Pastas da biblioteca" (12a–12c, 13a, 13b) and the folder list of the onboarding (08).
 * Owner: #13. Fed by LibraryRootsRepository (#12); the direction chip writes through
 * ReadingSettingsRepository.setSectionDirection (#15).
 */
data class LibraryFoldersUiState(
    val loading: Boolean = true,
    /** Section order. */
    val roots: List<LibraryRootFolder> = emptyList(),
    /** Root just added: shows the "Trocar direção" snackbar (design-tokens.md §8). */
    val justAddedRootId: Long? = null,
    /** The picked folder could not be added (permission not persisted / unreadable). */
    val addFailed: Boolean = false,
    /** The picked folder is already a root; nothing changed. */
    val alreadyAddedRootId: Long? = null,
    /** Background scan: "Lendo pastas… 3 séries até agora" on the folder being read (13a, 08). */
    val scanState: ScanState = ScanState.Idle,
) {
    fun isScanning(rootId: Long): Boolean {
        val scan = scanState as? ScanState.Scanning ?: return false
        if (!scan.isVisible) return false
        return scan.rootId == null || scan.rootId == rootId
    }
}
