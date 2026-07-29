package com.example.selftimer.system

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.selftimer.SelfTimerApplication

class AppLimitWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SelfTimerApplication
        return runCatching {
            app.repository.refreshUsageStatsFromSystem()
                .forEach { stat ->
                    NotificationHelper.showAppLimitNotification(
                        context = applicationContext,
                        label = stat.label,
                        usedMinutes = stat.usedMinutes,
                    )
                }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
