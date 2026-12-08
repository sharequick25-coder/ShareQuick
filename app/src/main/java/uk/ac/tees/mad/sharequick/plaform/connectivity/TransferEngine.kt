package uk.ac.tees.mad.sharequick.platform.connectivity

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import uk.ac.tees.mad.sharequick.hub.entity.TransferDirection
import uk.ac.tees.mad.sharequick.hub.entity.TransferProgress
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket

class TransferEngine {
    companion object {
        const val TRANSFER_PORT = 8899
        const val CHUNK_SIZE = 65536
    }

    private var activeSocket: Socket? = null
    private var serverSocket: ServerSocket? = null

    fun sendFile(context: Context, fileUri: Uri, hostAddress: String, totalBytes: Long): Flow<TransferProgress> = flow {
        val socket = Socket(hostAddress, TRANSFER_PORT).also { activeSocket = it }
        val output = socket.getOutputStream()
        val input = context.contentResolver.openInputStream(fileUri) ?: throw Exception("Cannot open file")
        var bytesSent = 0L
        val buffer = ByteArray(CHUNK_SIZE)
        val startTime = System.currentTimeMillis()
        try {
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                output.write(buffer, 0, bytesRead)
                bytesSent += bytesRead
                val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                emit(TransferProgress(bytesSent, totalBytes, (bytesSent * 1000L) / elapsed, TransferDirection.SEND))
            }
            output.flush()
        } finally { input.close(); socket.close(); activeSocket = null }
    }.flowOn(Dispatchers.IO)

    fun receiveFile(outputStream: OutputStream, totalBytes: Long): Flow<TransferProgress> = flow {
        val server = ServerSocket(TRANSFER_PORT).also { serverSocket = it }
        val socket = server.accept().also { activeSocket = it }
        server.close()
        val input = socket.getInputStream()
        var bytesReceived = 0L
        val buffer = ByteArray(CHUNK_SIZE)
        val startTime = System.currentTimeMillis()
        try {
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                bytesReceived += bytesRead
                val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                emit(TransferProgress(bytesReceived, totalBytes, (bytesReceived * 1000L) / elapsed, TransferDirection.RECEIVE))
            }
            outputStream.flush()
        } finally { outputStream.close(); socket.close(); activeSocket = null; serverSocket = null }
    }.flowOn(Dispatchers.IO)

    fun cancel() {
        try { activeSocket?.close() } catch (_: Exception) {}
        try { serverSocket?.close() } catch (_: Exception) {}
        activeSocket = null; serverSocket = null
    }
}