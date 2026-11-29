package uk.ac.tees.mad.sharequick.platform.connectivity

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import uk.ac.tees.mad.sharequick.hub.entity.P2pPeer
import uk.ac.tees.mad.sharequick.hub.entity.TransportType
import uk.ac.tees.mad.sharequick.hub.port.ConnectivityPort

class WiFiDirectGateway(
    private val context: Context
) : ConnectivityPort {

    private val manager: WifiP2pManager? by lazy {
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    }

    private var wifiChannel: WifiP2pManager.Channel? = null

    private fun hasPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun discoverPeers(): Flow<List<P2pPeer>> = callbackFlow {

        if (!hasPermissions()) {
            trySend(emptyList())
            close(
                SecurityException("Location permission not granted")
            )
            return@callbackFlow
        }

        val mgr = manager ?: run {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        wifiChannel = mgr.initialize(
            context,
            context.mainLooper,
            null
        )

        val ch = wifiChannel ?: run {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val receiver = object : BroadcastReceiver() {

            override fun onReceive(
                ctx: Context,
                intent: Intent
            ) {

                if (
                    intent.action ==
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION
                ) {

                    try {
                        mgr.requestPeers(ch) { peerList ->

                            val peers = peerList.deviceList.map {
                                it.toPeer()
                            }

                            trySend(peers)
                        }

                    } catch (_: SecurityException) {
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION
            )
        }

        context.registerReceiver(receiver, filter)

        try {
            mgr.discoverPeers(ch, null)
        } catch (_: SecurityException) {
        }

        awaitClose {

            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }

            try {
                mgr.stopPeerDiscovery(ch, null)
            } catch (_: SecurityException) {
            }
        }
    }

    override suspend fun connect(
        peer: P2pPeer
    ): Result<Unit> = try {

        val config = WifiP2pConfig().apply {
            deviceAddress = peer.id
        }

        wifiChannel?.let { ch ->
            manager?.connect(ch, config, null)
        }

        Result.success(Unit)

    } catch (e: SecurityException) {

        Result.failure(e)

    } catch (e: Exception) {

        Result.failure(e)
    }

    override suspend fun disconnect(): Result<Unit> = try {

        wifiChannel?.let { ch ->
            manager?.removeGroup(ch, null)
        }

        Result.success(Unit)

    } catch (e: SecurityException) {

        Result.failure(e)

    } catch (e: Exception) {

        Result.failure(e)
    }

    private fun WifiP2pDevice.toPeer(): P2pPeer {
        return P2pPeer(
            id = deviceAddress,
            name = deviceName.ifBlank {
                "Unknown Device"
            },
            transport = TransportType.WIFI_DIRECT
        )
    }
}