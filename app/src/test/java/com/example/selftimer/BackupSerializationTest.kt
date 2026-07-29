package com.example.selftimer

import com.example.selftimer.data.AlarmConfigEntity
import com.example.selftimer.data.AppLimitRuleEntity
import com.example.selftimer.data.DayMasks
import com.example.selftimer.data.ProfileEntity
import com.example.selftimer.data.SelfTimerBackup
import com.example.selftimer.data.SleepScheduleEntity
import com.example.selftimer.data.UsageStatEntity
import com.example.selftimer.data.WhitelistAppEntity
import com.example.selftimer.domain.PinHasher
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializationTest {
    @Test
    fun backupJsonRoundTripsCoreConfig() {
        val backup = SelfTimerBackup(
            profiles = listOf(ProfileEntity(id = 1, name = "Weeknight", isActive = true, obstacleCount = 20)),
            schedules = listOf(SleepScheduleEntity(profileId = 1, dayMask = DayMasks.WEEKDAYS, startMinute = 21 * 60, endMinute = 5 * 60)),
            alarms = listOf(AlarmConfigEntity(profileId = 1, enabled = true, alarmMinute = 6 * 60)),
            limits = listOf(AppLimitRuleEntity(id = 1, profileId = 1, packageName = "com.instagram.android", label = "Instagram", limitMinutes = 30)),
            whitelist = listOf(WhitelistAppEntity(id = 1, profileId = 1, packageName = "com.android.dialer", label = "Telepon")),
            stats = listOf(UsageStatEntity(id = 1, packageName = "com.instagram.android", label = "Instagram", dateKey = "2026-07-29", usedMinutes = 30, limitReached = true)),
        )

        val json = Gson().toJson(backup)
        val restored = Gson().fromJson(json, SelfTimerBackup::class.java)

        assertEquals("Weeknight", restored.profiles.single().name)
        assertEquals(DayMasks.WEEKDAYS, restored.schedules.single().dayMask)
        assertEquals(6 * 60, restored.alarms.single().alarmMinute)
        assertEquals("Instagram", restored.limits.single().label)
        assertEquals("Telepon", restored.whitelist.single().label)
        assertEquals("2026-07-29", restored.stats.single().dateKey)
    }

    @Test
    fun pinHashDoesNotStorePlainPin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hashPin("1234", salt)

        assertNotEquals("1234", hash)
        assertEquals(hash, PinHasher.hashPin("1234", salt))
        assertTrue(salt.isNotBlank())
    }
}

