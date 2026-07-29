package com.example.selftimer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.selftimer.SelfTimerApplication
import com.example.selftimer.data.AlarmConfigEntity
import com.example.selftimer.data.AppLimitRuleEntity
import com.example.selftimer.data.DayMasks
import com.example.selftimer.data.ProfileEntity
import com.example.selftimer.data.SelfTimerRepository
import com.example.selftimer.data.SleepScheduleEntity
import com.example.selftimer.data.UsageStatEntity
import com.example.selftimer.data.WhitelistAppEntity
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.system.SelfTimerScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class DetailState(
    val profile: ProfileEntity? = null,
    val schedule: SleepScheduleEntity? = null,
    val alarm: AlarmConfigEntity? = null,
    val limits: List<AppLimitRuleEntity> = emptyList(),
    val whitelist: List<WhitelistAppEntity> = emptyList(),
)

data class DashboardState(
    val profiles: List<ProfileEntity> = emptyList(),
    val activeProfile: ProfileEntity? = null,
    val activeNowLabel: String = "Belum aktif",
    val nextScheduleLabel: String = "-",
    val overlap: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SelfTimerViewModel(
    application: Application,
    private val repository: SelfTimerRepository,
) : AndroidViewModel(application) {
    private val selectedProfileId = MutableStateFlow<Long?>(null)

    val profiles: StateFlow<List<ProfileEntity>> = repository.profiles.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val stats: StateFlow<List<UsageStatEntity>> = repository.usageStats.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val pinState = repository.settingsStore.pinState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        com.example.selftimer.data.PinState(),
    )

    val detail: StateFlow<DetailState> = selectedProfileId.flatMapLatest { profileId ->
        if (profileId == null) {
            flowOf(DetailState())
        } else {
            combine(
                repository.observeProfile(profileId),
                repository.observeSchedule(profileId),
                repository.observeAlarm(profileId),
                repository.observeLimits(profileId),
                repository.observeWhitelist(profileId),
            ) { profile, schedule, alarm, limits, whitelist ->
                DetailState(profile, schedule, alarm, limits, whitelist)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    val dashboard: StateFlow<DashboardState> = profiles.flatMapLatest { currentProfiles ->
        flowOf(currentProfiles)
    }.combine(repository.usageStats) { currentProfiles, _ ->
        val rules = repository.scheduleRules()
        val active = ScheduleEngine.activeScheduleAt(rules, LocalDateTime.now())
        val next = ScheduleEngine.nextScheduleStart(rules, LocalDateTime.now())
        DashboardState(
            profiles = currentProfiles,
            activeProfile = currentProfiles.firstOrNull { it.id == active?.rule?.profileId },
            activeNowLabel = active?.let {
                "${it.rule.profileName} sampai ${ScheduleEngine.minutesToLabel(it.rule.endMinute)}"
            } ?: "Belum aktif",
            nextScheduleLabel = next?.let {
                "${it.dayOfWeek.name.lowercase().replaceFirstChar(Char::uppercase)} ${"%02d:%02d".format(it.hour, it.minute)}"
            } ?: "-",
            overlap = active?.hasOverlap == true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfile()
            reschedule()
        }
    }

    fun selectProfile(id: Long) {
        selectedProfileId.value = id
    }

    fun createProfile(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.createProfile(name)
            selectedProfileId.value = id
            reschedule()
            onCreated(id)
        }
    }

    fun saveProfile(
        profile: ProfileEntity,
        name: String,
        active: Boolean,
        obstacleCount: Int,
        dayMask: Int,
        startMinute: Int,
        endMinute: Int,
        alarmEnabled: Boolean,
        alarmMinute: Int,
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                profile = profile.copy(
                    name = name.ifBlank { profile.name },
                    isActive = active,
                    obstacleCount = obstacleCount.coerceIn(1, 50),
                ),
                schedule = SleepScheduleEntity(profile.id, dayMask, startMinute, endMinute),
                alarm = AlarmConfigEntity(profile.id, alarmEnabled, alarmMinute),
            )
            if (alarmEnabled) repository.openSystemAlarm(alarmMinute)
            reschedule()
        }
    }

    fun deleteProfile(profileId: Long, afterDelete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
            reschedule()
            afterDelete()
        }
    }

    fun setProfileActive(profileId: Long, active: Boolean) {
        viewModelScope.launch {
            repository.setProfileActive(profileId, active)
            reschedule()
        }
    }

    fun addLimit(profileId: Long, label: String, packageName: String, minutes: Int) {
        viewModelScope.launch { repository.addLimit(profileId, label, packageName, minutes) }
    }

    fun deleteLimit(id: Long) {
        viewModelScope.launch { repository.deleteLimit(id) }
    }

    fun addWhitelist(profileId: Long, label: String, packageName: String) {
        viewModelScope.launch { repository.addWhitelist(profileId, label, packageName) }
    }

    fun deleteWhitelist(id: Long) {
        viewModelScope.launch { repository.deleteWhitelist(id) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            if (pin.length >= 4) repository.settingsStore.setPin(pin)
        }
    }

    fun verifyPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(repository.settingsStore.verifyPin(pin, pinState.value))
        }
    }

    fun addManualStat(label: String, packageName: String, usedMinutes: Int, limitReached: Boolean) {
        viewModelScope.launch {
            repository.upsertUsageStat(label, packageName, usedMinutes, limitReached)
        }
    }

    fun refreshUsageStats() {
        viewModelScope.launch {
            repository.refreshUsageStatsFromSystem()
        }
    }

    fun exportBackup(onExported: (String) -> Unit) {
        viewModelScope.launch { onExported(repository.exportBackup()) }
    }

    fun importBackup(json: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.importBackup(json) }
                .onSuccess {
                    reschedule()
                    onDone(true)
                }
                .onFailure { onDone(false) }
        }
    }

    private suspend fun reschedule() {
        SelfTimerScheduler(getApplication()).scheduleNextSleepGate(repository.scheduleRules())
    }

    class Factory(private val application: SelfTimerApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SelfTimerViewModel(application, application.repository) as T
        }
    }
}
