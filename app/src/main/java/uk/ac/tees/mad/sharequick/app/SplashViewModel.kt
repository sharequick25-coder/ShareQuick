package uk.ac.tees.mad.sharequick.app

import android.util.Log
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

    suspend fun checkSession(): Boolean {
        // Minimum splash display time
        val minSplashJob = viewModelScope.launch {
            delay(1800L)
        }

        return try {
            val currentUser = authPort.currentUser()
            Log.d("Authentication", currentUser?.email ?: "No user")

            // Wait for minimum splash time before proceeding
            minSplashJob.join()

            currentUser != null
        } catch (e: Exception) {
            Log.e("Authentication", "Error checking session", e)
            minSplashJob.join() // still wait for splash
            false
        }
    }
}