package com.example.selftimer.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object DayMasks {
    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6
    const val WEEKDAYS = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
    const val EVERYDAY = WEEKDAYS or SATURDAY or SUNDAY
}

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isActive: Boolean = true,
    val obstacleCount: Int = 20,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sleep_schedules")
data class SleepScheduleEntity(
    @PrimaryKey val profileId: Long,
    val dayMask: Int,
    val startMinute: Int,
    val endMinute: Int,
)

@Entity(tableName = "alarm_configs")
data class AlarmConfigEntity(
    @PrimaryKey val profileId: Long,
    val enabled: Boolean,
    val alarmMinute: Int,
)

@Entity(
    tableName = "app_limit_rules",
    indices = [Index(value = ["profileId", "packageName"], unique = true)],
)
data class AppLimitRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val packageName: String,
    val label: String,
    val limitMinutes: Int,
    val enabled: Boolean = true,
)

@Entity(
    tableName = "whitelist_apps",
    indices = [Index(value = ["profileId", "packageName"], unique = true)],
)
data class WhitelistAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val packageName: String,
    val label: String,
)

@Entity(
    tableName = "usage_stats",
    indices = [Index(value = ["dateKey", "packageName"], unique = true)],
)
data class UsageStatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val label: String,
    val dateKey: String,
    val usedMinutes: Int,
    val limitReached: Boolean,
)

