package com.example.selftimer.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.domain.ScheduleRule
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class SelfTimerScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun scheduleNextSleepGate(rules: List<ScheduleRule>) {
        val next = ScheduleEngine.nextScheduleStart(rules, LocalDateTime.now()) ?: return
        val triggerAtMillis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(context, SleepAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            return
        }

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    fun schedulePeriodicUsageChecks() {
        val request = PeriodicWorkRequestBuilder<AppLimitWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "self_timer_app_limit_checks",
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
