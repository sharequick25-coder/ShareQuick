package uk.ac.tees.mad.sharequick.platform.connectivity

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import uk.ac.tees.mad.sharequick.hub.entity.TransferDirection
import uk.ac.tees.mad.sharequick.hub.entity.TransferProgress
import java.util.UUID

class BluetoothTransferEngine(private val context: Context) {

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val CHUNK_SIZE = 65536
    }

    private val adapter: BluetoothAdapter? get() =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var activeSocket: BluetoothSocket? = null

    fun sendViaBluetooth(deviceAddress: String, fileBytes: ByteArray, totalBytes: Long): Flow<TransferProgress> = flow {
        val device = try { adapter?.getRemoteDevice(deviceAddress) } catch (_: SecurityException) { null }
            ?: throw Exception("Bluetooth device not found")
        val socket = try { device.createRfcommSocketToServiceRecord(SPP_UUID) } catch (_: SecurityException) { throw Exception("BT permission denied") }
        activeSocket = socket
        try { socket.connect() } catch (_: SecurityException) { throw Exception("BT connect permission denied") }
        val output = socket.outputStream
        var bytesSent = 0L
        val startTime = System.currentTimeMillis()
        fileBytes.toList().chunked(CHUNK_SIZE).forEach { chunk ->
            val bytes = chunk.toByteArray()
            output.write(bytes)
            bytesSent += bytes.size
            val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            emit(TransferProgress(bytesSent, totalBytes, (bytesSent * 1000L) / elapsed, TransferDirection.SEND))
        }
        output.flush()
        socket.close()
        activeSocket = null
    }.flowOn(Dispatchers.IO)

    fun receiveViaBluetooth(totalBytes: Long): Flow<Pair<TransferProgress, ByteArray?>> = flow {
        val serverSocket = try {
            adapter?.listenUsingRfcommWithServiceRecord("ShareQuick", SPP_UUID)
        } catch (_: SecurityException) { throw Exception("BT permission denied") }
            ?: throw Exception("Bluetooth not available")
        val socket = serverSocket.accept()
        activeSocket = socket
        serverSocket.close()
        val input = socket.inputStream
        val outputBuffer = java.io.ByteArrayOutputStream()
        var bytesReceived = 0L
        val buffer = ByteArray(CHUNK_SIZE)
        val startTime = System.currentTimeMillis()
        var bytesRead: Int
        while (input.read(buffer).also { bytesRead = it } != -1) {
            outputBuffer.write(buffer, 0, bytesRead)
            bytesReceived += bytesRead
            val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            emit(Pair(TransferProgress(bytesReceived, totalBytes, (bytesReceived * 1000L) / elapsed, TransferDirection.RECEIVE), null))
        }
        socket.close()
        activeSocket = null
        emit(Pair(TransferProgress(bytesReceived, totalBytes, 0L, TransferDirection.RECEIVE), outputBuffer.toByteArray()))
    }.flowOn(Dispatchers.IO)

    fun cancel() { try { activeSocket?.close() } catch (_: Exception) {}; activeSocket = null }
}