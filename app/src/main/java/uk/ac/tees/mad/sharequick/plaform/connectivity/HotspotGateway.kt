package uk.ac.tees.mad.sharequick.platform.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import uk.ac.tees.mad.sharequick.hub.entity.P2pPeer
import uk.ac.tees.mad.sharequick.hub.port.ConnectivityPort

sealed class HotspotState {
    data object Idle : HotspotState()
    data class Active(val ssid: String, val passphrase: String, val hostIp: String) : HotspotState()
    data class Failed(val reason: String) : HotspotState()
}

sealed class ReceiverConnectionState {
    data object Connecting : ReceiverConnectionState()
    data class Connected(val hostIp: String) : ReceiverConnectionState()
    data class Failed(val reason: String) : ReceiverConnectionState()
}

class HotspotGateway(private val context: Context) : ConnectivityPort {

    private val wifiManager: WifiManager by lazy {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }
    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null

    fun startSenderHotspot(): Flow<HotspotState> = callbackFlow {
        trySend(HotspotState.Idle)
        try {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                        hotspotReservation = reservation
                        val config = reservation.wifiConfiguration
                        val ssid = config?.SSID?.trim('"') ?: "ShareQuick_AP"
                        val pass = config?.preSharedKey ?: ""
                        val hostIp = resolveHostIp()
                        trySend(HotspotState.Active(ssid = ssid, passphrase = pass, hostIp = hostIp))
                    }
                    override fun onStopped() { trySend(HotspotState.Idle) }
                    override fun onFailed(reason: Int) { trySend(HotspotState.Failed("Hotspot failed (code $reason)")) }
                },
                null
            )
        } catch (e: SecurityException) {
            trySend(HotspotState.Failed("Permission denied: ${e.message}"))
        } catch (e: Exception) {
            trySend(HotspotState.Failed(e.message ?: "Unknown error"))
        }
        awaitClose { stopHotspot() }
    }

    fun connectReceiverToHotspot(ssid: String, passphrase: String): Flow<ReceiverConnectionState> = callbackFlow {
        trySend(ReceiverConnectionState.Connecting)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val specifier = WifiNetworkSpecifier.Builder()
                    .setSsid(ssid)
                    .setWpa2Passphrase(passphrase)
                    .build()
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .setNetworkSpecifier(specifier)
                    .build()
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        trySend(ReceiverConnectionState.Connected(HOTSPOT_HOST_IP))
                    }
                    override fun onUnavailable() {
                        trySend(ReceiverConnectionState.Failed("Could not connect to sender's hotspot"))
                    }
                }
                cm.requestNetwork(request, callback)
                awaitClose {
                    try { cm.unregisterNetworkCallback(callback) } catch (_: Exception) {}
                }
            } catch (e: SecurityException) {
                trySend(ReceiverConnectionState.Failed("Permission denied: ${e.message}"))
                awaitClose {}
            } catch (e: Exception) {
                trySend(ReceiverConnectionState.Failed(e.message ?: "Connection failed"))
                awaitClose {}
            }
        } else {
            trySend(ReceiverConnectionState.Failed("Requires Android 10+"))
            awaitClose {}
        }
    }

    private fun resolveHostIp(): String {
        return try {
            val dhcpInfo = wifiManager.dhcpInfo
            val ip = dhcpInfo.serverAddress
            String.format(
                "%d.%d.%d.%d",
                ip and 0xff,
                ip shr 8 and 0xff,
                ip shr 16 and 0xff,
                ip shr 24 and 0xff
            )
        } catch (_: Exception) {
            HOTSPOT_HOST_IP
        }
    }

    fun stopHotspot() {
        try { hotspotReservation?.close() } catch (_: Exception) {}
        hotspotReservation = null
    }

    override fun discoverPeers(): Flow<List<P2pPeer>> = callbackFlow { trySend(emptyList()); awaitClose {} }
    override suspend fun connect(peer: P2pPeer): Result<Unit> = Result.success(Unit)
    override suspend fun disconnect(): Result<Unit> { stopHotspot(); return Result.success(Unit) }

    companion object {
        const val HOTSPOT_HOST_IP = "192.168.43.1"
    }
}