package com.example.selftimer

import android.app.Application
import com.example.selftimer.data.SelfTimerDatabase
import com.example.selftimer.data.SelfTimerRepository
import com.example.selftimer.data.SettingsStore
import com.example.selftimer.system.NotificationHelper

class SelfTimerApplication : Application() {
    val database: SelfTimerDatabase by lazy { SelfTimerDatabase.create(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val repository: SelfTimerRepository by lazy {
        SelfTimerRepository(
            context = this,
            dao = database.selfTimerDao(),
            settingsStore = settingsStore,
        )
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }
}

