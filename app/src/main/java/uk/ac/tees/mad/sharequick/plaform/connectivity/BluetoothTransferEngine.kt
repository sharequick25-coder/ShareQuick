package uk.ac.tees.mad.sharequick.platform.connectivity

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import uk.ac.tees.mad.sharequick.hub.entity.TransferDirection
import uk.ac.tees.mad.sharequick.hub.entity.TransferProgress
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

sealed class BtReceiveEvent {
    data class HeaderReceived(val fileName: String, val totalBytes: Long) : BtReceiveEvent()
    data class Progress(val progress: TransferProgress) : BtReceiveEvent()
    data class Completed(val bytes: ByteArray) : BtReceiveEvent()
}

class BluetoothTransferEngine(private val context: Context) {

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val CHUNK_SIZE = 65536
    }

    private val adapter: BluetoothAdapter? get() =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var activeSocket: BluetoothSocket? = null
    private var serverSocket: BluetoothServerSocket? = null

    // ✅ Streams from URI — no full-file readBytes() into RAM
    fun sendViaBluetooth(
        fileUri: Uri,
        fileName: String,
        totalBytes: Long,
        deviceAddress: String
    ): Flow<TransferProgress> = flow {
        val device = try {
            adapter?.getRemoteDevice(deviceAddress)
        } catch (_: SecurityException) { null }
            ?: throw Exception("Device not found: $deviceAddress")

        // ✅ Cancel discovery before connecting — active discovery blocks RFCOMM
        try { adapter?.cancelDiscovery() } catch (_: SecurityException) {}

        val socket = try {
            device.createRfcommSocketToServiceRecord(SPP_UUID)
        } catch (_: SecurityException) {
            throw Exception("Bluetooth permission denied")
        }
        activeSocket = socket

        try {
            socket.connect()
        } catch (e: Exception) {
            socket.close()
            activeSocket = null
            throw Exception("Could not connect to receiver. Make sure receiver tapped 'Wait to Receive' first. (${e.message})")
        }

        val out = DataOutputStream(socket.outputStream.buffered())
        val fileInput = context.contentResolver.openInputStream(fileUri)
            ?: throw Exception("Cannot open file")

        // ✅ Header: write filename length, filename bytes, then file size
        val nameBytes = fileName.toByteArray(Charsets.UTF_8)
        out.writeInt(nameBytes.size)
        out.write(nameBytes)
        out.writeLong(totalBytes)
        out.flush()

        var bytesSent = 0L
        val buffer = ByteArray(CHUNK_SIZE)
        val startTime = System.currentTimeMillis()

        try {
            var bytesRead: Int
            while (fileInput.read(buffer).also { bytesRead = it } != -1) {
                out.write(buffer, 0, bytesRead)
                bytesSent += bytesRead
                val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                emit(TransferProgress(bytesSent, totalBytes, (bytesSent * 1000L) / elapsed, TransferDirection.SEND))
            }
            out.flush()
        } finally {
            fileInput.close()
            socket.close()
            activeSocket = null
        }
    }.flowOn(Dispatchers.IO)

    // ✅ Reads header first so receiver knows filename + size
    fun receiveViaBluetooth(): Flow<BtReceiveEvent> = flow {
        val srvSocket = try {
            adapter?.listenUsingRfcommWithServiceRecord("ShareQuick", SPP_UUID)
        } catch (_: SecurityException) {
            throw Exception("Bluetooth permission denied")
        } ?: throw Exception("Bluetooth not available")

        serverSocket = srvSocket
        val socket = srvSocket.accept()
        srvSocket.close()
        serverSocket = null
        activeSocket = socket

        val input = DataInputStream(socket.inputStream.buffered())
        val outputBuffer = java.io.ByteArrayOutputStream()

        // Read header
        val nameLength = input.readInt()
        val nameBytes = ByteArray(nameLength)
        input.readFully(nameBytes)
        val fileName = String(nameBytes, Charsets.UTF_8)
        val totalBytes = input.readLong()

        emit(BtReceiveEvent.HeaderReceived(fileName = fileName, totalBytes = totalBytes))

        var bytesReceived = 0L
        val buffer = ByteArray(CHUNK_SIZE)
        val startTime = System.currentTimeMillis()

        try {
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                outputBuffer.write(buffer, 0, bytesRead)
                bytesReceived += bytesRead
                val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                emit(BtReceiveEvent.Progress(TransferProgress(bytesReceived, totalBytes, (bytesReceived * 1000L) / elapsed, TransferDirection.RECEIVE)))
            }
        } finally {
            socket.close()
            activeSocket = null
        }

        emit(BtReceiveEvent.Completed(outputBuffer.toByteArray()))
    }.flowOn(Dispatchers.IO)

    fun cancel() {
        try { activeSocket?.close() } catch (_: Exception) {}
        try { serverSocket?.close() } catch (_: Exception) {}
        activeSocket = null
        serverSocket = null
    }
}