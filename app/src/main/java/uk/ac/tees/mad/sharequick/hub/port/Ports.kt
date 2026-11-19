package uk.ac.tees.mad.sharequick.hub.port


import kotlinx.coroutines.flow.Flow
import uk.ac.tees.mad.sharequick.hub.entity.*

interface AuthPort {
    suspend fun signIn(email: String, password: String): Result<SqUser>
    suspend fun register(email: String, password: String, displayName: String): Result<SqUser>
    suspend fun signOut(): Result<Unit>
    fun sessionFlow(): Flow<SqUser?>
    suspend fun currentUser(): SqUser?
}

interface FilePort {
    suspend fun saveToDownloads(payload: FilePayload, bytes: ByteArray): Result<String>
}

interface ConnectivityPort {
    fun discoverPeers(): Flow<List<P2pPeer>>
    suspend fun connect(peer: P2pPeer): Result<Unit>
    suspend fun disconnect(): Result<Unit>
}

interface HistoryPort {
    fun historyFlow(): Flow<List<LocalTransferRecord>>
    suspend fun appendRecord(record: LocalTransferRecord)
    suspend fun clearAll()
}