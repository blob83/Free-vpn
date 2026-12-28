package com.example.data.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.model.VpnRelay
import java.io.File

object OvpnExporter {

    private const val MIME_OPENVPN = "application/x-openvpn-profile"
    private val KNOWN_OPENVPN_PACKAGES = listOf(
        "net.openvpn.openvpn",
        "de.blinkt.openvpn",
    )

    fun detectInstalledOpenVpnApp(context: Context): String? {
        val pm = context.packageManager
        for (pkg in KNOWN_OPENVPN_PACKAGES) {
            val installed = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
            if (installed) return pkg
        }

        val probeIntent = Intent(Intent.ACTION_VIEW).apply {
            type = MIME_OPENVPN
        }
        val match = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(probeIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, 0)
        }
        return match.firstOrNull()?.activityInfo?.packageName
    }

    private fun writeProfileToCache(context: Context, relay: VpnRelay): File? {
        val raw = OvpnParser.decodeBase64(relay.ovpnBase64)
        if (raw.isBlank()) return null
        val dir = File(context.cacheDir, "ovpn").apply { mkdirs() }
        // Keep cache tiny by removing old profile files beyond latest export
        dir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 3_600_000L) {
                old.delete()
            }
        }
        val file = File(dir, relay.safeFileName)
        file.writeText(raw, Charsets.UTF_8)
        return file
    }

    private fun contentUriFor(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    fun launchInOpenVpnClient(context: Context, relay: VpnRelay): Boolean {
        val file = writeProfileToCache(context, relay) ?: return false
        val uri = contentUriFor(context, file)
        val targetPackage = detectInstalledOpenVpnApp(context)

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, MIME_OPENVPN)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (targetPackage != null) {
                setPackage(targetPackage)
            }
        }

        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, MIME_OPENVPN)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Open OpenVPN profile",
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(chooser)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun shareProfile(context: Context, relay: VpnRelay): Boolean {
        val file = writeProfileToCache(context, relay) ?: return false
        val uri = contentUriFor(context, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_OPENVPN
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, relay.safeFileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(
                Intent.createChooser(shareIntent, "Share ${relay.safeFileName}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyProfileToClipboard(context: Context, relay: VpnRelay): Boolean {
        val raw = OvpnParser.decodeBase64(relay.ovpnBase64)
        if (raw.isBlank()) return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(relay.safeFileName, raw))
        return true
    }

    fun writeProfileToUri(context: Context, relay: VpnRelay, destination: Uri): Boolean {
        val raw = OvpnParser.decodeBase64(relay.ovpnBase64)
        if (raw.isBlank()) return false
        return try {
            context.contentResolver.openOutputStream(destination)?.use { out ->
                out.write(raw.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        } catch (_: Exception) {
            false
        }
    }

    fun openOpenVpnPlayStore(context: Context) {
        val playIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=net.openvpn.openvpn"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(playIntent)
        } catch (_: Exception) {
            // No browser or Play Store available
        }
    }

    fun openVpnGateSite(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.vpngate.net/en/")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // No browser available
        }
    }
}
