package uk.ac.tees.mad.sharequick.platform.connectivity

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import uk.ac.tees.mad.sharequick.hub.entity.P2pPeer
import uk.ac.tees.mad.sharequick.hub.entity.TransportType
import uk.ac.tees.mad.sharequick.hub.port.ConnectivityPort
import uk.ac.tees.mad.sharequick.platform.util.DeviceUtil

class BluetoothGateway(private val context: Context) : ConnectivityPort {

    private val adapter: BluetoothAdapter? get() =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    override fun discoverPeers(): Flow<List<P2pPeer>> {
        if (DeviceUtil.isEmulator()) return simulatedPeerFlow(TransportType.BLUETOOTH)
        return realDiscoverPeers()
    }

    private fun realDiscoverPeers(): Flow<List<P2pPeer>> = callbackFlow {
        val bt = adapter ?: run {
            trySend(emptyList())
            close(Exception("Bluetooth hardware not available"))
            return@callbackFlow
        }

        if (!bt.isEnabled) {
            trySend(emptyList())
            close(Exception("Bluetooth is turned off — enable it in device Settings"))
            return@callbackFlow
        }

        if (!hasBluetoothScanPermission()) {
            trySend(emptyList())
            close(Exception("Bluetooth scan permission not granted"))
            return@callbackFlow
        }

        val discovered = mutableMapOf<String, P2pPeer>()

        // Immediately surface already-paired devices
        try {
            bt.bondedDevices?.forEach { device ->
                val peer = device.toPeer(-50)
                if (peer.id.isNotBlank()) discovered[peer.id] = peer
            }
            if (discovered.isNotEmpty()) trySend(discovered.values.toList())
        } catch (_: SecurityException) {}

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        try {
                            val device: BluetoothDevice? =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                                } else {
                                    @Suppress("DEPRECATION")
                                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                                }
                            val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, (-70).toShort()).toInt()
                            device?.let {
                                val peer = it.toPeer(rssi)
                                if (peer.id.isNotBlank()) {
                                    discovered[peer.id] = peer
                                    trySend(discovered.values.sortedByDescending { p -> p.signalStrength })
                                }
                            }
                        } catch (_: SecurityException) {}
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        try { bt.startDiscovery() } catch (_: SecurityException) {}
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        try {
                            val device: BluetoothDevice? =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                                } else {
                                    @Suppress("DEPRECATION")
                                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                                }
                            device?.let {
                                val peer = it.toPeer(-50)
                                discovered[peer.id] = peer
                                trySend(discovered.values.toList())
                            }
                        } catch (_: SecurityException) {}
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        context.registerReceiver(receiver, filter)

        try { bt.startDiscovery() } catch (_: SecurityException) {}

        awaitClose {
            try { bt.cancelDiscovery() } catch (_: SecurityException) {}
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }

    override suspend fun connect(peer: P2pPeer): Result<Unit> = Result.success(Unit)
    override suspend fun disconnect(): Result<Unit> = Result.success(Unit)

    fun isBluetoothEnabled(): Boolean = DeviceUtil.isEmulator() || adapter?.isEnabled == true

    private fun hasBluetoothScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun BluetoothDevice.toPeer(rssi: Int): P2pPeer {
        val deviceName = try { name?.takeIf { it.isNotBlank() } ?: "BT Device" } catch (_: SecurityException) { "BT Device" }
        val deviceAddress = try { address ?: "" } catch (_: SecurityException) { "" }
        return P2pPeer(id = deviceAddress, name = deviceName, transport = TransportType.BLUETOOTH, signalStrength = rssi)
    }

    private fun simulatedPeerFlow(
        transport: TransportType
    ): Flow<List<P2pPeer>> = flow {

        emit(emptyList())

        delay(2000L)

        emit(
            listOf(
                P2pPeer(
                    "AA:BB:CC:DD:EE:01",
                    "[SIM] Pixel 8 Pro",
                    transport,
                    -45
                ),

                P2pPeer(
                    "AA:BB:CC:DD:EE:02",
                    "[SIM] Samsung S24",
                    transport,
                    -62
                ),

                P2pPeer(
                    "AA:BB:CC:DD:EE:03",
                    "[SIM] OnePlus 12",
                    transport,
                    -71
                )
            )
        )
    }
}