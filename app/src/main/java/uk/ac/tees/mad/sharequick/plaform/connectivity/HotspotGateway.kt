package uk.ac.tees.mad.sharequick.platform.connectivity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import uk.ac.tees.mad.sharequick.hub.entity.P2pPeer
import uk.ac.tees.mad.sharequick.hub.port.ConnectivityPort

sealed class HotspotState {
    data object Idle : HotspotState()
    data class Active(val ssid: String, val passphrase: String) : HotspotState()
    data class Failed(val reason: String) : HotspotState()
}

class HotspotGateway(private val context: Context) : ConnectivityPort {

    private val wifiManager: WifiManager by lazy {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }

    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null

    private fun hasRequiredPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hotspotStateFlow(): Flow<HotspotState> = callbackFlow {
        trySend(HotspotState.Idle)

        if (!hasRequiredPermissions()) {
            trySend(
                HotspotState.Failed(
                    "Location permission not granted"
                )
            )
            close()
            return@callbackFlow
        }

        try {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {

                    override fun onStarted(
                        reservation: WifiManager.LocalOnlyHotspotReservation
                    ) {
                        hotspotReservation = reservation

                        val config = reservation.wifiConfiguration

                        trySend(
                            HotspotState.Active(
                                ssid = config?.SSID ?: "ShareQuick_AP",
                                passphrase = config?.preSharedKey ?: ""
                            )
                        )
                    }

                    override fun onStopped() {
                        trySend(HotspotState.Idle)
                    }

                    override fun onFailed(reason: Int) {
                        trySend(
                            HotspotState.Failed(
                                "Hotspot failed: $reason"
                            )
                        )
                    }
                },
                null
            )

        } catch (e: SecurityException) {
            trySend(
                HotspotState.Failed(
                    "Permission denied: ${e.message}"
                )
            )
        } catch (e: Exception) {
            trySend(
                HotspotState.Failed(
                    e.message ?: "Unknown error"
                )
            )
        }

        awaitClose {
            hotspotReservation?.close()
            hotspotReservation = null
        }
    }

    override fun discoverPeers(): Flow<List<P2pPeer>> =
        callbackFlow {
            trySend(emptyList())
            awaitClose {}
        }

    override suspend fun connect(peer: P2pPeer): Result<Unit> =
        Result.success(Unit)

    override suspend fun disconnect(): Result<Unit> {
        hotspotReservation?.close()
        hotspotReservation = null
        return Result.success(Unit)
    }

    fun stopHotspot() {
        hotspotReservation?.close()
        hotspotReservation = null
    }
}