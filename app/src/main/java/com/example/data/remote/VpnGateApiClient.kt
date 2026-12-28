package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.model.VpnRelay
import com.example.data.util.OvpnParser
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request

class VpnGateApiClient(
    private val httpClient: OkHttpClient,
) {

    suspend fun fetchRelays(): Result<List<VpnRelay>> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null

        for (endpoint in ENDPOINTS) {
            try {
                val relays = fetchFromUrl(endpoint)
                if (relays.isNotEmpty()) {
                    Log.i(TAG, "Fetched ${relays.size} relays from $endpoint")
                    return@withContext Result.success(relays)
                }
                lastError = IOException("VPNGate returned 0 valid relays")
            } catch (err: Throwable) {
                Log.w(TAG, "Failed fetching from $endpoint: ${err.message}", err)
                lastError = err
            }
        }

        Result.failure(lastError ?: IOException("Unable to reach VPNGate API"))
    }

    private fun fetchFromUrl(url: String): List<VpnRelay> {
        // Do NOT set Accept-Encoding manually — OkHttp adds gzip automatically
        // and transparently decompresses the response body when it owns that header.
        val request = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.Builder().maxAge(2, TimeUnit.MINUTES).build())
            .header("Accept", "text/plain, text/csv, */*")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) GlassGate/1.2")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("VPNGate HTTP ${response.code}: ${response.message}")
            }
            val body = response.body ?: throw IOException("Empty response body from VPNGate")
            val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8), BUFFER_SIZE)
            val relays = parseCsvStream(reader)
            if (relays.isEmpty()) {
                throw IOException("Parsed 0 relays from VPNGate response")
            }
            return relays
        }
    }

    internal fun parseCsvStream(reader: BufferedReader): List<VpnRelay> {
        val relays = ArrayList<VpnRelay>(128)
        val seenIps = HashSet<String>(128)
        val now = System.currentTimeMillis()
        var line: String?
        var isFirstLine = true

        while (reader.readLine().also { line = it } != null) {
            var raw = line ?: continue
            if (isFirstLine) {
                isFirstLine = false
                if (raw.startsWith('\uFEFF')) raw = raw.substring(1)
            }
            if (raw.isBlank() || raw[0] == '*' || raw[0] == '#') continue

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
        private const val TAG = "GlassGateAPI"
        const val ENDPOINT = "https://www.vpngate.net/api/iphone/"
        private val ENDPOINTS = listOf(
            ENDPOINT,
            "https://www.vpngate.net/api/iphone",
        )
        private const val BUFFER_SIZE = 32 * 1024
        private const val HTTP_CACHE_BYTES = 4L * 1024L * 1024L

        fun create(context: Context): VpnGateApiClient {
            val cacheDir = File(context.cacheDir, "http_cache")
            val client = OkHttpClient.Builder()
                .cache(Cache(cacheDir, HTTP_CACHE_BYTES))
                .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
                .protocols(listOf(Protocol.HTTP_1_1))
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
            return VpnGateApiClient(client)
        }
    }
}
