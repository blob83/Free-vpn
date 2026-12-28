package com.example.data.vpn

import android.content.Context
import android.net.VpnService
import com.example.data.model.TunnelUiState
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import com.tim.basevpn.vpn.api.VpnClientApiHandle
import com.tim.basevpn.vpn.api.VpnClients
import com.tim.basevpn.vpn.api.VpnConfig
import com.tim.basevpn.vpn.api.VpnState
import com.tim.openvpn.OpenVpnProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class InAppVpnController(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var handle: VpnClientApiHandle? = null
    private var observeJob: Job? = null

    private val _tunnelState = MutableStateFlow<TunnelUiState>(TunnelUiState.Disconnected)
    val tunnelState: StateFlow<TunnelUiState> = _tunnelState.asStateFlow()

    @Volatile
    private var activeRelayIp: String? = null

    @Volatile
    private var activeCountry: String? = null

    @Volatile
    private var activeProtocolLabel: String? = null

    init {
        ensureClient()
    }

    private fun ensureClient(): VpnClientApiHandle? {
        handle?.let { return it }
        return try {
            val created = VpnClients.createAppScoped(appContext, OpenVpnProtocol.descriptor)
            handle = created
            observeJob?.cancel()
            observeJob = scope.launch {
                created.api.observeState().collect { vpnState ->
                    _tunnelState.value = mapState(vpnState)
                }
            }
            created
        } catch (t: Throwable) {
            _tunnelState.value = TunnelUiState.Error(t.message ?: "OpenVPN engine unavailable")
            null
        }
    }

    private fun mapState(state: VpnState): TunnelUiState {
        val ip = activeRelayIp
        val country = activeCountry
        val proto = activeProtocolLabel
        return when (state.status) {
            VpnState.Status.CONNECTING, VpnState.Status.CONNECTING_IPC -> TunnelUiState.Connecting(
                ip = ip ?: "",
                country = country ?: "VPN Relay",
            )
            VpnState.Status.CONNECTED -> TunnelUiState.Connected(
                ip = ip ?: "",
                country = country ?: "VPN Relay",
                protocolLabel = proto ?: "OpenVPN",
                sinceMs = if (state.sinceMs > 0L) state.sinceMs else System.currentTimeMillis(),
            )
            VpnState.Status.DISCONNECTING -> TunnelUiState.Disconnecting(
                ip = ip ?: "",
                country = country ?: "VPN Relay",
            )
            VpnState.Status.DISCONNECTED -> {
                if (state.startBlockedReason != null) {
                    TunnelUiState.Error(state.startBlockedReason ?: "Connection blocked")
                } else {
                    TunnelUiState.Disconnected
                }
            }
        }
    }

    fun prepareConsentIntent(context: Context) = VpnService.prepare(context)

    suspend fun connect(relay: VpnRelay): Result<Unit> = runCatching {
        val rawConfig = OvpnParser.decodeBase64(relay.ovpnBase64)
        require(rawConfig.isNotBlank()) { "Relay OpenVPN config is empty" }
        val tunedConfig = prepareConfigForOpenVpn3(rawConfig)

        activeRelayIp = relay.ip
        activeCountry = relay.countryLong.ifBlank { relay.countryShort }
        activeProtocolLabel = "${relay.protocol}:${relay.port}"
        _tunnelState.value = TunnelUiState.Connecting(
            ip = relay.ip,
            country = activeCountry ?: "VPN Relay",
        )

        val apiHandle = ensureClient() ?: error("Failed to initialize embedded OpenVPN client")
        apiHandle.api.connect(VpnConfig(tunedConfig), "user_connect")
    }.onFailure { err ->
        _tunnelState.value = TunnelUiState.Error(err.message ?: "Failed to start OpenVPN tunnel")
    }

    suspend fun disconnect(): Result<Unit> = runCatching {
        _tunnelState.value = TunnelUiState.Disconnecting(
            ip = activeRelayIp ?: "",
            country = activeCountry ?: "VPN Relay",
        )
        handle?.api?.disconnect("user_disconnect")
        Unit
    }.onFailure { err ->
        _tunnelState.value = TunnelUiState.Error(err.message ?: "Failed to disconnect tunnel")
    }

    private fun prepareConfigForOpenVpn3(raw: String): String {
        val normalized = raw.replace("\r\n", "\n")
        val builder = StringBuilder(normalized.length + 128)
        builder.append(normalized)
        if (!normalized.endsWith("\n")) builder.append('\n')
        // VPNGate community relays often negotiate AES-128-CBC; ensure OpenVPN 3 allows it as fallback
        if (!normalized.contains("data-ciphers-fallback", ignoreCase = true) &&
            normalized.contains("AES-128-CBC", ignoreCase = true)
        ) {
            builder.append("data-ciphers AES-256-GCM:AES-128-GCM:CHACHA20-POLY1305:AES-128-CBC\n")
            builder.append("data-ciphers-fallback AES-128-CBC\n")
        }
        return builder.toString()
    }

    fun close() {
        observeJob?.cancel()
        runCatching { handle?.close() }
        handle = null
        scope.cancel()
    }
}
