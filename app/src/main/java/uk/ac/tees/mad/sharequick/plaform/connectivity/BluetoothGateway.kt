package uk.ac.tees.mad.sharequick.platform.connectivity

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import uk.ac.tees.mad.sharequick.hub.entity.P2pPeer
import uk.ac.tees.mad.sharequick.hub.entity.TransportType
import uk.ac.tees.mad.sharequick.hub.port.ConnectivityPort

class BluetoothGateway(private val context: Context) : ConnectivityPort {

    private val adapter: BluetoothAdapter? get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    override fun discoverPeers(): Flow<List<P2pPeer>> = callbackFlow {
        val bt = adapter ?: run { trySend(emptyList()); close(); return@callbackFlow }
        val discovered = mutableMapOf<String, P2pPeer>()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                        device?.let {
                            val peer = it.toPeer(rssi)
                            discovered[peer.id] = peer
                            trySend(discovered.values.toList())
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> try { bt.startDiscovery() } catch (_: SecurityException) {}
                }
            }
        }

        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        })
        try { bt.startDiscovery() } catch (_: SecurityException) {}

        awaitClose {
            try { bt.cancelDiscovery() } catch (_: SecurityException) {}
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }

    override suspend fun connect(peer: P2pPeer): Result<Unit> = Result.success(Unit)
    override suspend fun disconnect(): Result<Unit> = Result.success(Unit)

    private fun BluetoothDevice.toPeer(rssi: Int) = P2pPeer(
        id = try { address } catch (_: SecurityException) { "" },
        name = try { name ?: "BT Device" } catch (_: SecurityException) { "BT Device" },
        transport = TransportType.BLUETOOTH,
        signalStrength = rssi
    )
}