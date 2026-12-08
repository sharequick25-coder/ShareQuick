package uk.ac.tees.mad.sharequick.app

import android.content.Context
import uk.ac.tees.mad.sharequick.capability.auth.AuthViewModel
import uk.ac.tees.mad.sharequick.capability.settings.SettingsViewModel
import uk.ac.tees.mad.sharequick.capability.sharing.HomeViewModel
import uk.ac.tees.mad.sharequick.capability.sharing.TransferViewModel
import uk.ac.tees.mad.sharequick.gateway.auth.SupabaseAuthRepository
import uk.ac.tees.mad.sharequick.gateway.storage.LocalHistoryRepository
import uk.ac.tees.mad.sharequick.platform.connectivity.BluetoothGateway
import uk.ac.tees.mad.sharequick.platform.connectivity.BluetoothTransferEngine
import uk.ac.tees.mad.sharequick.platform.connectivity.HotspotGateway
import uk.ac.tees.mad.sharequick.platform.connectivity.TransferEngine
import uk.ac.tees.mad.sharequick.platform.connectivity.WiFiDirectGateway
import uk.ac.tees.mad.sharequick.platform.storage.StorageGateway

class AppContainer(private val context: Context) {

    val authRepository: SupabaseAuthRepository by lazy { SupabaseAuthRepository() }
    val historyRepository: LocalHistoryRepository by lazy { LocalHistoryRepository(context) }
    val wifiDirectGateway: WiFiDirectGateway by lazy { WiFiDirectGateway(context) }
    val bluetoothGateway: BluetoothGateway by lazy { BluetoothGateway(context) }
    val hotspotGateway: HotspotGateway by lazy { HotspotGateway(context) }
    val transferEngine: TransferEngine by lazy { TransferEngine() }
    val bluetoothTransferEngine: BluetoothTransferEngine by lazy { BluetoothTransferEngine(context) }
    val storageGateway: StorageGateway by lazy { StorageGateway(context) }

    fun splashViewModel() = SplashViewModel(authRepository)
    fun authViewModel() = AuthViewModel(authRepository)
    fun homeViewModel() = HomeViewModel(historyRepository, wifiDirectGateway, bluetoothGateway)

    fun transferViewModel(filePath: String, fileName: String, fileSize: Long, fileMime: String, deviceId: String, deviceName: String, transport: String, role: String) =
        TransferViewModel(filePath, fileName, fileSize, fileMime, deviceId, deviceName, transport, role, transferEngine, bluetoothTransferEngine, hotspotGateway, historyRepository, storageGateway)

    fun settingsViewModel() = SettingsViewModel(authRepository, historyRepository)
}