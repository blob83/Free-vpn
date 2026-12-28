package com.example.data.util

import android.util.Base64
import com.example.data.model.OvpnDetails
import java.util.concurrent.ConcurrentHashMap

object OvpnParser {

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val flagCache = ConcurrentHashMap<String, String>(64)

    fun decodeBase64(base64: String): String {
        return try {
            val bytes = Base64.decode(base64.trim(), Base64.DEFAULT)
            String(bytes, Charsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            ""
        }
    }

    /**
     * Fast metadata-only scan: decodes the leading header prefix of the Base64
     * OpenVPN profile instead of inflating multi-kilobyte certificate blocks
     * during initial feed parsing.
     */
    fun parseHeaderFast(base64: String, fallbackIp: String): OvpnDetails {
        val trimmedB64 = base64.trim()
        if (trimmedB64.length < 40) {
            return defaultDetails(fallbackIp)
        }
        val header = try {
            val compact = if (trimmedB64.indexOf('\n') >= 0 || trimmedB64.indexOf('\r') >= 0) {
                trimmedB64.filter { it > ' ' }
            } else {
                trimmedB64
            }
            val prefixLen = (compact.length.coerceAtMost(3200) / 4) * 4
            if (prefixLen >= 4) {
                val bytes = Base64.decode(compact.substring(0, prefixLen), Base64.DEFAULT)
                String(bytes, Charsets.UTF_8)
            } else {
                decodeBase64(trimmedB64)
            }
        } catch (_: IllegalArgumentException) {
            decodeBase64(trimmedB64)
        }
        if (header.isBlank()) return defaultDetails(fallbackIp)
        return scanDirectives(header, fallbackIp, includeRaw = false)
    }

    fun parseDetails(base64: String, fallbackIp: String): OvpnDetails {
        val raw = decodeBase64(base64)
        if (raw.isBlank()) return defaultDetails(fallbackIp)
        return scanDirectives(raw, fallbackIp, includeRaw = true)
    }

    private fun defaultDetails(fallbackIp: String) = OvpnDetails(
        remoteHost = fallbackIp,
        port = 443,
        protocol = "TCP",
        cipher = "AES-128-CBC",
        auth = "SHA1",
        dev = "tun",
        rawConfig = "",
    )

    private fun scanDirectives(text: String, fallbackIp: String, includeRaw: Boolean): OvpnDetails {
        var remoteHost = fallbackIp
        var port = 443
        var protocol = "TCP"
        var cipher = "AES-128-CBC"
        var auth = "SHA1"
        var dev = "tun"

        var start = 0
        val length = text.length
        while (start < length) {
            val end = text.indexOf('\n', start).let { if (it == -1) length else it }
            var lineStart = start
            var lineEnd = end
            while (lineStart < lineEnd && text[lineStart] <= ' ') lineStart++
            while (lineEnd > lineStart && text[lineEnd - 1] <= ' ') lineEnd--
            start = end + 1

            if (lineStart >= lineEnd) continue
            val first = text[lineStart]
            if (first == '#' || first == ';') continue
            if (first == '<' && text.startsWith("<ca>", lineStart)) break

            when {
                text.startsWith("proto ", lineStart) -> {
                    val value = text.substring(lineStart + 6, lineEnd).trim().uppercase()
                    protocol = if (value.startsWith("UDP")) "UDP" else "TCP"
                }
                text.startsWith("remote ", lineStart) -> {
                    val parts = text.substring(lineStart + 7, lineEnd).trim().split(WHITESPACE_REGEX)
                    if (parts.isNotEmpty()) remoteHost = parts[0]
                    if (parts.size >= 2) parts[1].toIntOrNull()?.let { port = it }
                }
                text.startsWith("cipher ", lineStart) -> {
                    cipher = text.substring(lineStart + 7, lineEnd).trim().uppercase()
                }
                text.startsWith("auth ", lineStart) -> {
                    auth = text.substring(lineStart + 5, lineEnd).trim().uppercase()
                }
                text.startsWith("dev ", lineStart) -> {
                    dev = text.substring(lineStart + 4, lineEnd).trim()
                }
            }
        }

        return OvpnDetails(
            remoteHost = remoteHost,
            port = port,
            protocol = protocol,
            cipher = cipher,
            auth = auth,
            dev = dev,
            rawConfig = if (includeRaw) text else "",
        )
    }

    fun countryCodeToFlag(code: String): String {
        val normalized = code.trim().uppercase()
        if (normalized.length != 2 || !normalized[0].isLetter() || !normalized[1].isLetter()) {
            return "🌐"
        }
        return flagCache.getOrPut(normalized) {
            val first = normalized[0].code - 'A'.code + 0x1F1E6
            val second = normalized[1].code - 'A'.code + 0x1F1E6
            String(Character.toChars(first)) + String(Character.toChars(second))
        }
    }

    fun formatSpeed(speedBps: Long): String {
        val mbps = speedBps / 1_000_000.0
        return when {
            mbps >= 1000.0 -> String.format("%.2f Gbps", mbps / 1000.0)
            mbps >= 100.0 -> String.format("%.0f Mbps", mbps)
            mbps >= 1.0 -> String.format("%.1f Mbps", mbps)
            else -> String.format("%.0f Kbps", speedBps / 1_000.0)
        }
    }

    fun formatUptime(uptimeMs: Long): String {
        val totalSeconds = (uptimeMs / 1000L).coerceAtLeast(0L)
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }

    fun formatTraffic(bytes: Long): String {
        val tb = bytes / 1_099_511_627_776.0
        val gb = bytes / 1_073_741_824.0
        val mb = bytes / 1_048_576.0
        return when {
            tb >= 1.0 -> String.format("%.1f TB", tb)
            gb >= 1.0 -> String.format("%.1f GB", gb)
            else -> String.format("%.0f MB", mb)
        }
    }
}
