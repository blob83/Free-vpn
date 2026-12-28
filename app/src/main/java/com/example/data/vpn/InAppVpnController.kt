package com.example.data.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.example.data.model.TunnelUiState
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import com.tim.basevpn.vpn.api.VpnClientApiHandle
import com.tim.basevpn.vpn.api.VpnClients
import com.tim.basevpn.vpn.api.VpnConfig
import com.tim.basevpn.vpn.api.VpnState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class InAppVpnController(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var handle: VpnClientApiHandle? = null
    private var observeJob: Job? = null

    private val _tunnelState = MutableStateFlow<TunnelUiState>(TunnelUiState.Disconnected)
    val tunnelState: StateFlow<TunnelUiState> = _tunnelState.asStateFlow()

    private val _tunnelLogs = MutableStateFlow<List<String>>(emptyList())
    val tunnelLogs: StateFlow<List<String>> = _tunnelLogs.asStateFlow()

    @Volatile
    private var activeRelayIp: String? = null

    @Volatile
    private var activeCountry: String? = null

    @Volatile
    private var activeProtocolLabel: String? = null

    @Volatile
    private var lastDiagnosticError: String? = null

    @Volatile
    private var userRequestedDisconnect: Boolean = false

    private val diagnosticReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != GlassGateVpnProtocol.ACTION_DIAGNOSTIC) return
            val kind = intent.getStringExtra(GlassGateVpnProtocol.EXTRA_KIND) ?: return
            val msg = intent.getStringExtra(GlassGateVpnProtocol.EXTRA_MESSAGE) ?: return
            if (kind == GlassGateVpnProtocol.KIND_ERROR) {
                lastDiagnosticError = msg
                appendLog("ERROR: $msg")
                if (!userRequestedDisconnect) {
                    _tunnelState.value = TunnelUiState.Error(msg)
                }
            } else {
                appendLog(msg)
            }
        }
    }

    init {
        ContextCompat.registerReceiver(
            appContext,
            diagnosticReceiver,
            IntentFilter(GlassGateVpnProtocol.ACTION_DIAGNOSTIC),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ensureClient()
    }

    private fun appendLog(line: String) {
        _tunnelLogs.update { prev ->
            (prev + line).takeLast(60)
        }
    }

    private fun ensureClient(): VpnClientApiHandle? {
        handle?.let { return it }
        return try {
            val created = VpnClients.createAppScoped(appContext, GlassGateVpnProtocol.descriptor)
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
            VpnState.Status.CONNECTED -> {
                lastDiagnosticError = null
                TunnelUiState.Connected(
                    ip = ip ?: "",
                    country = country ?: "VPN Relay",
                    protocolLabel = proto ?: "OpenVPN",
                    sinceMs = if (state.sinceMs > 0L) state.sinceMs else System.currentTimeMillis(),
                )
            }
            VpnState.Status.DISCONNECTING -> TunnelUiState.Disconnecting(
                ip = ip ?: "",
                country = country ?: "VPN Relay",
            )
            VpnState.Status.DISCONNECTED -> {
                val blocked = state.startBlockedReason
                val diagError = if (!userRequestedDisconnect) lastDiagnosticError else null
                when {
                    !blocked.isNullOrBlank() -> TunnelUiState.Error(blocked)
                    !diagError.isNullOrBlank() -> TunnelUiState.Error(diagError)
                    else -> TunnelUiState.Disconnected
                }
            }
        }
    }

    fun prepareConsentIntent(context: Context) = VpnService.prepare(context)

    suspend fun connect(relay: VpnRelay): Result<Unit> = runCatching {
        val rawConfig = OvpnParser.decodeBase64(relay.ovpnBase64)
        require(rawConfig.isNotBlank()) { "Relay OpenVPN config is empty" }
        val tunedConfig = prepareConfigForOpenVpn3(rawConfig)

        userRequestedDisconnect = false
        lastDiagnosticError = null
        _tunnelLogs.value = listOf("Connecting to ${relay.ip}:${relay.port} (${relay.protocol})…")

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
        val msg = err.message ?: "Failed to start OpenVPN tunnel"
        appendLog("ERROR: $msg")
        _tunnelState.value = TunnelUiState.Error(msg)
    }

    suspend fun disconnect(): Result<Unit> = runCatching {
        userRequestedDisconnect = true
        lastDiagnosticError = null
        appendLog("Disconnecting tunnel…")
        _tunnelState.value = TunnelUiState.Disconnecting(
            ip = activeRelayIp ?: "",
            country = activeCountry ?: "VPN Relay",
        )
        handle?.api?.disconnect("user_disconnect")
        Unit
    }.onFailure { err ->
        _tunnelState.value = TunnelUiState.Error(err.message ?: "Failed to disconnect tunnel")
    }

    fun close() {
        observeJob?.cancel()
        runCatching { appContext.unregisterReceiver(diagnosticReceiver) }
        runCatching { handle?.close() }
        handle = null
        scope.cancel()
    }

    companion object {
        internal fun prepareConfigForOpenVpn3(raw: String): String {
            val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
            val lines = normalized.lines()

            var hasDataCiphers = false
            var legacyCipher: String? = null
            var inInlineBlock = false

            val out = StringBuilder(normalized.length + 96)
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.startsWith("</")) {
                    inInlineBlock = false
                    out.append(line).append('\n')
                    continue
                }
                if (trimmed.startsWith("<") && trimmed.endsWith(">")) {
                    inInlineBlock = true
                    out.append(line).append('\n')
                    continue
                }
                if (inInlineBlock) {
                    out.append(line).append('\n')
                    continue
                }
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) {
                    continue
                }

                val lower = trimmed.lowercase()
                // Strip Windows-specific directives unsupported by OpenVPN 3 on Android
                if (lower.startsWith("route-method ") ||
                    lower == "block-outside-dns" ||
                    lower == "register-dns" ||
                    lower.startsWith("win-sys ")
                ) {
                    continue
                }

                if (lower.startsWith("data-ciphers ") || lower.startsWith("ncp-ciphers ")) {
                    hasDataCiphers = true
                } else if (lower.startsWith("cipher ")) {
                    legacyCipher = trimmed.substringAfter(' ').trim()
                }
                out.append(trimmed).append('\n')
            }

            if (!hasDataCiphers && !legacyCipher.isNullOrBlank()) {
                out.append("data-ciphers AES-256-GCM:AES-128-GCM:CHACHA20-POLY1305:")
                    .append(legacyCipher)
                    .append('\n')
            }
            return out.toString()
        }
    }
}
