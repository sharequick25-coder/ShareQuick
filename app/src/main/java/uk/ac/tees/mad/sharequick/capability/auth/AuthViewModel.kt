package uk.ac.tees.mad.sharequick.capability.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import uk.ac.tees.mad.sharequick.hub.entity.SqUser
import uk.ac.tees.mad.sharequick.hub.port.AuthPort

sealed class AuthUiState {
    data object Idle : AuthUiState()
    data object Loading : AuthUiState()
    data class Success(val user: SqUser) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

sealed class AuthTab { data object SignIn : AuthTab(); data object Register : AuthTab() }

class AuthViewModel(private val authPort: AuthPort) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _activeTab = MutableStateFlow<AuthTab>(AuthTab.SignIn)
    val activeTab: StateFlow<AuthTab> = _activeTab.asStateFlow()

    fun switchTab(tab: AuthTab) { _activeTab.value = tab; _uiState.value = AuthUiState.Idle }

    fun signIn(email: String, password: String) {
        if (!validateInputs(email, password)) return
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            _uiState.value = authPort.signIn(email.trim(), password).fold({ AuthUiState.Success(it) }, { AuthUiState.Error(it.message ?: "Sign in failed") })
        }
    }

    fun register(email: String, password: String, displayName: String) {
        if (!validateInputs(email, password)) return
        if (displayName.isBlank()) { _uiState.value = AuthUiState.Error("Display name is required"); return }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            _uiState.value = authPort.register(email.trim(), password, displayName.trim()).fold({ AuthUiState.Success(it) }, { AuthUiState.Error(it.message ?: "Registration failed") })
        }
    }

    fun clearError() { if (_uiState.value is AuthUiState.Error) _uiState.value = AuthUiState.Idle }

    private fun validateInputs(email: String, password: String): Boolean = when {
        email.isBlank() -> { _uiState.value = AuthUiState.Error("Email is required"); false }
        !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> { _uiState.value = AuthUiState.Error("Enter a valid email"); false }
        password.length < 6 -> { _uiState.value = AuthUiState.Error("Password must be at least 6 characters"); false }
        else -> true
    }
}