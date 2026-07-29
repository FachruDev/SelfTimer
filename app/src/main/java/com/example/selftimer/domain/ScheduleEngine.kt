package com.example.selftimer.domain

import com.example.selftimer.data.DayMasks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class ScheduleRule(
    val profileId: Long,
    val profileName: String,
    val isActive: Boolean,
    val dayMask: Int,
    val startMinute: Int,
    val endMinute: Int,
    val obstacleCount: Int,
)

data class ActiveSchedule(
    val rule: ScheduleRule,
    val startedAt: LocalDateTime,
    val endsAt: LocalDateTime,
    val hasOverlap: Boolean,
)

object ScheduleEngine {
    fun activeScheduleAt(rules: List<ScheduleRule>, at: LocalDateTime): ActiveSchedule? {
        val candidates = rules
            .filter { it.isActive && it.dayMask != 0 }
            .mapNotNull { activeWindowFor(it, at) }
            .sortedByDescending { it.startedAt }

        return candidates.firstOrNull()?.copy(hasOverlap = candidates.size > 1)
    }

    fun nextScheduleStart(rules: List<ScheduleRule>, at: LocalDateTime): LocalDateTime? {
        return (0..7).mapNotNull { offset ->
            val date = at.toLocalDate().plusDays(offset.toLong())
            rules.filter { it.isActive && isDaySelected(it.dayMask, date.dayOfWeek) }
                .map { date.atMinuteOfDay(it.startMinute) }
                .filter { it.isAfter(at) || it.isEqual(at) }
                .minOrNull()
        }.minOrNull()
    }

    fun minutesToLabel(minutes: Int): String {
        val hour = minutes.coerceIn(0, 1439) / 60
        val minute = minutes.coerceIn(0, 1439) % 60
        return "%02d:%02d".format(hour, minute)
    }

    fun labelToMinutes(label: String): Int? {
        val parts = label.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun dayLabel(dayMask: Int): String {
        if (dayMask == DayMasks.EVERYDAY) return "Setiap hari"
        if (dayMask == DayMasks.WEEKDAYS) return "Senin-Jumat"
        val labels = DayOfWeek.values().filter { isDaySelected(dayMask, it) }
            .joinToString(", ") { it.shortIndonesianLabel() }
        return labels.ifBlank { "Belum dipilih" }
    }

    fun isDaySelected(dayMask: Int, dayOfWeek: DayOfWeek): Boolean {
        val bit = when (dayOfWeek) {
            DayOfWeek.MONDAY -> DayMasks.MONDAY
            DayOfWeek.TUESDAY -> DayMasks.TUESDAY
            DayOfWeek.WEDNESDAY -> DayMasks.WEDNESDAY
            DayOfWeek.THURSDAY -> DayMasks.THURSDAY
            DayOfWeek.FRIDAY -> DayMasks.FRIDAY
            DayOfWeek.SATURDAY -> DayMasks.SATURDAY
            DayOfWeek.SUNDAY -> DayMasks.SUNDAY
        }
        return dayMask and bit != 0
    }

    private fun activeWindowFor(rule: ScheduleRule, at: LocalDateTime): ActiveSchedule? {
        val currentDate = at.toLocalDate()
        val todayWindow = windowForDate(rule, currentDate)
        val yesterdayWindow = windowForDate(rule, currentDate.minusDays(1))
        return listOfNotNull(todayWindow, yesterdayWindow)
            .firstOrNull { !at.isBefore(it.startedAt) && at.isBefore(it.endsAt) }
    }

    private fun windowForDate(rule: ScheduleRule, date: LocalDate): ActiveSchedule? {
        if (!isDaySelected(rule.dayMask, date.dayOfWeek)) return null
        val start = date.atMinuteOfDay(rule.startMinute)
        val endDate = if (rule.endMinute <= rule.startMinute) date.plusDays(1) else date
        val end = endDate.atMinuteOfDay(rule.endMinute)
        return ActiveSchedule(rule = rule, startedAt = start, endsAt = end, hasOverlap = false)
    }

    private fun LocalDate.atMinuteOfDay(minutes: Int): LocalDateTime =
        atTime(LocalTime.of(minutes.coerceIn(0, 1439) / 60, minutes.coerceIn(0, 1439) % 60))

    private fun DayOfWeek.shortIndonesianLabel(): String = when (this) {
        DayOfWeek.MONDAY -> "Sen"
        DayOfWeek.TUESDAY -> "Sel"
        DayOfWeek.WEDNESDAY -> "Rab"
        DayOfWeek.THURSDAY -> "Kam"
        DayOfWeek.FRIDAY -> "Jum"
        DayOfWeek.SATURDAY -> "Sab"
        DayOfWeek.SUNDAY -> "Min"
    }
}
