package com.example.selftimer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SelfTimerDao {
    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun profileCount(): Int

    @Query("SELECT * FROM profiles ORDER BY isActive DESC, updatedAt DESC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: Long): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getProfile(id: Long): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE isActive = 1")
    suspend fun getActiveProfiles(): List<ProfileEntity>

    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    suspend fun getAllProfiles(): List<ProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :profileId")
    suspend fun deleteProfile(profileId: Long)

    @Query("DELETE FROM sleep_schedules WHERE profileId = :profileId")
    suspend fun deleteScheduleForProfile(profileId: Long)

    @Query("DELETE FROM alarm_configs WHERE profileId = :profileId")
    suspend fun deleteAlarmForProfile(profileId: Long)

    @Query("DELETE FROM app_limit_rules WHERE profileId = :profileId")
    suspend fun deleteLimitsForProfile(profileId: Long)

    @Query("DELETE FROM whitelist_apps WHERE profileId = :profileId")
    suspend fun deleteWhitelistForProfile(profileId: Long)

    @Query("UPDATE profiles SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :profileId")
    suspend fun setProfileActive(profileId: Long, isActive: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepSchedule(schedule: SleepScheduleEntity)

    @Query("SELECT * FROM sleep_schedules WHERE profileId = :profileId LIMIT 1")
    fun observeSleepSchedule(profileId: Long): Flow<SleepScheduleEntity?>

    @Query("SELECT * FROM sleep_schedules")
    suspend fun getSleepSchedules(): List<SleepScheduleEntity>

    @Query("SELECT * FROM sleep_schedules WHERE profileId = :profileId LIMIT 1")
    suspend fun getSleepSchedule(profileId: Long): SleepScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarmConfig(config: AlarmConfigEntity)

    @Query("SELECT * FROM alarm_configs WHERE profileId = :profileId LIMIT 1")
    fun observeAlarmConfig(profileId: Long): Flow<AlarmConfigEntity?>

    @Query("SELECT * FROM alarm_configs")
    suspend fun getAlarmConfigs(): List<AlarmConfigEntity>

    @Query("SELECT * FROM alarm_configs WHERE profileId = :profileId LIMIT 1")
    suspend fun getAlarmConfig(profileId: Long): AlarmConfigEntity?

    @Query("SELECT * FROM app_limit_rules WHERE profileId = :profileId ORDER BY label")
    fun observeAppLimits(profileId: Long): Flow<List<AppLimitRuleEntity>>

    @Query("SELECT * FROM app_limit_rules")
    suspend fun getAllAppLimits(): List<AppLimitRuleEntity>

    @Query("SELECT COUNT(*) FROM app_limit_rules WHERE profileId = :profileId AND LOWER(packageName) = LOWER(:packageName)")
    suspend fun appLimitPackageCount(profileId: Long, packageName: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppLimit(rule: AppLimitRuleEntity): Long

    @Update
    suspend fun updateAppLimit(rule: AppLimitRuleEntity)

    @Query("DELETE FROM app_limit_rules WHERE id = :id")
    suspend fun deleteAppLimit(id: Long)

    @Query("SELECT * FROM whitelist_apps WHERE profileId = :profileId ORDER BY label")
    fun observeWhitelist(profileId: Long): Flow<List<WhitelistAppEntity>>

    @Query("SELECT * FROM whitelist_apps")
    suspend fun getAllWhitelist(): List<WhitelistAppEntity>

    @Query("SELECT COUNT(*) FROM whitelist_apps WHERE profileId = :profileId AND LOWER(packageName) = LOWER(:packageName)")
    suspend fun whitelistPackageCount(profileId: Long, packageName: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWhitelistApp(app: WhitelistAppEntity): Long

    @Query("DELETE FROM whitelist_apps WHERE id = :id")
    suspend fun deleteWhitelistApp(id: Long)

    @Query("SELECT * FROM usage_stats ORDER BY dateKey DESC, usedMinutes DESC")
    fun observeUsageStats(): Flow<List<UsageStatEntity>>

    @Query("SELECT * FROM usage_stats")
    suspend fun getUsageStats(): List<UsageStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsageStat(stat: UsageStatEntity): Long

    @Query("DELETE FROM sleep_schedules")
    suspend fun clearSleepSchedules()

    @Query("DELETE FROM alarm_configs")
    suspend fun clearAlarmConfigs()

    @Query("DELETE FROM app_limit_rules")
    suspend fun clearAppLimits()

    @Query("DELETE FROM whitelist_apps")
    suspend fun clearWhitelist()

    @Query("DELETE FROM usage_stats")
    suspend fun clearUsageStats()

    @Query("DELETE FROM profiles")
    suspend fun clearProfiles()
}
