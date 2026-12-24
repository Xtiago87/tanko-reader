package dev.tiago.tankoreader.ui.readingsettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ReadingSettingsUiState {
    data object Loading : ReadingSettingsUiState

    /** The series is gone (rescan removed it, or its root was removed): the sheet closes. */
    data object Missing : ReadingSettingsUiState

    data class Ready(
        /** "Lâmina do Vento"; null while the library has not loaded it. */
        val seriesName: String?,
        val settings: SeriesReadingSettings,
        /** "Travar orientação": global preference (AGENTS.md §5), not per series. */
        val lockOrientation: Boolean,
    ) : ReadingSettingsUiState
}

/** State of the "Leitura" sheet (mockup 07) for one series. */
@HiltViewModel(assistedFactory = ReadingSettingsViewModel.Factory::class)
class ReadingSettingsViewModel @AssistedInject constructor(
    @Assisted private val seriesFolderId: Long,
    private val readingSettings: ReadingSettingsRepository,
    private val preferences: UserPreferencesRepository,
    libraryRepository: LibraryRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(seriesFolderId: Long): ReadingSettingsViewModel
    }

    private val seriesName = libraryRepository.observeSeries(seriesFolderId)
        .map { it?.summary?.name }
        .onStart { emit(null) }
        .distinctUntilChanged()

    val uiState: StateFlow<ReadingSettingsUiState> = combine(
        readingSettings.observeSeriesSettings(seriesFolderId),
        seriesName,
        preferences.preferences.map { it.lockOrientation }.distinctUntilChanged(),
    ) { settings, name, lock ->
        if (settings == null) {
            ReadingSettingsUiState.Missing
        } else {
            ReadingSettingsUiState.Ready(seriesName = name, settings = settings, lockOrientation = lock)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReadingSettingsUiState.Loading)

    fun setDirection(direction: ReadingDirection) {
        viewModelScope.launch { readingSettings.setDirection(seriesFolderId, direction) }
    }

    fun setMode(mode: ReadingMode) {
        viewModelScope.launch { readingSettings.setMode(seriesFolderId, mode) }
    }

    fun setFit(fit: FitMode) {
        viewModelScope.launch { readingSettings.setFit(seriesFolderId, fit) }
    }

    fun setLockOrientation(locked: Boolean) {
        viewModelScope.launch { preferences.setLockOrientation(locked) }
    }

    /** "Restaurar": back to the section default. */
    fun restore() {
        viewModelScope.launch { readingSettings.resetSeries(seriesFolderId) }
    }
}
