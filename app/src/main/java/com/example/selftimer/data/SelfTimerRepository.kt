package com.example.selftimer.data

import android.content.Context
import android.content.Intent
import android.app.usage.UsageStatsManager
import android.provider.AlarmClock
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.domain.ScheduleRule
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

data class ProfileBundle(
    val profile: ProfileEntity,
    val schedule: SleepScheduleEntity?,
    val alarm: AlarmConfigEntity?,
    val limits: List<AppLimitRuleEntity>,
    val whitelist: List<WhitelistAppEntity>,
)

data class SelfTimerBackup(
    val version: Int = 1,
    val profiles: List<ProfileEntity>,
    val schedules: List<SleepScheduleEntity>,
    val alarms: List<AlarmConfigEntity>,
    val limits: List<AppLimitRuleEntity>,
    val whitelist: List<WhitelistAppEntity>,
    val stats: List<UsageStatEntity>,
)

class SelfTimerRepository(
    private val context: Context,
    private val dao: SelfTimerDao,
    val settingsStore: SettingsStore,
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    val profiles: Flow<List<ProfileEntity>> = dao.observeProfiles()
    val usageStats: Flow<List<UsageStatEntity>> = dao.observeUsageStats()

    suspend fun ensureDefaultProfile() {
        if (dao.profileCount() > 0) return

        val profileId = dao.insertProfile(
            ProfileEntity(
                name = "Weeknight",
                isActive = true,
                obstacleCount = 20,
            ),
        )
        dao.upsertSleepSchedule(
            SleepScheduleEntity(
                profileId = profileId,
                dayMask = DayMasks.WEEKDAYS,
                startMinute = 21 * 60,
                endMinute = 5 * 60,
            ),
        )
        dao.upsertAlarmConfig(
            AlarmConfigEntity(
                profileId = profileId,
                enabled = true,
                alarmMinute = 6 * 60,
            ),
        )
        dao.insertWhitelistApp(WhitelistAppEntity(profileId = profileId, packageName = "com.android.dialer", label = "Telepon"))
        dao.insertWhitelistApp(WhitelistAppEntity(profileId = profileId, packageName = "com.android.mms", label = "SMS"))
    }

    fun observeProfile(id: Long): Flow<ProfileEntity?> = dao.observeProfile(id)
    fun observeSchedule(profileId: Long): Flow<SleepScheduleEntity?> = dao.observeSleepSchedule(profileId)
    fun observeAlarm(profileId: Long): Flow<AlarmConfigEntity?> = dao.observeAlarmConfig(profileId)
    fun observeLimits(profileId: Long): Flow<List<AppLimitRuleEntity>> = dao.observeAppLimits(profileId)
    fun observeWhitelist(profileId: Long): Flow<List<WhitelistAppEntity>> = dao.observeWhitelist(profileId)

    suspend fun createProfile(name: String): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertProfile(ProfileEntity(name = name.ifBlank { "Profile baru" }, isActive = false, createdAt = now, updatedAt = now))
        dao.upsertSleepSchedule(SleepScheduleEntity(id, DayMasks.WEEKDAYS, 21 * 60, 5 * 60))
        dao.upsertAlarmConfig(AlarmConfigEntity(id, enabled = true, alarmMinute = 6 * 60))
        return id
    }

    suspend fun updateProfile(profile: ProfileEntity, schedule: SleepScheduleEntity, alarm: AlarmConfigEntity) {
        dao.updateProfile(profile.copy(updatedAt = System.currentTimeMillis()))
        dao.upsertSleepSchedule(schedule)
        dao.upsertAlarmConfig(alarm)
    }

    suspend fun deleteProfile(profileId: Long) {
        dao.deleteWhitelistForProfile(profileId)
        dao.deleteLimitsForProfile(profileId)
        dao.deleteAlarmForProfile(profileId)
        dao.deleteScheduleForProfile(profileId)
        dao.deleteProfile(profileId)
    }

    suspend fun setProfileActive(profileId: Long, active: Boolean) {
        dao.setProfileActive(profileId, active)
    }

    suspend fun addLimit(profileId: Long, label: String, packageName: String, minutes: Int) {
        dao.insertAppLimit(
            AppLimitRuleEntity(
                profileId = profileId,
                label = label.ifBlank { packageName },
                packageName = packageName.ifBlank { "manual.${label.lowercase().replace(" ", ".")}" },
                limitMinutes = minutes.coerceAtLeast(1),
            ),
        )
    }

    suspend fun deleteLimit(id: Long) = dao.deleteAppLimit(id)

    suspend fun addWhitelist(profileId: Long, label: String, packageName: String) {
        dao.insertWhitelistApp(
            WhitelistAppEntity(
                profileId = profileId,
                label = label.ifBlank { packageName },
                packageName = packageName.ifBlank { "manual.${label.lowercase().replace(" ", ".")}" },
            ),
        )
    }

    suspend fun deleteWhitelist(id: Long) = dao.deleteWhitelistApp(id)

    suspend fun upsertUsageStat(label: String, packageName: String, usedMinutes: Int, limitReached: Boolean) {
        dao.insertUsageStat(
            UsageStatEntity(
                label = label.ifBlank { packageName },
                packageName = packageName,
                dateKey = LocalDate.now().toString(),
                usedMinutes = usedMinutes.coerceAtLeast(0),
                limitReached = limitReached,
            ),
        )
    }

    suspend fun refreshUsageStatsFromSystem() {
        val activeProfileIds = dao.getActiveProfiles().map { it.id }.toSet()
        val activeLimits = dao.getAllAppLimits()
            .filter { it.enabled && it.profileId in activeProfileIds }
        if (activeLimits.isEmpty()) return

        val usageStatsManager = context.getSystemService(UsageStatsManager::class.java)
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val usageByPackage = usageStatsManager
            .queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
            .groupBy { it.packageName }
            .mapValues { entry -> entry.value.sumOf { it.totalTimeInForeground } / 60_000L }

        activeLimits.forEach { limit ->
            val usedMinutes = usageByPackage[limit.packageName]?.toInt() ?: 0
            dao.insertUsageStat(
                UsageStatEntity(
                    packageName = limit.packageName,
                    label = limit.label,
                    dateKey = LocalDate.now().toString(),
                    usedMinutes = usedMinutes,
                    limitReached = usedMinutes >= limit.limitMinutes,
                ),
            )
        }
    }

    suspend fun scheduleRules(): List<ScheduleRule> {
        val profiles = dao.getActiveProfiles()
        val schedules = dao.getSleepSchedules().associateBy { it.profileId }
        return profiles.mapNotNull { profile ->
            val schedule = schedules[profile.id] ?: return@mapNotNull null
            ScheduleRule(
                profileId = profile.id,
                profileName = profile.name,
                isActive = profile.isActive,
                dayMask = schedule.dayMask,
                startMinute = schedule.startMinute,
                endMinute = schedule.endMinute,
                obstacleCount = profile.obstacleCount,
            )
        }
    }

    suspend fun profileBundle(profileId: Long): ProfileBundle? {
        val profile = dao.getProfile(profileId) ?: return null
        return ProfileBundle(
            profile = profile,
            schedule = dao.getSleepSchedule(profileId),
            alarm = dao.getAlarmConfig(profileId),
            limits = dao.getAllAppLimits().filter { it.profileId == profileId },
            whitelist = dao.getAllWhitelist().filter { it.profileId == profileId },
        )
    }

    suspend fun exportBackup(): String {
        val backup = SelfTimerBackup(
            profiles = dao.getAllProfiles(),
            schedules = dao.getSleepSchedules(),
            alarms = dao.getAlarmConfigs(),
            limits = dao.getAllAppLimits(),
            whitelist = dao.getAllWhitelist(),
            stats = dao.getUsageStats(),
        )
        return gson.toJson(backup)
    }

    suspend fun importBackup(json: String) {
        val backup = gson.fromJson(json, SelfTimerBackup::class.java)
        dao.clearUsageStats()
        dao.clearWhitelist()
        dao.clearAppLimits()
        dao.clearAlarmConfigs()
        dao.clearSleepSchedules()
        dao.clearProfiles()
        backup.profiles.forEach { dao.insertProfile(it) }
        backup.schedules.forEach { dao.upsertSleepSchedule(it) }
        backup.alarms.forEach { dao.upsertAlarmConfig(it) }
        backup.limits.forEach { dao.insertAppLimit(it) }
        backup.whitelist.forEach { dao.insertWhitelistApp(it) }
        backup.stats.forEach { dao.insertUsageStat(it) }
    }

    fun openSystemAlarm(alarmMinute: Int) {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, alarmMinute / 60)
            .putExtra(AlarmClock.EXTRA_MINUTES, alarmMinute % 60)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "SelfTimer wake up")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
