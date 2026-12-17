package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

class KabootarNotificationManager(private val context: Context) {
    companion object {
        const val CHANNEL_SOCIAL = "kabootar_social"
        const val CHANNEL_CHAT = "kabootar_chat"
        const val CHANNEL_VPN = "kabootar_vpn"
        const val CHANNEL_ADMIN = "kabootar_admin"
    }

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannels(
                listOf(
                    NotificationChannel(CHANNEL_SOCIAL, "Friends & Room Invites", NotificationManager.IMPORTANCE_HIGH),
                    NotificationChannel(CHANNEL_CHAT, "Messages & @mili AI", NotificationManager.IMPORTANCE_DEFAULT),
                    NotificationChannel(CHANNEL_VPN, "Virtual LAN Connection", NotificationManager.IMPORTANCE_LOW),
                    NotificationChannel(CHANNEL_ADMIN, "Account & Moderation Alerts", NotificationManager.IMPORTANCE_HIGH),
                ),
            )
        }
    }

    fun postNotification(channelId: String, title: String, body: String, id: Int = (System.currentTimeMillis() % 100000).toInt()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
