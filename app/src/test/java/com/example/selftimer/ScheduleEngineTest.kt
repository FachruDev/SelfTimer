package com.example.selftimer

import com.example.selftimer.data.DayMasks
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.domain.ScheduleRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleEngineTest {
    @Test
    fun weekdaysOvernightIsActiveAfterStartAndBeforeEnd() {
        val rule = weeknightRule()

        val mondayNight = LocalDateTime.of(2026, 7, 27, 22, 0)
        val tuesdayMorning = LocalDateTime.of(2026, 7, 28, 4, 30)

        assertNotNull(ScheduleEngine.activeScheduleAt(listOf(rule), mondayNight))
        assertNotNull(ScheduleEngine.activeScheduleAt(listOf(rule), tuesdayMorning))
    }

    @Test
    fun weekdaysOvernightIsNotActiveAfterEnd() {
        val rule = weeknightRule()

        val afterEnd = LocalDateTime.of(2026, 7, 28, 5, 1)

        assertNull(ScheduleEngine.activeScheduleAt(listOf(rule), afterEnd))
    }

    @Test
    fun weekendOnlyDoesNotTriggerOnWeekday() {
        val rule = weeknightRule(dayMask = DayMasks.SATURDAY or DayMasks.SUNDAY)

        val mondayNight = LocalDateTime.of(2026, 7, 27, 22, 0)

        assertNull(ScheduleEngine.activeScheduleAt(listOf(rule), mondayNight))
    }

    @Test
    fun nonOvernightScheduleWorksWithinSameDay() {
        val rule = weeknightRule(startMinute = 9 * 60, endMinute = 17 * 60)

        val within = LocalDateTime.of(2026, 7, 27, 12, 0)
        val outside = LocalDateTime.of(2026, 7, 27, 18, 0)

        assertNotNull(ScheduleEngine.activeScheduleAt(listOf(rule), within))
        assertNull(ScheduleEngine.activeScheduleAt(listOf(rule), outside))
    }

    @Test
    fun overlapChoosesMostRecentStart() {
        val early = weeknightRule(profileId = 1, name = "Early", startMinute = 20 * 60, endMinute = 5 * 60)
        val later = weeknightRule(profileId = 2, name = "Later", startMinute = 21 * 60, endMinute = 6 * 60)

        val active = ScheduleEngine.activeScheduleAt(
            listOf(early, later),
            LocalDateTime.of(2026, 7, 27, 22, 0),
        )

        assertEquals(2L, active?.rule?.profileId)
        assertTrue(active?.hasOverlap == true)
    }

    @Test
    fun timeLabelsRoundTrip() {
        assertEquals("06:00", ScheduleEngine.minutesToLabel(360))
        assertEquals(21 * 60, ScheduleEngine.labelToMinutes("21:00"))
        assertEquals(null, ScheduleEngine.labelToMinutes("25:99"))
    }

    @Test
    fun disabledRulesAreIgnored() {
        val disabled = weeknightRule(active = false)

        val active = ScheduleEngine.activeScheduleAt(
            listOf(disabled),
            LocalDateTime.of(2026, 7, 27, 22, 0),
        )

        assertNull(active)
        assertFalse(disabled.isActive)
    }

    private fun weeknightRule(
        profileId: Long = 1,
        name: String = "Weeknight",
        active: Boolean = true,
        dayMask: Int = DayMasks.WEEKDAYS,
        startMinute: Int = 21 * 60,
        endMinute: Int = 5 * 60,
    ) = ScheduleRule(
        profileId = profileId,
        profileName = name,
        isActive = active,
        dayMask = dayMask,
        startMinute = startMinute,
        endMinute = endMinute,
        obstacleCount = 20,
    )
}
