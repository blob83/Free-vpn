package com.example.data.vpn

import android.content.Intent
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.lifecycle.lifecycleScope
import com.tim.basevpn.vpn.platform.service.BaseVpnService
import com.tim.basevpn.vpn.platform.state.ConnectionState
import com.tim.openvpn.configuration.OpenVPNConfig
import com.tim.openvpn.model.CIDRIP
import com.tim.openvpn.utils.NetworkSpace
import com.tim.openvpn.utils.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.openvpn.ovpn3.ClientAPI_Config
import net.openvpn.ovpn3.ClientAPI_Event
import net.openvpn.ovpn3.ClientAPI_LogInfo
import net.openvpn.ovpn3.ClientAPI_OpenVPNClient
import net.openvpn.ovpn3.ClientAPI_OpenVPNClientHelper
import net.openvpn.ovpn3.ClientAPI_StringVec
import net.openvpn.ovpn3.DnsOptions
import java.net.Inet6Address
import java.net.InetAddress

class GlassGateVpnService : BaseVpnService<OpenVPNConfig>() {

    private var mtu: Int = 1500
    private val dnsList = mutableListOf<String>()
    private var domain: String? = null
    private val routesV4 = NetworkSpace()
    private val routesV6 = NetworkSpace()
    private var localIp: CIDRIP? = null
    private var localIpV6: String? = null

    @Volatile
    private var activeClient: GlassGateOpenVpn3Client? = null
    private var tunnelJob: Job? = null

    override fun socketRpcFileName(): String = GlassGateVpnProtocol.RPC_SOCKET_NAME

    override fun socketEventsFileName(): String = GlassGateVpnProtocol.EVENTS_SOCKET_NAME

    override fun wrapConfig(rawConfig: String): OpenVPNConfig {
        return OpenVPNConfig(configuration = rawConfig)
    }

    override fun startVpnConnection(data: OpenVPNConfig) {
        resetBuilderState()
        val rawConfig = data.configuration ?: data.buildConfig()
        val client = GlassGateOpenVpn3Client(this, rawConfig)
        activeClient = client

        tunnelJob?.cancel()
        tunnelJob = lifecycleScope.launch(Dispatchers.IO) {
            client.runTunnel()
        }
    }

    override suspend fun stopVpnConnection() {
        activeClient?.requestStop()
    }

    override fun onDestroy() {
        activeClient?.requestStop()
        tunnelJob?.cancel()
        tunnelJob = null
        activeClient = null
        super.onDestroy()
    }

    private fun resetBuilderState() {
        mtu = 1500
        dnsList.clear()
        domain = null
        routesV4.clear()
        routesV6.clear()
        localIp = null
        localIpV6 = null
    }

    internal fun setTunnelMtu(value: Int) {
        if (value > 0) mtu = value
    }

    internal fun addDnsServer(server: String) {
        if (server.isNotBlank() && !dnsList.contains(server)) {
            dnsList.add(server)
        }
    }

    internal fun setSearchDomain(value: String?) {
        if (!value.isNullOrBlank()) {
            domain = value
        }
    }

    internal fun setLocalIp(ip: CIDRIP) {
        localIp = ip
    }

    internal fun setLocalIpV6(cidr: String) {
        localIpV6 = cidr
    }

    internal fun addRouteV4(cidr: CIDRIP, include: Boolean) {
        routesV4.addIP(cidr, include)
    }

    internal fun addRouteV4Mask(dest: String, mask: String, gateway: String?, device: String?) {
        val prefixLen = netmaskToPrefixLen(mask)
        val network = CIDRIP(dest, prefixLen)
        val include = isAndroidTunDevice(device)
        if (prefixLen == 32 && mask != "255.255.255.255") {
            return
        }
        if (network.normalise()) {
            Log.w(TAG, "Normalized non-canonical route $dest/$mask -> ${network.ip}/${network.len}")
        }
        routesV4.addIP(network, include)
    }

    private fun netmaskToPrefixLen(mask: String): Int {
        val parts = mask.split('.')
        if (parts.size != 4) return 32
        var bits = 0
        for (part in parts) {
            val octet = part.toIntOrNull()?.coerceIn(0, 255) ?: return 32
            bits = (bits shl 8) or octet
        }
        return Integer.bitCount(bits)
    }

    internal fun addRouteV6(cidr: String, device: String?) {
        val parts = cidr.split('/')
        if (parts.size < 2) return
        val include = isAndroidTunDevice(device)
        try {
            val addr = InetAddress.getAllByName(parts[0]).firstOrNull() as? Inet6Address ?: return
            val prefix = parts[1].toInt()
            routesV6.addIPv6(addr, prefix, include)
        } catch (t: Throwable) {
            Log.w(TAG, "Skipping invalid IPv6 route $cidr: ${t.message}")
        }
    }

    internal fun getConnectivity(): ConnectivityManager {
        return getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    internal fun protectSocketFd(fd: Int): Boolean = protect(fd)

    internal fun publishState(state: ConnectionState) {
        updateState(state)
    }

    internal fun emitDiagnostic(kind: String, message: String) {
        val intent = Intent(GlassGateVpnProtocol.ACTION_DIAGNOSTIC).apply {
            setPackage(packageName)
            putExtra(GlassGateVpnProtocol.EXTRA_KIND, kind)
            putExtra(GlassGateVpnProtocol.EXTRA_MESSAGE, message)
        }
        runCatching { sendBroadcast(intent) }
    }

    internal fun onTunnelStopped(fatalError: String?) {
        if (!fatalError.isNullOrBlank()) {
            emitDiagnostic(GlassGateVpnProtocol.KIND_ERROR, fatalError)
        }
        updateState(ConnectionState.DISCONNECTED)
        tunnelJob = null
        activeClient = null
        runCatching { stopSelf() }
    }

    internal fun establishTun(): ParcelFileDescriptor? {
        val builder = Builder()

        localIp?.let { ip ->
            addLocalNetworksToRoutes()
            try {
                builder.addAddress(ip.ip, ip.len)
            } catch (e: IllegalArgumentException) {
                emitDiagnostic(GlassGateVpnProtocol.KIND_ERROR, "Invalid TUN IPv4 ${ip.ip}/${ip.len}: ${e.message}")
                return null
            }
        }

        localIpV6?.let { cidr ->
            val parts = cidr.split('/')
            if (parts.size >= 2) {
                try {
                    builder.addAddress(parts[0], parts[1].toInt())
                } catch (e: IllegalArgumentException) {
                    emitDiagnostic(GlassGateVpnProtocol.KIND_ERROR, "Invalid TUN IPv6 $cidr: ${e.message}")
                    return null
                }
            }
        }

        // Ensure DNS works even if a VPNGate server omits dhcp-option DNS
        val effectiveDns = if (dnsList.isNotEmpty()) dnsList.toList() else listOf("1.1.1.1", "8.8.8.8")
        for (dns in effectiveDns) {
            runCatching { builder.addDnsServer(dns) }
        }

        builder.setMtu(mtu)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            installRoutesExcluded(builder, routesV4)
            installRoutesExcluded(builder, routesV6)
        } else {
            val posV4 = routesV4.positiveIPList
            val posV6 = routesV6.positiveIPList
            installRoutesPositiveOnly(builder, posV4, posV6)
        }

        domain?.let { builder.addSearchDomain(it) }

        runCatching { builder.setUnderlyingNetworks(null) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }
        builder.setSession("GlassGate")

        return try {
            builder.establish() ?: run {
                emitDiagnostic(
                    GlassGateVpnProtocol.KIND_ERROR,
                    "Android VpnService.Builder.establish() returned null — check VPN permission",
                )
                null
            }
        } catch (t: Throwable) {
            emitDiagnostic(
                GlassGateVpnProtocol.KIND_ERROR,
                "Failed to open TUN interface: ${t.message ?: t::class.simpleName}",
            )
            null
        }
    }

    private fun addLocalNetworksToRoutes() {
        val localNets = runCatching {
            NetworkUtils.getLocalNetworks(getConnectivity(), false)
        }.getOrNull() ?: return

        for (net in localNets) {
            val parts = net.split('/')
            if (parts.size >= 2) {
                runCatching {
                    routesV4.addIP(CIDRIP(parts[0], parts[1].toInt()), false)
                }
            }
        }
    }

    private fun installRoutesExcluded(builder: VpnService.Builder, space: NetworkSpace) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        for (net in space.getNetworks(true)) {
            runCatching { builder.addRoute(net.prefix) }
                .onFailure { Log.w(TAG, "Skipped route $net: ${it.message}") }
        }
        for (net in space.getNetworks(false)) {
            runCatching { builder.excludeRoute(net.prefix) }
                .onFailure { Log.w(TAG, "Skipped excludeRoute $net: ${it.message}") }
        }
    }

    private fun installRoutesPositiveOnly(
        builder: VpnService.Builder,
        posV4: Collection<NetworkSpace.IpAddress>,
        posV6: Collection<NetworkSpace.IpAddress>,
    ) {
        val multicast = NetworkSpace.IpAddress(CIDRIP("224.0.0.0", 3), true)
        for (route in posV4) {
            if (!multicast.containsNet(route)) {
                runCatching { builder.addRoute(route.iPv4Address, route.networkMask) }
                    .onFailure { Log.w(TAG, "Skipped v4 route $route: ${it.message}") }
            }
        }
        for (route in posV6) {
            runCatching { builder.addRoute(route.iPv6Address, route.networkMask) }
                .onFailure { Log.w(TAG, "Skipped v6 route $route: ${it.message}") }
        }
    }

    private fun isAndroidTunDevice(device: String?): Boolean {
        return device != null && (device.startsWith("tun") || device == "(null)" || device == "vpnservice-tun")
    }

    companion object {
        private const val TAG = "GlassGateVpnService"
    }
}

private class GlassGateOpenVpn3Client(
    private val service: GlassGateVpnService,
    private val rawConfig: String,
) : ClientAPI_OpenVPNClient() {

    private val handlerThread = HandlerThread("GlassGateOvpn3").apply { start() }
    private val handler = Handler(handlerThread.looper)

    @Volatile
    private var lastFatalError: String? = null

    @Volatile
    private var connectedReached: Boolean = false

    fun runTunnel() {
        var stoppedByDisconnectEvent = false
        try {
            val apiConfig = ClientAPI_Config().apply {
                content = rawConfig
                tunPersist = true
                externalPkiAlias = "extpki"
                compressionMode = "asym"
                hwAddrOverride = runCatching {
                    NetworkUtils.getFakeMacAddrFromSAAID(service.contentResolver)
                }.getOrDefault("02:00:00:00:00:00")
                info = true
                allowLocalLanAccess = true
                retryOnAuthFailed = false
                connTimeout = 20
                // Required for VPNGate relays (SHA-1 signed client certs, AES-128-CBC, auth SHA1) on OpenSSL 3
                enableLegacyAlgorithms = true
                enableNonPreferredDCAlgorithms = true
                tlsCertProfileOverride = "insecure"
            }

            val eval = eval_config(apiConfig)
            if (eval.error) {
                val msg = "OpenVPN config error: ${eval.message}"
                Log.e(TAG, msg)
                lastFatalError = msg
                return
            }

            Log.d(TAG, ClientAPI_OpenVPNClientHelper.platform())
            service.emitDiagnostic(GlassGateVpnProtocol.KIND_LOG, "Evaluating OpenVPN 3 profile…")

            val status = connect()
            if (status.error) {
                val msg = buildString {
                    append(status.status.ifBlank { "OPENVPN_ERROR" })
                    if (status.message.isNotBlank()) {
                        append(": ")
                        append(status.message)
                    }
                }
                Log.e(TAG, "connect() failed: $msg")
                if (lastFatalError.isNullOrBlank()) {
                    lastFatalError = msg
                }
            }
            stoppedByDisconnectEvent = true
        } catch (t: Throwable) {
            val msg = "OpenVPN 3 exception: ${t.message ?: t::class.simpleName}"
            Log.e(TAG, msg, t)
            if (lastFatalError.isNullOrBlank()) {
                lastFatalError = msg
            }
        } finally {
            handlerThread.quitSafely()
            val errorToReport = if (connectedReached && stoppedByDisconnectEvent) lastFatalError else lastFatalError
            service.onTunnelStopped(errorToReport)
        }
    }

    fun requestStop() {
        handler.post {
            runCatching { super.stop() }
        }
    }

    override fun tun_builder_new(): Boolean = true

    override fun tun_builder_set_layer(layer: Int): Boolean = layer == 3

    override fun tun_builder_set_session_name(name: String): Boolean = true

    override fun tun_builder_set_remote_address(address: String, ipv6: Boolean): Boolean {
        service.setTunnelMtu(1500)
        return true
    }

    override fun tun_builder_set_mtu(mtu: Int): Boolean {
        service.setTunnelMtu(mtu)
        return true
    }

    override fun tun_builder_add_address(
        address: String,
        prefixLength: Int,
        gateway: String,
        ipv6: Boolean,
        net30: Boolean,
    ): Boolean {
        if (ipv6) {
            service.setLocalIpV6("$address/$prefixLength")
        } else {
            service.setLocalIp(CIDRIP(address, prefixLength))
        }
        return true
    }

    override fun tun_builder_set_dns_options(dns: DnsOptions): Boolean {
        runCatching {
            dns.servers?.values?.forEach { server ->
                server.addresses?.forEach { addr ->
                    val ip = addr.address
                    if (!ip.isNullOrBlank()) {
                        service.addDnsServer(ip)
                    }
                }
            }
            val firstDomain = dns.search_domains?.firstOrNull()?.domain
            if (!firstDomain.isNullOrBlank()) {
                service.setSearchDomain(firstDomain)
            }
        }.onFailure { t ->
            Log.w(TAG, "Failed to parse DnsOptions: ${t.message}")
        }
        return true
    }

    override fun tun_builder_add_route(
        address: String,
        prefixLength: Int,
        metric: Int,
        ipv6: Boolean,
    ): Boolean {
        if (address == "remote_host") return false
        if (ipv6) {
            service.addRouteV6("$address/$prefixLength", "tun")
        } else {
            service.addRouteV4(CIDRIP(address, prefixLength), true)
        }
        return true
    }

    override fun tun_builder_exclude_route(
        address: String,
        prefixLength: Int,
        metric: Int,
        ipv6: Boolean,
    ): Boolean {
        if (ipv6) {
            service.addRouteV6("$address/$prefixLength", "wifi0")
        } else {
            service.addRouteV4(CIDRIP(address, prefixLength), false)
        }
        return true
    }

    override fun tun_builder_reroute_gw(ipv4: Boolean, ipv6: Boolean, flags: Long): Boolean {
        if ((flags and 65536L) != 0L) return true
        if (ipv4) service.addRouteV4Mask("0.0.0.0", "0.0.0.0", "127.0.0.1", "vpnservice-tun")
        if (ipv6) service.addRouteV6("::/0", "vpnservice-tun")
        return true
    }

    override fun tun_builder_set_proxy_http(host: String, port: Int): Boolean = false

    override fun tun_builder_set_proxy_https(host: String, port: Int): Boolean = false

    override fun tun_builder_establish(): Int {
        val pfd = service.establishTun() ?: return -1
        return pfd.detachFd()
    }

    override fun tun_builder_get_local_networks(ipv6: Boolean): ClientAPI_StringVec {
        val vec = ClientAPI_StringVec()
        val nets = runCatching { NetworkUtils.getLocalNetworks(service.getConnectivity(), ipv6) }.getOrNull()
        nets?.forEach { vec.add(it) }
        return vec
    }

    override fun socket_protect(socket: Int, remote: String, ipv6: Boolean): Boolean {
        return service.protectSocketFd(socket)
    }

    override fun pause_on_connection_timeout(): Boolean = false

    override fun log(arg0: ClientAPI_LogInfo) {
        val text = arg0.text.trimEnd('\n', '\r')
        if (text.isNotBlank()) {
            Log.d(TAG, text)
            service.emitDiagnostic(GlassGateVpnProtocol.KIND_LOG, text)
        }
    }

    override fun event(event: ClientAPI_Event) {
        val name = event.name ?: ""
        val info = event.info ?: ""
        val summary = if (info.isNotBlank()) "$name: $info" else name
        Log.d(TAG, "Event -> $summary (error=${event.error})")
        if (summary.isNotBlank()) {
            service.emitDiagnostic(GlassGateVpnProtocol.KIND_LOG, "[$name] $info".trim())
        }

        if (event.error) {
            val formatted = summary.ifBlank { "OpenVPN 3 connection error" }
            Log.e(TAG, "Error event -> $formatted")
            lastFatalError = formatted
            service.emitDiagnostic(GlassGateVpnProtocol.KIND_ERROR, formatted)
        }

        val mapped = when (name) {
            "RESOLVE",
            "WAIT",
            "WAIT_PROXY",
            "RECONNECTING",
            "CONNECTING",
            "GET_CONFIG",
            "ASSIGN_IP",
            "ADD_ROUTES",
            "CLIENT_START",
            -> ConnectionState.CONNECTING
            "CONNECTED" -> {
                connectedReached = true
                lastFatalError = null
                ConnectionState.CONNECTED
            }
            "DISCONNECTED" -> ConnectionState.DISCONNECTED
            "INFO", "WARN", "COMPRESSION_ENABLED" -> null
            else -> if (event.error || event.fatal) ConnectionState.DISCONNECTED else null
        }

        if (mapped != null) {
            service.publishState(mapped)
        }
    }

    companion object {
        private const val TAG = "GlassGateOvpn3"

        init {
            System.loadLibrary("ovpn3")
        }
    }
}
