package uk.ac.tees.mad.sharequick.app

import android.content.Context
import uk.ac.tees.mad.sharequick.gateway.auth.SupabaseAuthRepository

class AppContainer(private val context: Context) {
    val authRepository: SupabaseAuthRepository by lazy { SupabaseAuthRepository() }

    fun splashViewModel() = SplashViewModel(authRepository)

}