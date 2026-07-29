package com.example.selftimer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.selftimer.SelfTimerApplication
import com.example.selftimer.data.AlarmConfigEntity
import com.example.selftimer.data.AppLimitRuleEntity
import com.example.selftimer.data.BackupPreview
import com.example.selftimer.data.DayMasks
import com.example.selftimer.data.InstalledAppInfo
import com.example.selftimer.data.ProfileEntity
import com.example.selftimer.data.SelfTimerRepository
import com.example.selftimer.data.SleepScheduleEntity
import com.example.selftimer.data.UsageStatEntity
import com.example.selftimer.data.WhitelistAppEntity
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.system.NotificationHelper
import com.example.selftimer.system.SelfTimerScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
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
    val activeProfileCount: Int = 0,
    val totalLimitCount: Int = 0,
    val totalWhitelistCount: Int = 0,
    val alarmLabel: String = "-",
    val totalMinutesToday: Int = 0,
    val limitReachedToday: Int = 0,
    val topAppLabel: String = "-",
)

data class ProfileCardState(
    val profile: ProfileEntity,
    val dayLabel: String,
    val sleepLabel: String,
    val alarmLabel: String,
    val limitCount: Int,
    val whitelistCount: Int,
)

data class StatsSummary(
    val totalMinutes: Int = 0,
    val limitReachedCount: Int = 0,
    val topAppLabel: String = "-",
    val dateLabel: String = LocalDate.now().toString(),
    val topApps: List<UsageStatEntity> = emptyList(),
)

data class ConfirmDialogState(
    val title: String,
    val message: String,
    val confirmLabel: String = "Lanjut",
    val dismissLabel: String = "Batal",
    val destructive: Boolean = false,
    val onConfirm: () -> Unit,
)

data class AppUiState(
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val snackbarMessage: String? = null,
    val dialogState: ConfirmDialogState? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SelfTimerViewModel(
    application: Application,
    private val repository: SelfTimerRepository,
) : AndroidViewModel(application) {
    private val selectedProfileId = MutableStateFlow<Long?>(null)
    private val _uiState = MutableStateFlow(AppUiState())
    private val presentationRefresh = MutableStateFlow(0)
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())

    val uiState: StateFlow<AppUiState> = _uiState
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps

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

    val statsSummary: StateFlow<StatsSummary> = repository.usageStats.map { currentStats ->
        val today = LocalDate.now().toString()
        val todayStats = currentStats
            .filter { it.dateKey == today }
            .sortedByDescending { it.usedMinutes }
        StatsSummary(
            totalMinutes = todayStats.sumOf { it.usedMinutes },
            limitReachedCount = todayStats.count { it.limitReached },
            topAppLabel = todayStats.firstOrNull()?.label ?: "-",
            dateLabel = today,
            topApps = todayStats.take(6),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsSummary())

    val pinState = repository.settingsStore.pinState.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        com.example.selftimer.data.PinState(),
    )

    val onboardingCompleted: StateFlow<Boolean> = repository.settingsStore.onboardingCompleted.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        false,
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

    val profileCards: StateFlow<List<ProfileCardState>> = profiles.combine(presentationRefresh) { currentProfiles, _ ->
        currentProfiles
    }.flatMapLatest {
        flowOf(
            repository.profileBundles().map { bundle ->
                val schedule = bundle.schedule
                val sleepLabel = schedule?.let {
                    "${ScheduleEngine.minutesToLabel(it.startMinute)} - ${ScheduleEngine.minutesToLabel(it.endMinute)}"
                } ?: "Belum ada jadwal"
                val alarmLabel = bundle.alarm?.takeIf { it.enabled }?.let {
                    ScheduleEngine.minutesToLabel(it.alarmMinute)
                } ?: "Alarm off"
                ProfileCardState(
                    profile = bundle.profile,
                    dayLabel = schedule?.let { ScheduleEngine.dayLabel(it.dayMask) } ?: "-",
                    sleepLabel = sleepLabel,
                    alarmLabel = alarmLabel,
                    limitCount = bundle.limits.size,
                    whitelistCount = bundle.whitelist.size,
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dashboard: StateFlow<DashboardState> = combine(profiles, repository.usageStats, presentationRefresh) { currentProfiles, currentStats, _ ->
        val rules = repository.scheduleRules()
        val bundles = repository.profileBundles()
        val active = ScheduleEngine.activeScheduleAt(rules, LocalDateTime.now())
        val next = ScheduleEngine.nextScheduleStart(rules, LocalDateTime.now())
        val today = LocalDate.now().toString()
        val todayStats = currentStats.filter { it.dateKey == today }
        val nextAlarm = bundles
            .filter { it.profile.isActive && it.alarm?.enabled == true }
            .minByOrNull { it.alarm?.alarmMinute ?: Int.MAX_VALUE }
            ?.alarm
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
            activeProfileCount = currentProfiles.count { it.isActive },
            totalLimitCount = bundles.sumOf { it.limits.size },
            totalWhitelistCount = bundles.sumOf { it.whitelist.size },
            alarmLabel = nextAlarm?.let { ScheduleEngine.minutesToLabel(it.alarmMinute) } ?: "-",
            totalMinutesToday = todayStats.sumOf { it.usedMinutes },
            limitReachedToday = todayStats.count { it.limitReached },
            topAppLabel = todayStats.maxByOrNull { it.usedMinutes }?.label ?: "-",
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
        runAction(
            busyMessage = "Membuat profile...",
            successMessage = "Profile dibuat.",
            failureMessage = "Profile gagal dibuat.",
        ) {
            val id = repository.createProfile(name)
            selectedProfileId.value = id
            reschedule()
            onSuccess { onCreated(id) }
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
        runAction(
            busyMessage = "Menyimpan profile...",
            successMessage = "Profile tersimpan.",
            failureMessage = "Profile gagal disimpan.",
        ) {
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
        runAction(
            busyMessage = "Menghapus profile...",
            successMessage = "Profile dihapus.",
            failureMessage = "Profile gagal dihapus.",
        ) {
            repository.deleteProfile(profileId)
            reschedule()
            onSuccess(afterDelete)
        }
    }

    fun setProfileActive(profileId: Long, active: Boolean) {
        runAction(
            busyMessage = "Mengubah status profile...",
            successMessage = if (active) "Profile diaktifkan." else "Profile dinonaktifkan.",
            failureMessage = "Status profile gagal diubah.",
        ) {
            repository.setProfileActive(profileId, active)
            reschedule()
        }
    }

    fun addLimit(profileId: Long, label: String, packageName: String, minutes: Int) {
        runAction(
            busyMessage = "Menambahkan limit...",
            successMessage = "Limit app ditambahkan.",
            failureMessage = "Limit app gagal ditambahkan. Pastikan package belum ada.",
        ) {
            repository.addLimit(profileId, label, packageName, minutes)
            bumpPresentationRefresh()
        }
    }

    fun deleteLimit(id: Long) {
        runAction(
            busyMessage = "Menghapus limit...",
            successMessage = "Limit app dihapus.",
            failureMessage = "Limit app gagal dihapus.",
        ) {
            repository.deleteLimit(id)
            bumpPresentationRefresh()
        }
    }

    fun addWhitelist(profileId: Long, label: String, packageName: String) {
        runAction(
            busyMessage = "Menambahkan whitelist...",
            successMessage = "Whitelist ditambahkan.",
            failureMessage = "Whitelist gagal ditambahkan. Pastikan package belum ada.",
        ) {
            repository.addWhitelist(profileId, label, packageName)
            bumpPresentationRefresh()
        }
    }

    fun deleteWhitelist(id: Long) {
        runAction(
            busyMessage = "Menghapus whitelist...",
            successMessage = "Whitelist dihapus.",
            failureMessage = "Whitelist gagal dihapus.",
        ) {
            repository.deleteWhitelist(id)
            bumpPresentationRefresh()
        }
    }

    fun setPin(pin: String) {
        runAction(
            busyMessage = "Menyimpan PIN...",
            successMessage = "PIN tersimpan.",
            failureMessage = "PIN gagal disimpan.",
        ) {
            repository.settingsStore.setPin(pin)
        }
    }

    fun completeOnboarding() {
        runAction(
            busyMessage = "Menyimpan onboarding...",
            successMessage = "Setup awal selesai.",
            failureMessage = "Setup awal gagal disimpan.",
        ) {
            repository.settingsStore.setOnboardingCompleted(true)
        }
    }

    fun resetOnboarding() {
        runAction(
            busyMessage = "Mereset onboarding...",
            successMessage = "Onboarding akan muncul lagi.",
            failureMessage = "Onboarding gagal direset.",
        ) {
            repository.settingsStore.setOnboardingCompleted(false)
        }
    }

    fun verifyPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(repository.settingsStore.verifyPin(pin, pinState.value))
        }
    }

    fun addManualStat(label: String, packageName: String, usedMinutes: Int, limitReached: Boolean) {
        runAction(
            busyMessage = "Menambahkan stat...",
            successMessage = "Stat ditambahkan.",
            failureMessage = "Stat gagal ditambahkan.",
        ) {
            repository.upsertUsageStat(label, packageName, usedMinutes, limitReached)
        }
    }

    fun refreshUsageStats() {
        runAction(
            busyMessage = "Memuat usage stats...",
            successMessage = "Usage stats diperbarui.",
            failureMessage = "Usage stats gagal dimuat. Pastikan izin Usage Access aktif.",
        ) {
            repository.refreshUsageStatsFromSystem()
        }
    }

    fun loadInstalledApps() {
        if (_installedApps.value.isNotEmpty()) return
        viewModelScope.launch {
            runCatching { repository.loadInstalledApps() }
                .onSuccess { apps -> _installedApps.value = apps }
                .onFailure { showMessage("Daftar app gagal dimuat.") }
        }
    }

    fun checkSleepGateNow(onActive: () -> Unit) {
        viewModelScope.launch {
            val active = repository.activeSleepScheduleNow()
            if (active != null) {
                NotificationHelper.showSleepGateNotification(getApplication(), active.rule.profileName)
                onActive()
            } else {
                NotificationHelper.cancelSleepGateNotification(getApplication())
            }
        }
    }

    fun exportBackup(onExported: (String) -> Unit) {
        runAction(
            busyMessage = "Membuat backup...",
            successMessage = "Backup berhasil dibuat.",
            failureMessage = "Backup gagal dibuat.",
        ) {
            val backup = repository.exportBackup()
            onSuccess { onExported(backup) }
        }
    }

    fun previewBackup(json: String, onPreview: (BackupPreview?) -> Unit) {
        runAction(
            busyMessage = "Mengecek backup...",
            successMessage = "Backup siap diimport.",
            failureMessage = "Backup tidak valid.",
        ) {
            val preview = repository.previewBackup(json)
            onSuccess { onPreview(preview) }
            onFailure { onPreview(null) }
        }
    }

    fun importBackup(json: String, onDone: (Boolean) -> Unit) {
        runAction(
            busyMessage = "Mengimport backup...",
            successMessage = "Backup berhasil diimport.",
            failureMessage = "Backup gagal diimport.",
        ) {
            onFailure { onDone(false) }
            repository.importBackup(json)
            reschedule()
            bumpPresentationRefresh()
            onSuccess { onDone(true) }
        }
    }

    fun resetLocalData(pin: String, onDone: (Boolean) -> Unit) {
        runAction(
            busyMessage = "Mereset data...",
            successMessage = "Data direset ke default.",
            failureMessage = "Reset data gagal. PIN mungkin salah.",
        ) {
            onFailure { onDone(false) }
            if (!repository.settingsStore.verifyPin(pin, pinState.value)) {
                error("PIN salah.")
            }
            repository.resetLocalData()
            reschedule()
            bumpPresentationRefresh()
            onSuccess { onDone(true) }
        }
    }

    fun requestConfirmation(dialogState: ConfirmDialogState) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(dialogState = dialogState) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialogState = null) }
    }

    fun confirmDialog() {
        val action = _uiState.value.dialogState?.onConfirm ?: return
        dismissDialog()
        action()
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun reschedule() {
        SelfTimerScheduler(getApplication()).apply {
            scheduleNextSleepGate(repository.scheduleRules())
            schedulePeriodicUsageChecks()
        }
    }

    private fun bumpPresentationRefresh() {
        presentationRefresh.update { it + 1 }
    }

    private fun runAction(
        busyMessage: String? = null,
        successMessage: String? = null,
        failureMessage: String,
        block: suspend ActionScope.() -> Unit,
    ) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            val successCallbacks = mutableListOf<() -> Unit>()
            val failureCallbacks = mutableListOf<() -> Unit>()
            _uiState.update {
                it.copy(
                    isBusy = busyMessage != null,
                    busyMessage = busyMessage.orEmpty(),
                    snackbarMessage = null,
                )
            }

            runCatching {
                ActionScope(successCallbacks, failureCallbacks).block()
            }.onSuccess {
                successMessage?.let { message -> showMessage(message) }
                successCallbacks.forEach { callback -> callback() }
            }.onFailure {
                showMessage(failureMessage)
                failureCallbacks.forEach { callback -> callback() }
            }

            _uiState.update { it.copy(isBusy = false, busyMessage = "") }
        }
    }

    private class ActionScope(
        private val successCallbacks: MutableList<() -> Unit>,
        private val failureCallbacks: MutableList<() -> Unit>,
    ) {
        fun onSuccess(callback: () -> Unit) {
            successCallbacks += callback
        }

        fun onFailure(callback: () -> Unit) {
            failureCallbacks += callback
        }
    }

    class Factory(private val application: SelfTimerApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SelfTimerViewModel(application, application.repository) as T
        }
    }
}
