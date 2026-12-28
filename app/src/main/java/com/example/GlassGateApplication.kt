package com.example

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.data.vpn.GlassGateVpnProtocol
import com.tim.basevpn.vpn.api.VpnLibraryConfig
import com.tim.basevpn.vpn.api.VpnLogger
import com.tim.basevpn.vpn.api.VpnNotificationFactory
import com.tim.basevpn.vpn.api.VpnNotificationManager
import com.tim.basevpn.vpn.api.VpnNotificationState
import com.tim.basevpn.vpn.api.VpnStopCommand
import com.tim.basevpn.vpn.api.initializeVpnLibrary

class GlassGateApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        initializeVpnLibrary(
            VpnLibraryConfig.fromDescriptor(
                descriptor = GlassGateVpnProtocol.descriptor,
                onMainProcess = {},
                vpnLogger = VpnLogger.androidLogcat("GlassGateVPN"),
                notificationFactory = object : VpnNotificationFactory {
                    override fun create(
                        service: Service,
                        stopCommand: VpnStopCommand,
                    ): VpnNotificationManager = GlassGateNotificationManager(service)
                },
            ),
        )
    }
}

private class GlassGateNotificationManager(
    private val service: Service,
) : VpnNotificationManager {

    private val manager = service.getSystemService(NotificationManager::class.java)

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                service.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = service.getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    override fun startNotification() {
        val notification = buildNotification(VpnNotificationState.CONNECTING)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(service, NOTIFICATION_ID, notification, fgType)
        } catch (_: SecurityException) {
            service.startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun updateNotification(notification: Notification) {
        manager?.notify(NOTIFICATION_ID, notification)
    }

    override fun updateNotificationForState(state: VpnNotificationState) {
        manager?.notify(NOTIFICATION_ID, buildNotification(state))
    }

    override fun stopNotification() {
        ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
        manager?.cancel(NOTIFICATION_ID)
    }

    private fun buildNotification(state: VpnNotificationState): Notification {
        val openIntent = Intent(service, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            service,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val (title, text) = when (state) {
            VpnNotificationState.CONNECTING -> "GlassGate" to "Connecting OpenVPN tunnel…"
            VpnNotificationState.CONNECTED -> "GlassGate Connected" to "Encrypted OpenVPN tunnel active"
            VpnNotificationState.DISCONNECTING -> "GlassGate" to "Disconnecting tunnel…"
            VpnNotificationState.IDLE -> "GlassGate" to "VPN idle"
        }

        return NotificationCompat.Builder(service, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentPending)
            .setOngoing(state == VpnNotificationState.CONNECTING || state == VpnNotificationState.CONNECTED)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "glassgate_vpn_channel"
        private const val NOTIFICATION_ID = 4401
    }
}
