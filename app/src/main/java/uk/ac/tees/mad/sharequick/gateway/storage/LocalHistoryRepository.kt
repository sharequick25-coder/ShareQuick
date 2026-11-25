package uk.ac.tees.mad.sharequick.gateway.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import uk.ac.tees.mad.sharequick.hub.entity.LocalTransferRecord
import uk.ac.tees.mad.sharequick.hub.port.HistoryPort

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(name = "sq_transfer_history")

class LocalHistoryRepository(private val context: Context) : HistoryPort {

    private val historyKey = stringPreferencesKey("transfer_records")

    override fun historyFlow(): Flow<List<LocalTransferRecord>> = context.historyDataStore.data.map { prefs ->
        try { Json.decodeFromString(prefs[historyKey] ?: return@map emptyList()) } catch (e: Exception) { emptyList() }
    }

    override suspend fun appendRecord(record: LocalTransferRecord) {
        context.historyDataStore.edit { prefs ->
            val current = try { Json.decodeFromString<List<LocalTransferRecord>>(prefs[historyKey] ?: "[]") } catch (e: Exception) { emptyList() }
            prefs[historyKey] = Json.encodeToString((listOf(record) + current).take(50))
        }
    }

    override suspend fun clearAll() {
        context.historyDataStore.edit { it.remove(historyKey) }
    }
}