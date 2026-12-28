package com.example.data

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.GlassGateDatabase
import com.example.data.local.PreferencesStore
import com.example.data.local.VpnRelayDao
import com.example.data.model.ProtocolFilter
import com.example.data.model.ThemeMode
import com.example.data.model.VpnRelay
import com.example.data.remote.VpnGateApiClient
import com.example.data.util.NodeProbeResult
import com.example.data.util.NodeProber
import kotlinx.coroutines.flow.Flow

class VpnGateRepository(
    private val relayDao: VpnRelayDao,
    private val apiClient: VpnGateApiClient,
    private val preferencesStore: PreferencesStore,
) {
    val relaysFlow: Flow<List<VpnRelay>> = relayDao.observeAll()
    val preferencesFlow: Flow<AppPreferences> = preferencesStore.preferencesFlow

    suspend fun refreshFeed(): Result<Int> {
        val result = apiClient.fetchRelays()
        return result.map { fresh ->
            relayDao.replaceFeedPreservingUserData(fresh)
            preferencesStore.setLastSyncEpochMs(System.currentTimeMillis())
            fresh.size
        }
    }

    suspend fun getCachedCount(): Int = relayDao.count()

    suspend fun toggleFavorite(relay: VpnRelay) {
        relayDao.setFavorite(relay.ip, !relay.isFavorite)
    }

    suspend fun selectRelay(ip: String) {
        preferencesStore.setSelectedRelayIp(ip)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferencesStore.setThemeMode(mode)
    }

    suspend fun setPreferredProtocol(protocol: ProtocolFilter) {
        preferencesStore.setPreferredProtocol(protocol)
    }

    suspend fun probeRelay(relay: VpnRelay): NodeProbeResult {
        val result = NodeProber.probeSingle(relay)
        relayDao.updateProbe(
            ip = result.ip,
            pingMs = result.rttMs,
            reachable = result.reachable,
            probedAt = System.currentTimeMillis(),
        )
        return result
    }

    suspend fun probeTopRelays(relays: List<VpnRelay>): List<NodeProbeResult> {
        val results = NodeProber.probeBatch(relays)
        val now = System.currentTimeMillis()
        results.forEach { result ->
            relayDao.updateProbe(
                ip = result.ip,
                pingMs = result.rttMs,
                reachable = result.reachable,
                probedAt = now,
            )
        }
        return results
    }

    suspend fun clearCache() {
        relayDao.clearAll()
        preferencesStore.setLastSyncEpochMs(0L)
        preferencesStore.setSelectedRelayIp(null)
    }

    companion object {
        fun create(context: Context): VpnGateRepository {
            val db = GlassGateDatabase.getInstance(context)
            return VpnGateRepository(
                relayDao = db.relayDao(),
                apiClient = VpnGateApiClient.create(context),
                preferencesStore = PreferencesStore(context),
            )
        }
    }
}
