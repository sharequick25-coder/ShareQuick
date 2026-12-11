package uk.ac.tees.mad.sharequick.capability.sharing

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.ac.tees.mad.sharequick.gateway.storage.LocalHistoryRepository
import uk.ac.tees.mad.sharequick.hub.entity.FilePayload
import uk.ac.tees.mad.sharequick.hub.entity.LocalTransferRecord
import uk.ac.tees.mad.sharequick.hub.entity.TransferDirection
import uk.ac.tees.mad.sharequick.hub.entity.TransferProgress
import uk.ac.tees.mad.sharequick.hub.entity.TransferRole
import uk.ac.tees.mad.sharequick.plaform.util.StreamHolder
import uk.ac.tees.mad.sharequick.platform.connectivity.BluetoothTransferEngine
import uk.ac.tees.mad.sharequick.platform.connectivity.BtReceiveEvent
import uk.ac.tees.mad.sharequick.platform.storage.StorageGateway
import java.util.UUID

sealed class TransferUiState {
    data object Idle : TransferUiState()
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
    val role: String,
    private val inputStream: java.io.InputStream?,
    private val bluetoothTransferEngine: BluetoothTransferEngine,
    private val historyRepository: LocalHistoryRepository,
    private val storageGateway: StorageGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow<TransferUiState>(TransferUiState.Idle)
    val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

    val isSender: Boolean get() = role == TransferRole.SENDER.name

    private var receivedFileName: String = fileName
    private var receivedFileSize: Long = fileSize

    // Atomic flag — prevents double-start from LaunchedEffect re-runs
    private val transferStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    // Tracks whether history was already written — prevents duplicate records
    private val recordWritten = java.util.concurrent.atomic.AtomicBoolean(false)

    fun startTransfer(context: Context) {
        if (!transferStarted.compareAndSet(false, true)) return
        if (isSender) startBluetoothSend() else startBluetoothReceive()
    }

    private fun startBluetoothSend() {
        viewModelScope.launch {
            _uiState.value = TransferUiState.Connecting
            try {
                val stream = inputStream
                    ?: throw Exception("No file stream — please go back and re-select the file")

                bluetoothTransferEngine.sendViaBluetooth(
                    fileInputStream = stream,
                    fileName = fileName,
                    totalBytes = fileSize,
                    deviceAddress = deviceId
                ).collect { progress ->
                    _uiState.value = TransferUiState.InProgress(progress)
                }

                appendRecord(TransferDirection.SEND, true)
                _uiState.value = TransferUiState.Completed("sent", TransferDirection.SEND)

            } catch (e: Exception) {
                Log.e("TRANSFER_VM", "Send failed: ${e.message}", e)
                appendRecord(TransferDirection.SEND, false)
                _uiState.value = TransferUiState.Failed(e.message ?: "Send failed")
            }
        }
    }

    private fun startBluetoothReceive() {
        viewModelScope.launch {
            _uiState.value = TransferUiState.WaitingForReceiver
            try {
                var receivedBytes: ByteArray? = null

                bluetoothTransferEngine.receiveViaBluetooth().collect { event ->
                    when (event) {
                        is BtReceiveEvent.HeaderReceived -> {
                            receivedFileName = event.fileName
                            receivedFileSize = event.totalBytes
                            _uiState.value = TransferUiState.InProgress(
                                TransferProgress(0L, event.totalBytes, 0L, TransferDirection.RECEIVE)
                            )
                        }
                        is BtReceiveEvent.Progress ->
                            _uiState.value = TransferUiState.InProgress(event.progress)
                        is BtReceiveEvent.Completed ->
                            receivedBytes = event.bytes
                    }
                }

                val finalBytes = receivedBytes
                    ?: throw Exception("No data received")

                val payload = FilePayload(
                    name = receivedFileName,
                    sizeBytes = receivedFileSize,
                    mimeType = "application/octet-stream",
                    uriString = ""
                )
                val savedPath = storageGateway.saveToDownloads(payload, finalBytes)
                    .getOrElse { "Downloads/$receivedFileName" }

                appendRecord(TransferDirection.RECEIVE, true)
                _uiState.value = TransferUiState.Completed(savedPath, TransferDirection.RECEIVE)

            } catch (e: Exception) {
                Log.e("TRANSFER_VM", "Receive failed: ${e.message}", e)
                appendRecord(TransferDirection.RECEIVE, false)
                _uiState.value = TransferUiState.Failed(e.message ?: "Receive failed")
            }
        }
    }

    fun cancel() {
        bluetoothTransferEngine.cancel()
        _uiState.value = TransferUiState.Cancelled
    }

    override fun onCleared() {
        super.onCleared()
        try { inputStream?.close() } catch (_: Exception) {}
    }

    private suspend fun appendRecord(direction: TransferDirection, success: Boolean) {
        // Guard: write history exactly once per transfer session
        if (!recordWritten.compareAndSet(false, true)) return
        historyRepository.appendRecord(
            LocalTransferRecord(
                id = UUID.randomUUID().toString(),
                fileName = receivedFileName.ifBlank { fileName },
                sizeBytes = if (receivedFileSize > 0) receivedFileSize else fileSize,
                direction = direction,
                timestampMs = System.currentTimeMillis(),
                peerId = deviceId,
                peerName = deviceName.ifBlank { "Unknown" },
                success = success
            )
        )
    }
}