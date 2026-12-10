package uk.ac.tees.mad.sharequick.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.ac.tees.mad.sharequick.hub.port.AuthPort

sealed class AuthSessionState {
    data object Checking : AuthSessionState()
    data object Active : AuthSessionState()
    data object Expired : AuthSessionState()
}

class SplashViewModel(private val authPort: AuthPort) : ViewModel() {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Checking)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    init { checkSession() }

    private fun checkSession() {
        viewModelScope.launch {
            delay(1600L)
            val user = try {
                authPort.currentUser()
            } catch (_: Exception) {
                null
            }
            _sessionState.value = if (user != null) AuthSessionState.Active else AuthSessionState.Expired
        }
    }
}