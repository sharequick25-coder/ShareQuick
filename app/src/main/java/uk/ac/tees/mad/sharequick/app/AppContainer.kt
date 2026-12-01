package uk.ac.tees.mad.sharequick.app

import android.content.Context
import uk.ac.tees.mad.sharequick.capability.auth.AuthViewModel
import uk.ac.tees.mad.sharequick.capability.sharing.HomeViewModel
import uk.ac.tees.mad.sharequick.gateway.auth.SupabaseAuthRepository
import uk.ac.tees.mad.sharequick.gateway.storage.LocalHistoryRepository
import uk.ac.tees.mad.sharequick.platform.connectivity.BluetoothGateway
import uk.ac.tees.mad.sharequick.platform.connectivity.WiFiDirectGateway

class AppContainer(private val context: Context) {
    val authRepository: SupabaseAuthRepository by lazy { SupabaseAuthRepository() }
    val historyRepository: LocalHistoryRepository by lazy { LocalHistoryRepository(context) }
    val wifiDirectGateway: WiFiDirectGateway by lazy { WiFiDirectGateway(context) }
    val bluetoothGateway: BluetoothGateway by lazy { BluetoothGateway(context) }

    fun splashViewModel() = SplashViewModel(authRepository)
    fun authViewModel() = AuthViewModel(authRepository)

    fun homeViewModel() = HomeViewModel(historyRepository, wifiDirectGateway, bluetoothGateway)

}