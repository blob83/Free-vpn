package com.example.data.vpn

import com.tim.basevpn.vpn.api.VpnProtocolDescriptor

object GlassGateVpnProtocol {
    const val RPC_SOCKET_NAME = "glassgate_vpn_rpc.sock"
    const val EVENTS_SOCKET_NAME = "glassgate_vpn_events.sock"

    const val ACTION_DIAGNOSTIC = "com.example.glassgate.ACTION_TUNNEL_DIAGNOSTIC"
    const val EXTRA_KIND = "kind"
    const val EXTRA_MESSAGE = "message"
    const val KIND_ERROR = "error"
    const val KIND_LOG = "log"

    val descriptor: VpnProtocolDescriptor by lazy {
        VpnProtocolDescriptor.fromServiceClass(
            serviceClass = GlassGateVpnService::class.java,
            rpcSocketName = RPC_SOCKET_NAME,
            eventsSocketName = EVENTS_SOCKET_NAME,
        )
    }
}
