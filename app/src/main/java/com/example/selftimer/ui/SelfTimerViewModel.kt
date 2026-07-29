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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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

    val uiState: StateFlow<AppUiState> = _uiState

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
        }
    }

    fun deleteLimit(id: Long) {
        runAction(
            busyMessage = "Menghapus limit...",
            successMessage = "Limit app dihapus.",
            failureMessage = "Limit app gagal dihapus.",
        ) {
            repository.deleteLimit(id)
        }
    }

    fun addWhitelist(profileId: Long, label: String, packageName: String) {
        runAction(
            busyMessage = "Menambahkan whitelist...",
            successMessage = "Whitelist ditambahkan.",
            failureMessage = "Whitelist gagal ditambahkan. Pastikan package belum ada.",
        ) {
            repository.addWhitelist(profileId, label, packageName)
        }
    }

    fun deleteWhitelist(id: Long) {
        runAction(
            busyMessage = "Menghapus whitelist...",
            successMessage = "Whitelist dihapus.",
            failureMessage = "Whitelist gagal dihapus.",
        ) {
            repository.deleteWhitelist(id)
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
