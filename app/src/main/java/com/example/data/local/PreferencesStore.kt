package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ProtocolFilter
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.glassGateDataStore by preferencesDataStore(name = "glassgate_prefs")

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val preferredProtocol: ProtocolFilter = ProtocolFilter.ALL,
    val selectedRelayIp: String? = null,
    val lastSyncEpochMs: Long = 0L,
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PREFERRED_PROTO = stringPreferencesKey("preferred_proto")
        val SELECTED_IP = stringPreferencesKey("selected_ip")
        val LAST_SYNC = longPreferencesKey("last_sync_epoch_ms")
    }

    val preferencesFlow: Flow<AppPreferences> = context.glassGateDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            preferredProtocol = ProtocolFilter.fromKey(prefs[Keys.PREFERRED_PROTO]),
            selectedRelayIp = prefs[Keys.SELECTED_IP],
            lastSyncEpochMs = prefs[Keys.LAST_SYNC] ?: 0L,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.glassGateDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setPreferredProtocol(protocol: ProtocolFilter) {
        context.glassGateDataStore.edit { it[Keys.PREFERRED_PROTO] = protocol.key }
    }

    suspend fun setSelectedRelayIp(ip: String?) {
        context.glassGateDataStore.edit {
            if (ip == null) it.remove(Keys.SELECTED_IP) else it[Keys.SELECTED_IP] = ip
        }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        context.glassGateDataStore.edit { it[Keys.LAST_SYNC] = epochMs }
    }
}
