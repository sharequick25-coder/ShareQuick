package uk.ac.tees.mad.sharequick.hub.entity

import kotlinx.serialization.Serializable

@Serializable
data class SqUser(val id: String, val email: String, val displayName: String)

@Serializable
data class FilePayload(val name: String, val sizeBytes: Long, val mimeType: String, val uriString: String) {
    fun formattedSize(): String = when {
        sizeBytes < 1024 -> "$sizeBytes B"
        sizeBytes < 1024 * 1024 -> "${sizeBytes / 1024} KB"
        sizeBytes < 1024 * 1024 * 1024 -> "${sizeBytes / (1024 * 1024)} MB"
        else -> "${sizeBytes / (1024 * 1024 * 1024)} GB"
    }
}

@Serializable
data class P2pPeer(val id: String, val name: String, val transport: TransportType, val signalStrength: Int = 0)

enum class TransportType { WIFI_DIRECT, BLUETOOTH, HOTSPOT }

enum class TransferRole { SENDER, RECEIVER }

@Serializable
data class TransferProgress(val bytesTransferred: Long, val totalBytes: Long, val speedBps: Long, val direction: TransferDirection) {
    val percentage: Int get() = if (totalBytes == 0L) 0 else ((bytesTransferred * 100) / totalBytes).toInt()
    fun formattedSpeed(): String = when {
        speedBps < 1024 -> "$speedBps B/s"
        speedBps < 1024 * 1024 -> "${speedBps / 1024} KB/s"
        else -> "${speedBps / (1024 * 1024)} MB/s"
    }
}

enum class TransferDirection { SEND, RECEIVE }

@Serializable
data class LocalTransferRecord(
    val id: String, val fileName: String, val sizeBytes: Long,
    val direction: TransferDirection, val timestampMs: Long,
    val peerId: String, val peerName: String, val success: Boolean
)