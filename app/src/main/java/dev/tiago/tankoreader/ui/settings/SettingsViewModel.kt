package dev.tiago.tankoreader.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.BuildConfig
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    /** Root folder names in section order ("Mangá, HQ"). */
    val rootNames: List<String> = emptyList(),
    /** Series in every root ("16 séries"). */
    val seriesCount: Int = 0,
    val lastScan: LastScanLabel = LastScanLabel.Never,
    /** A scan is running: "Procurar arquivos novos" ignores taps until it ends. */
    val scanning: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicAccent: Boolean = false,
    val appVersion: String = BuildConfig.VERSION_NAME,
    /** Rail items on medium / expanded windows. */
    val sections: List<LibrarySection> = emptyList(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val scanner: LibraryScanner,
    rootsRepository: LibraryRootsRepository,
    libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.preferences,
        rootsRepository.observeRoots(),
        scanner.observeLastScanAt(),
        scanner.state,
        libraryRepository.observeSections(),
    ) { prefs, roots, lastScanAt, scanState, sections ->
        SettingsUiState(
            rootNames = roots.map { it.name },
            seriesCount = roots.sumOf { it.seriesCount },
            lastScan = LastScanLabel.from(lastScanAt),
            scanning = scanState is ScanState.Scanning,
            themeMode = prefs.themeMode,
            dynamicAccent = prefs.dynamicAccent,
            sections = sections,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setDynamicAccent(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicAccent(enabled) }
    }

    /** "Procurar arquivos novos": incremental rescan of every root, in the background (#12). */
    fun rescan() {
        if (scanner.state.value is ScanState.Scanning) return
        scanner.requestScan(rootId = null)
    }
}
