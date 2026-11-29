package uk.ac.tees.mad.sharequick.capability.sharing

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import uk.ac.tees.mad.sharequick.gateway.storage.LocalHistoryRepository
import uk.ac.tees.mad.sharequick.hub.entity.*
import uk.ac.tees.mad.sharequick.platform.connectivity.BluetoothGateway
import uk.ac.tees.mad.sharequick.platform.connectivity.WiFiDirectGateway

sealed class ScanState {
    data object Idle : ScanState()
    data object Scanning : ScanState()
    data class Found(val peers: List<P2pPeer>) : ScanState()
    data class Error(val message: String) : ScanState()
}

data class HomeUiState(
    val selectedFile: FilePayload? = null,
    val scanState: ScanState = ScanState.Idle,
    val activeTransport: TransportType = TransportType.WIFI_DIRECT
)

class HomeViewModel(
    private val historyRepository: LocalHistoryRepository,
    private val wifiDirectGateway: WiFiDirectGateway,
    private val bluetoothGateway: BluetoothGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val history: StateFlow<List<LocalTransferRecord>> = historyRepository.historyFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var scanJob: Job? = null

    fun onFilePicked(uri: Uri, resolvePayload: (Uri) -> FilePayload?) {
        _uiState.value = _uiState.value.copy(selectedFile = resolvePayload(uri))
    }

    fun clearSelectedFile() { _uiState.value = _uiState.value.copy(selectedFile = null) }

    fun setTransport(transport: TransportType) {
        scanJob?.cancel()
        _uiState.value = _uiState.value.copy(activeTransport = transport, scanState = ScanState.Idle)
    }

    fun startScan() {
        scanJob?.cancel()
        _uiState.value = _uiState.value.copy(scanState = ScanState.Scanning)
        scanJob = viewModelScope.launch {
            val gateway = if (_uiState.value.activeTransport == TransportType.BLUETOOTH) bluetoothGateway else wifiDirectGateway
            try {
                gateway.discoverPeers().collect { peers ->
                    _uiState.value = _uiState.value.copy(scanState = if (peers.isEmpty()) ScanState.Scanning else ScanState.Found(peers))
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(scanState = ScanState.Error(e.message ?: "Scan failed"))
            }
        }
    }

    fun stopScan() { scanJob?.cancel(); _uiState.value = _uiState.value.copy(scanState = ScanState.Idle) }

    override fun onCleared() { super.onCleared(); scanJob?.cancel() }
}