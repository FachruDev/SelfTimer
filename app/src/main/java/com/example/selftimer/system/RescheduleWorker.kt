package com.example.selftimer.system

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.selftimer.SelfTimerApplication

class RescheduleWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SelfTimerApplication
        app.repository.ensureDefaultProfile()
        SelfTimerScheduler(applicationContext).apply {
            scheduleNextSleepGate(app.repository.scheduleRules())
            schedulePeriodicUsageChecks()
        }
        return Result.success()
    }
}
