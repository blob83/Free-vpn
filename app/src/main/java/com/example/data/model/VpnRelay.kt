package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vpn_relays")
data class VpnRelay(
    @PrimaryKey val ip: String,
    val hostName: String,
    val score: Long,
    val pingMs: Int,
    val speedBps: Long,
    val countryLong: String,
    val countryShort: String,
    val numVpnSessions: Int,
    val uptimeMs: Long,
    val totalUsers: Int,
    val totalTrafficBytes: Long,
    val logType: String,
    val operator: String,
    val message: String,
    val ovpnBase64: String,
    val protocol: String,
    val port: Int,
    val cipher: String,
    val auth: String,
    val isFavorite: Boolean = false,
    val measuredPingMs: Int? = null,
    val isReachable: Boolean? = null,
    val lastProbedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val speedMbps: Double
        get() = speedBps / 1_000_000.0

    val effectivePingMs: Int?
        get() = measuredPingMs ?: pingMs.takeIf { it > 0 }

    val safeFileName: String
        get() {
            val cleanCountry = countryShort.uppercase().ifBlank { "VPN" }
            val cleanIp = ip.replace('.', '_')
            return "GlassGate_${cleanCountry}_${cleanIp}_${protocol.lowercase()}_$port.ovpn"
        }
}

data class OvpnDetails(
    val remoteHost: String,
    val port: Int,
    val protocol: String,
    val cipher: String,
    val auth: String,
    val dev: String,
    val rawConfig: String,
)

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class ProtocolFilter(val key: String) {
    ALL("all"),
    UDP("udp"),
    TCP("tcp");

    companion object {
        fun fromKey(key: String?): ProtocolFilter =
            entries.firstOrNull { it.key == key } ?: ALL
    }
}

enum class ServerSort(val label: String) {
    SCORE("Best Score"),
    PING("Lowest Ping"),
    SPEED("Fastest Speed"),
    COUNTRY("Country"),
}

sealed interface ProbeUiState {
    data object Idle : ProbeUiState
    data class Probing(val ip: String) : ProbeUiState
    data class Reachable(val ip: String, val rttMs: Int, val note: String) : ProbeUiState
    data class Unreachable(val ip: String, val reason: String) : ProbeUiState
}

sealed interface TunnelUiState {
    data object Disconnected : TunnelUiState
    data class Connecting(val ip: String, val country: String) : TunnelUiState
    data class Connected(
        val ip: String,
        val country: String,
        val protocolLabel: String,
        val sinceMs: Long,
    ) : TunnelUiState
    data class Disconnecting(val ip: String, val country: String) : TunnelUiState
    data class Error(val message: String) : TunnelUiState
}
