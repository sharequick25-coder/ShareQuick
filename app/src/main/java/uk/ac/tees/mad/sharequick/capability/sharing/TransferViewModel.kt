package uk.ac.tees.mad.sharequick.capability.sharing

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import uk.ac.tees.mad.sharequick.gateway.storage.LocalHistoryRepository
import uk.ac.tees.mad.sharequick.hub.entity.*
import uk.ac.tees.mad.sharequick.platform.connectivity.*
import uk.ac.tees.mad.sharequick.platform.storage.StorageGateway
import java.util.UUID

sealed class TransferUiState {
    data object Idle : TransferUiState()
    data object StartingHotspot : TransferUiState()
    data class HotspotReady(val ssid: String, val passphrase: String) : TransferUiState()
    data object ConnectingToSender : TransferUiState()
    data object WaitingForReceiver : TransferUiState()
    data object Connecting : TransferUiState()
    data class InProgress(val progress: TransferProgress) : TransferUiState()
    data class Completed(val savedPath: String, val direction: TransferDirection) : TransferUiState()
    data class Failed(val reason: String) : TransferUiState()
    data object Cancelled : TransferUiState()
}

class TransferViewModel(
    val filePath: String,
    val fileName: String,
    val fileSize: Long,
    val fileMime: String,
    val deviceId: String,
    val deviceName: String,
    val transport: String,
    val role: String,
    private val transferEngine: TransferEngine,
    private val bluetoothTransferEngine: BluetoothTransferEngine,
    private val hotspotGateway: HotspotGateway,
    private val historyRepository: LocalHistoryRepository,
    private val storageGateway: StorageGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow<TransferUiState>(TransferUiState.Idle)
    val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

    val filePayload = FilePayload(
        name = fileName,
        sizeBytes = fileSize,
        mimeType = fileMime,
        uriString = filePath
    )
    val isSender get() = role == TransferRole.SENDER.name

    fun startTransfer(context: Context) {
        val transportType = try {
            TransportType.valueOf(transport)
        } catch (_: IllegalArgumentException) {
            TransportType.HOTSPOT
        }
        when (transportType) {
            TransportType.HOTSPOT -> if (isSender) startHotspotSend(context) else startHotspotReceive(context)
            TransportType.WIFI_DIRECT -> if (isSender) startWifiDirectSend(context) else startWifiDirectReceive(context)
            TransportType.BLUETOOTH -> if (isSender) startBluetoothSend(context) else startBluetoothReceive(context)
        }
    }

    private fun startHotspotSend(context: Context) {
        viewModelScope.launch {
            _uiState.value = TransferUiState.StartingHotspot
            hotspotGateway.startSenderHotspot().collect { state ->
                when (state) {
                    is HotspotState.Active -> {
                        _uiState.value = TransferUiState.WaitingForReceiver
                        runTcpSend(context)
                    }
                    is HotspotState.Failed -> _uiState.value = TransferUiState.Failed(state.reason)
                    else -> {}
                }
            }
        }
    }

    private fun startHotspotReceive(context: Context) {
        viewModelScope.launch {
            _uiState.value = TransferUiState.ConnectingToSender
            hotspotGateway.connectReceiverToHotspot(deviceId, deviceName).collect { state ->
                when (state) {
                    is ReceiverConnectionState.Connected -> runTcpReceive(context, state.hostIp)
                    is ReceiverConnectionState.Failed -> _uiState.value = TransferUiState.Failed(state.reason)
                    else -> {}
                }
            }
        }
    }

    private fun startWifiDirectSend(context: Context) {
        viewModelScope.launch {
            _uiState.value = TransferUiState.WaitingForReceiver
            runTcpSend(context)
        }
    }

    private fun startWifiDirectReceive(context: Context) {
        viewModelScope.launch {
            _uiState.value = TransferUiState.ConnectingToSender
            runTcpReceive(context, deviceId)
        }
    }

    private fun startBluetoothSend(context: Context) {
        viewModelScope.launch {
            _uiState.value = TransferUiState.Connecting
            try {
                val bytes = context.contentResolver
                    .openInputStream(Uri.parse(filePath))
                    ?.readBytes()
                    ?: throw Exception("Cannot read file")
                bluetoothTransferEngine.sendViaBluetooth(deviceId, bytes, fileSize).collect { progress ->
                    _uiState.value = TransferUiState.InProgress(progress)
                }
                appendRecord(TransferDirection.SEND, true)
                _uiState.value = TransferUiState.Completed("sent", TransferDirection.SEND)
            } catch (e: Exception) {
                appendRecord(TransferDirection.SEND, false)
                _uiState.value = TransferUiState.Failed(e.message ?: "BT send failed")
            }
        }
    }

    private fun startBluetoothReceive(context: Context) {
        viewModelScope.launch {
            _uiState.value = TransferUiState.WaitingForReceiver
            try {
                var receivedBytes: ByteArray? = null
                // ✅ Fix: use explicit .first / .second instead of destructuring
                // to avoid "Destructuring of type Serializable" compiler error
                bluetoothTransferEngine.receiveViaBluetooth(fileSize).collect { result ->
                    val progress = result.first
                    val bytes = result.second
                    _uiState.value = TransferUiState.InProgress(progress)
                    if (bytes != null) receivedBytes = bytes
                }
                val finalBytes = receivedBytes
                    ?: throw Exception("No data received")
                val savedPath = storageGateway
                    .saveToDownloads(filePayload, finalBytes)
                    .getOrElse { "Downloads" }
                appendRecord(TransferDirection.RECEIVE, true)
                _uiState.value = TransferUiState.Completed(savedPath, TransferDirection.RECEIVE)
            } catch (e: Exception) {
                appendRecord(TransferDirection.RECEIVE, false)
                _uiState.value = TransferUiState.Failed(e.message ?: "BT receive failed")
            }
        }
    }

    private suspend fun runTcpSend(context: Context) {
        try {
            transferEngine.sendFile(
                context = context,
                fileUri = Uri.parse(filePath),
                hostAddress = HotspotGateway.HOTSPOT_HOST_IP,
                totalBytes = fileSize
            ).collect { progress ->
                _uiState.value = TransferUiState.InProgress(progress)
                if (progress.bytesTransferred >= progress.totalBytes && progress.totalBytes > 0) {
                    appendRecord(TransferDirection.SEND, true)
                    _uiState.value = TransferUiState.Completed("sent", TransferDirection.SEND)
                }
            }
        } catch (e: Exception) {
            appendRecord(TransferDirection.SEND, false)
            _uiState.value = TransferUiState.Failed(e.message ?: "Send failed")
        }
    }

    private suspend fun runTcpReceive(context: Context, hostIp: String) {
        try {
            val tempFile = java.io.File(context.cacheDir, fileName)
            transferEngine.receiveFile(tempFile.outputStream(), fileSize).collect { progress ->
                _uiState.value = TransferUiState.InProgress(progress)
            }
            val savedPath = storageGateway
                .saveToDownloads(filePayload, tempFile.readBytes())
                .getOrElse { tempFile.absolutePath }
            tempFile.delete()
            appendRecord(TransferDirection.RECEIVE, true)
            _uiState.value = TransferUiState.Completed(savedPath, TransferDirection.RECEIVE)
        } catch (e: Exception) {
            appendRecord(TransferDirection.RECEIVE, false)
            _uiState.value = TransferUiState.Failed(e.message ?: "Receive failed")
        }
    }

    fun cancel() {
        transferEngine.cancel()
        bluetoothTransferEngine.cancel()
        hotspotGateway.stopHotspot()
        _uiState.value = TransferUiState.Cancelled
    }

    private suspend fun appendRecord(direction: TransferDirection, success: Boolean) {
        historyRepository.appendRecord(
            LocalTransferRecord(
                id = UUID.randomUUID().toString(),
                fileName = fileName,
                sizeBytes = fileSize,
                direction = direction,
                timestampMs = System.currentTimeMillis(),
                peerId = deviceId,
                peerName = deviceName.ifBlank { "Unknown" },
                success = success
            )
        )
    }
}