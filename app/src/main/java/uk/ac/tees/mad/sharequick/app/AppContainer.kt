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
import uk.ac.tees.mad.sharequick.platform.storage.StorageGateway

class AppContainer(private val context: Context) {

    val authRepository: SupabaseAuthRepository by lazy { SupabaseAuthRepository() }
    val historyRepository: LocalHistoryRepository by lazy { LocalHistoryRepository(context) }
    val bluetoothGateway: BluetoothGateway by lazy { BluetoothGateway(context) }
    val storageGateway: StorageGateway by lazy { StorageGateway(context) }

    // Engine is recreated per transfer — never reused across sessions
    private var _bluetoothTransferEngine: BluetoothTransferEngine? = null
    private fun freshEngine(): BluetoothTransferEngine {
        _bluetoothTransferEngine?.cancel()
        _bluetoothTransferEngine = BluetoothTransferEngine(context)
        return _bluetoothTransferEngine!!
    }

    val homeViewModel: HomeViewModel by lazy {
        HomeViewModel(historyRepository, bluetoothGateway)
    }

    fun homeViewModel() = homeViewModel
    fun splashViewModel() = SplashViewModel(authRepository)
    fun authViewModel() = AuthViewModel(authRepository)
    fun settingsViewModel() = SettingsViewModel(authRepository, historyRepository)

    var pendingInputStream: java.io.InputStream? = null

    private var cachedTransferViewModel: TransferViewModel? = null

    fun transferViewModel(
        filePath: String,
        fileName: String,
        fileSize: Long,
        fileMime: String,
        deviceId: String,
        deviceName: String,
        role: String
    ): TransferViewModel {
        // Return cached only if it's the exact same instance (same object identity)
        // DO NOT match by deviceId/role — that caused stale state reuse
        cachedTransferViewModel?.let { return it }

        val stream = pendingInputStream
        pendingInputStream = null

        val vm = TransferViewModel(
            filePath = filePath,
            fileName = fileName,
            fileSize = fileSize,
            fileMime = fileMime,
            deviceId = deviceId,
            deviceName = deviceName,
            role = role,
            inputStream = stream,
            bluetoothTransferEngine = freshEngine(),  // always a fresh engine
            historyRepository = historyRepository,
            storageGateway = storageGateway
        )
        cachedTransferViewModel = vm
        return vm
    }

    fun clearTransferViewModel() {
        _bluetoothTransferEngine?.cancel()
        _bluetoothTransferEngine = null
        cachedTransferViewModel = null
    }
}