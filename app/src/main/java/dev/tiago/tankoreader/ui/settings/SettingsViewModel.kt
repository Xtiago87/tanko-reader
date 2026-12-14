package dev.tiago.tankoreader.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.BuildConfig
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    /** Root folder names in section order ("Mangá, HQ"). */
    val rootNames: List<String> = emptyList(),
    val seriesCount: Int = 0,
    val lastScan: LastScanLabel = LastScanLabel.Never,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicAccent: Boolean = false,
    val appVersion: String = BuildConfig.VERSION_NAME,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    libraryRootDao: LibraryRootDao,
    folderDao: FolderDao,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.preferences,
        libraryRootDao.observeAll(),
        folderDao.observeSeriesCount(),
        libraryRootDao.observeLastScanAt(),
    ) { prefs, roots, seriesCount, lastScanAt ->
        SettingsUiState(
            rootNames = roots.map { it.displayName },
            seriesCount = seriesCount,
            lastScan = LastScanLabel.from(lastScanAt),
            themeMode = prefs.themeMode,
            dynamicAccent = prefs.dynamicAccent,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setDynamicAccent(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicAccent(enabled) }
    }
}
