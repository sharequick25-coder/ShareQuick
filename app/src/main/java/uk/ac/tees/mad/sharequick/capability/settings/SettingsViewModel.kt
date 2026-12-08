package uk.ac.tees.mad.sharequick.capability.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import uk.ac.tees.mad.sharequick.gateway.storage.LocalHistoryRepository
import uk.ac.tees.mad.sharequick.hub.port.AuthPort

sealed class SettingsUiState {
    data object Idle : SettingsUiState()
    data object Loading : SettingsUiState()
    data object LoggedOut : SettingsUiState()
    data object HistoryCleared : SettingsUiState()
    data class Error(val message: String) : SettingsUiState()
}

class SettingsViewModel(private val authPort: AuthPort, private val historyRepository: LocalHistoryRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Idle)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun logout() {
        viewModelScope.launch {
            _uiState.value = SettingsUiState.Loading
            _uiState.value = authPort.signOut().fold({ SettingsUiState.LoggedOut }, { SettingsUiState.Error(it.message ?: "Logout failed") })
        }
    }

    fun clearHistory() {
        viewModelScope.launch { _uiState.value = SettingsUiState.Loading; historyRepository.clearAll(); _uiState.value = SettingsUiState.HistoryCleared }
    }

    fun resetState() { _uiState.value = SettingsUiState.Idle }
}