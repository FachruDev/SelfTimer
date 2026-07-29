package com.example.selftimer.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.selftimer.MainActivity
import com.example.selftimer.R

object NotificationHelper {
    const val SLEEP_CHANNEL_ID = "sleep_gate"
    const val APP_LIMIT_CHANNEL_ID = "app_limit"
    private const val SLEEP_NOTIFICATION_ID = 2100
    private const val APP_LIMIT_NOTIFICATION_ID = 2200

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            SLEEP_CHANNEL_ID,
            "Sleep Gate",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Notifikasi saat jadwal tidur SelfTimer aktif"
        }
        manager.createNotificationChannel(channel)
        val appLimitChannel = NotificationChannel(
            APP_LIMIT_CHANNEL_ID,
            "App Limit",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Notifikasi saat limit aplikasi tercapai"
        }
        manager.createNotificationChannel(appLimitChannel)
    }

    fun showSleepGateNotification(context: Context, profileName: String) {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_SLEEP_GATE, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, SLEEP_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("SelfTimer aktif")
            .setContentText("$profileName sedang masuk jadwal tidur.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setAutoCancel(false)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(SLEEP_NOTIFICATION_ID, notification)
        }
    }

    fun cancelSleepGateNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(SLEEP_NOTIFICATION_ID)
    }

    fun showAppLimitNotification(context: Context, label: String, usedMinutes: Int) {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_SLEEP_GATE, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, APP_LIMIT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Limit $label tercapai")
            .setContentText("Pemakaian hari ini $usedMinutes menit. Buka SelfTimer untuk masuk gate.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(APP_LIMIT_NOTIFICATION_ID + label.hashCode(), notification)
        }
    }
}
