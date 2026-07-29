package com.example.selftimer.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.selftimer.SelfTimerApplication
import com.example.selftimer.domain.ScheduleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class SleepAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as SelfTimerApplication
                val rules = app.repository.scheduleRules()
                val active = ScheduleEngine.activeScheduleAt(rules, LocalDateTime.now())
                if (active != null) {
                    NotificationHelper.showSleepGateNotification(context, active.rule.profileName)
                }
                SelfTimerScheduler(context).apply {
                    scheduleNextSleepGate(rules)
                    schedulePeriodicUsageChecks()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
