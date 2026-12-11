package uk.ac.tees.mad.sharequick.platform.connectivity

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeoutOrNull
import uk.ac.tees.mad.sharequick.hub.entity.TransferDirection
import uk.ac.tees.mad.sharequick.hub.entity.TransferProgress
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.util.UUID

private const val TAG = "BT_TRANSFER"

sealed class BtReceiveEvent {
    data class HeaderReceived(val fileName: String, val totalBytes: Long) : BtReceiveEvent()
    data class Progress(val progress: TransferProgress) : BtReceiveEvent()
    data class Completed(val bytes: ByteArray) : BtReceiveEvent()
}

class BluetoothTransferEngine(private val context: Context) {

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val CHUNK_SIZE = 65536
        const val CONNECTION_TIMEOUT_MS = 30_000L

        // How long the receiver waits for the first byte after connect.
        // The sender needs time to finish connect() and call writeInt().
        // 3 seconds is safe for all BT stacks we've seen.
        const val HEADER_READ_DELAY_MS = 3_000L
    }

    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE)
                as? BluetoothManager)?.adapter

    @Volatile private var activeSocket: BluetoothSocket? = null
    @Volatile private var serverSocket: BluetoothServerSocket? = null
    @Volatile private var cancelled = false

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun safeDeviceName(device: BluetoothDevice?): String {
        return try { device?.name ?: "Unknown" } catch (_: SecurityException) { "Unknown" }
    }

    // =========================================================
    // SENDER
    // =========================================================

    fun sendViaBluetooth(
        fileInputStream: InputStream,
        fileName: String,
        totalBytes: Long,
        deviceAddress: String
    ): Flow<TransferProgress> = flow {

        cancelled = false

        if (!hasBluetoothConnectPermission())
            throw Exception("Bluetooth CONNECT permission not granted")
        if (adapter?.isEnabled != true)
            throw Exception("Bluetooth is disabled")

        val device = try {
            adapter?.getRemoteDevice(deviceAddress)
        } catch (e: SecurityException) {
            throw Exception("Bluetooth permission denied", e)
        } ?: throw Exception("Device not found: $deviceAddress")

        var socket: BluetoothSocket? = null
        try {
            try {
                adapter?.cancelDiscovery()
                delay(300)
            } catch (_: Exception) {}

            Log.d(TAG, "Sender: Connecting to ${safeDeviceName(device)}")
            socket = createConnectedSocket(device)
            activeSocket = socket
            Log.d(TAG, "Sender: Connected")

            val out = DataOutputStream(socket.outputStream)

            // Write header atomically then flush once
            val nameBytes = fileName.toByteArray(Charsets.UTF_8)
            out.writeInt(nameBytes.size)
            out.write(nameBytes)
            out.writeLong(totalBytes)
            out.flush()
            Log.d(TAG, "Sender: Header sent — '$fileName' $totalBytes bytes")

            val buffer = ByteArray(CHUNK_SIZE)
            var bytesSent = 0L
            val startTime = System.currentTimeMillis()
            var bytesRead: Int

            while (fileInputStream.read(buffer).also { bytesRead = it } != -1) {
                if (cancelled) throw Exception("Transfer cancelled")
                out.write(buffer, 0, bytesRead)
                out.flush()
                bytesSent += bytesRead
                val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                emit(TransferProgress(bytesSent, totalBytes, bytesSent * 1000L / elapsed, TransferDirection.SEND))
            }

            out.flush()
            // Hold open until receiver has drained the last TCP segment
            delay(1500)
            Log.d(TAG, "Sender: Complete — $bytesSent bytes")

        } catch (e: Exception) {
            Log.e(TAG, "Sender error: ${e.message}", e)
            throw e
        } finally {
            try { fileInputStream.close() } catch (_: Exception) {}
            try { socket?.close() } catch (_: Exception) {}
            activeSocket = null
        }

    }.flowOn(Dispatchers.IO)

    // =========================================================
    // RECEIVER
    // =========================================================

    fun receiveViaBluetooth(): Flow<BtReceiveEvent> = flow {

        cancelled = false

        if (!hasBluetoothConnectPermission())
            throw Exception("Bluetooth CONNECT permission not granted")
        if (adapter?.isEnabled != true)
            throw Exception("Bluetooth is disabled")

        val srvSocket = try {
            adapter?.listenUsingRfcommWithServiceRecord("ShareQuick", SPP_UUID)
        } catch (e: SecurityException) {
            throw Exception("Bluetooth permission denied", e)
        } ?: throw Exception("Could not create server socket")

        serverSocket = srvSocket
        var clientSocket: BluetoothSocket? = null

        try {
            Log.d(TAG, "Receiver: Waiting for connection...")

            clientSocket = withTimeoutOrNull(CONNECTION_TIMEOUT_MS) {
                try { srvSocket.accept() }
                catch (e: SecurityException) { throw Exception("BT permission denied", e) }
            } ?: throw Exception("Connection timeout — sender did not connect within 30 s")

            activeSocket = clientSocket

            val remoteDevice = try { clientSocket.remoteDevice } catch (_: SecurityException) { null }
            Log.d(TAG, "Receiver: Connected to ${safeDeviceName(remoteDevice)}")

            // CRITICAL: Give the sender time to call writeInt() after connect() returns.
            // Without this delay, readInt() fires before the sender's 4 header bytes
            // have arrived in the socket buffer, returning -1 (EOF).
            // The sender needs ~200-500ms after connect() to write the header.
            // We wait 3 s to be safe across all BT stack implementations.
            Log.d(TAG, "Receiver: Waiting for header bytes...")
            delay(HEADER_READ_DELAY_MS)

            if (cancelled) throw Exception("Transfer cancelled")

            val input = DataInputStream(clientSocket.inputStream)
            val outputBuffer = ByteArrayOutputStream()

            // =================================================
            // READ HEADER
            // =================================================
            Log.d(TAG, "Receiver: Reading header")

            val nameLength: Int = try {
                input.readInt()
            } catch (e: EOFException) {
                throw Exception("Sender disconnected before sending data")
            } catch (e: Exception) {
                throw Exception("Lost connection reading header: ${e.message}")
            }

            if (nameLength !in 1..4096)
                throw Exception("Corrupt header — invalid filename length: $nameLength")

            val nameBytes = ByteArray(nameLength)
            try { input.readFully(nameBytes) }
            catch (e: Exception) { throw Exception("Lost connection reading filename: ${e.message}") }

            val fileName = String(nameBytes, Charsets.UTF_8)

            val totalBytes: Long = try { input.readLong() }
            catch (e: Exception) { throw Exception("Lost connection reading file size: ${e.message}") }

            if (totalBytes <= 0) throw Exception("Invalid file size: $totalBytes")

            emit(BtReceiveEvent.HeaderReceived(fileName, totalBytes))
            Log.d(TAG, "Receiver: Header OK — $fileName $totalBytes bytes")

            // =================================================
            // RECEIVE DATA
            // =================================================
            val buffer = ByteArray(CHUNK_SIZE)
            var bytesReceived = 0L
            val startTime = System.currentTimeMillis()

            while (bytesReceived < totalBytes) {
                if (cancelled) throw Exception("Transfer cancelled")
                val remaining = (totalBytes - bytesReceived).coerceAtMost(buffer.size.toLong()).toInt()
                val n = input.read(buffer, 0, remaining)
                if (n == -1) throw Exception("Sender closed early — got $bytesReceived / $totalBytes bytes")
                outputBuffer.write(buffer, 0, n)
                bytesReceived += n
                val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                emit(BtReceiveEvent.Progress(
                    TransferProgress(bytesReceived, totalBytes, bytesReceived * 1000L / elapsed, TransferDirection.RECEIVE)
                ))
            }

            Log.d(TAG, "Receiver: Complete — $bytesReceived bytes")
            emit(BtReceiveEvent.Completed(outputBuffer.toByteArray()))

        } catch (e: Exception) {
            Log.e(TAG, "Receiver error: ${e.message}", e)
            throw e
        } finally {
            try { clientSocket?.close() } catch (_: Exception) {}
            try { srvSocket.close() } catch (_: Exception) {}
            serverSocket = null
            activeSocket = null
        }

    }.flowOn(Dispatchers.IO)

    // =========================================================
    // CONNECTION
    // =========================================================

    private fun createConnectedSocket(device: BluetoothDevice): BluetoothSocket {
        // Try insecure first — bypasses SDP cache issues on repeat connections
        try {
            Log.d(TAG, "Trying insecure RFCOMM")
            val s = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            s.connect()
            Log.d(TAG, "Insecure RFCOMM connected")
            return s
        } catch (e: Exception) {
            Log.w(TAG, "Insecure RFCOMM failed: ${e.message}")
        }

        // Fallback: secure RFCOMM
        try {
            Log.d(TAG, "Trying secure RFCOMM")
            val s = device.createRfcommSocketToServiceRecord(SPP_UUID)
            s.connect()
            Log.d(TAG, "Secure RFCOMM connected")
            return s
        } catch (e: Exception) {
            Log.w(TAG, "Secure RFCOMM failed: ${e.message}")
        }

        throw Exception(
            "Could not connect to ${safeDeviceName(device)}. " +
                    "Ensure the device is paired, in range, and the receiver screen is open."
        )
    }

    // =========================================================
    // CANCEL
    // =========================================================

    fun cancel() {
        cancelled = true
        try { activeSocket?.close() } catch (_: Exception) {}
        try { serverSocket?.close() } catch (_: Exception) {}
        activeSocket = null
        serverSocket = null
        Log.d(TAG, "Transfer cancelled")
    }
}