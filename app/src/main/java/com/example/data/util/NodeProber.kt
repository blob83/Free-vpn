package com.example.data.util

import com.example.data.model.VpnRelay
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class NodeProbeResult(
    val ip: String,
    val reachable: Boolean,
    val rttMs: Int?,
    val probedPort: Int,
    val isTcpFallback: Boolean,
)

object NodeProber {
    private const val CONNECT_TIMEOUT_MS = 1200

    suspend fun probeSingle(relay: VpnRelay): NodeProbeResult = withContext(Dispatchers.IO) {
        val isUdp = relay.protocol.equals("UDP", ignoreCase = true)
        val probePort = if (!isUdp) relay.port else 443

        // Direct fast probe using already-parsed IP & port (zero Base64 decoding on hot path)
        val rtt = measureTcpConnect(relay.ip, probePort)
        if (rtt != null) {
            return@withContext NodeProbeResult(
                ip = relay.ip,
                reachable = true,
                rttMs = rtt,
                probedPort = probePort,
                isTcpFallback = isUdp,
            )
        }

        if (!isUdp && relay.port != 443) {
            val altRtt = measureTcpConnect(relay.ip, 443)
            if (altRtt != null) {
                return@withContext NodeProbeResult(
                    ip = relay.ip,
                    reachable = true,
                    rttMs = altRtt,
                    probedPort = 443,
                    isTcpFallback = true,
                )
            }
        }

        NodeProbeResult(
            ip = relay.ip,
            reachable = false,
            rttMs = null,
            probedPort = probePort,
            isTcpFallback = isUdp,
        )
    }

    suspend fun probeBatch(
        relays: List<VpnRelay>,
        maxConcurrency: Int = 12,
    ): List<NodeProbeResult> = coroutineScope {
        val semaphore = Semaphore(maxConcurrency)
        relays.map { relay ->
            async(Dispatchers.IO) {
                semaphore.withPermit { probeSingle(relay) }
            }
        }.awaitAll()
    }

    private fun measureTcpConnect(host: String, port: Int): Int? {
        return try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                val startNs = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt()
                elapsedMs.coerceAtLeast(1)
            }
        } catch (_: Exception) {
            null
        }
    }
}
