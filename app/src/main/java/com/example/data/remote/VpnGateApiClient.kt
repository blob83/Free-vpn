package com.example.data.remote

import android.content.Context
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request

class VpnGateApiClient(
    private val httpClient: OkHttpClient,
) {

    suspend fun fetchRelays(): Result<List<VpnRelay>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(ENDPOINT)
                .header("Accept", "text/plain")
                .header("Accept-Encoding", "gzip")
                .header("User-Agent", "GlassGate/1.1 (Android)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("VPNGate responded with HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response body from VPNGate")
                parseCsvStream(body.charStream().buffered(BUFFER_SIZE))
            }
        }
    }

    internal fun parseCsvStream(reader: BufferedReader): List<VpnRelay> {
        val relays = ArrayList<VpnRelay>(128)
        val seenIps = HashSet<String>(128)
        val now = System.currentTimeMillis()
        var line: String?

        while (reader.readLine().also { line = it } != null) {
            val raw = line ?: continue
            if (raw.isEmpty() || raw[0] == '*' || raw[0] == '#') continue

            val cols = raw.split(',', limit = 15)
            if (cols.size < 15) continue

            val ip = cols[1].trim()
            val ovpnBase64 = cols[14].trim()
            if (ip.isEmpty() || ovpnBase64.length < 40 || !seenIps.add(ip)) continue

            val details = OvpnParser.parseHeaderFast(ovpnBase64, ip)
            relays.add(
                VpnRelay(
                    ip = ip,
                    hostName = cols[0].trim(),
                    score = cols[2].trim().toLongOrNull() ?: 0L,
                    pingMs = cols[3].trim().toIntOrNull() ?: -1,
                    speedBps = cols[4].trim().toLongOrNull() ?: 0L,
                    countryLong = cols[5].trim(),
                    countryShort = cols[6].trim().uppercase(),
                    numVpnSessions = cols[7].trim().toIntOrNull() ?: 0,
                    uptimeMs = cols[8].trim().toLongOrNull() ?: 0L,
                    totalUsers = cols[9].trim().toIntOrNull() ?: 0,
                    totalTrafficBytes = cols[10].trim().toLongOrNull() ?: 0L,
                    logType = cols[11].trim().ifBlank { "2 Weeks" },
                    operator = cols[12].trim().ifBlank { "Community" },
                    message = cols[13].trim(),
                    ovpnBase64 = ovpnBase64,
                    protocol = details.protocol,
                    port = details.port,
                    cipher = details.cipher,
                    auth = details.auth,
                    updatedAt = now,
                ),
            )
        }

        relays.sortByDescending { it.score }
        return relays
    }

    companion object {
        const val ENDPOINT = "https://www.vpngate.net/api/iphone/"
        private const val BUFFER_SIZE = 32 * 1024
        private const val HTTP_CACHE_BYTES = 4L * 1024L * 1024L

        fun create(context: Context): VpnGateApiClient {
            val cacheDir = File(context.cacheDir, "http_cache")
            val client = OkHttpClient.Builder()
                .cache(Cache(cacheDir, HTTP_CACHE_BYTES))
                .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
            return VpnGateApiClient(client)
        }
    }
}
