package com.example.selftimer

import com.example.selftimer.data.DayMasks
import com.example.selftimer.domain.FormValidators
import com.example.selftimer.domain.ScheduleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormValidatorsTest {
    @Test
    fun timeValidatorAcceptsValidHourAndRejectsInvalidHour() {
        assertEquals(21 * 60, ScheduleEngine.labelToMinutes("21:00"))
        assertNull(ScheduleEngine.labelToMinutes("25:99"))
    }

    @Test
    fun profileFormRejectsMissingCoreFields() {
        val validation = FormValidators.validateProfile(
            name = "",
            dayMask = 0,
            startLabel = "25:99",
            endLabel = "21:00",
            obstacleLabel = "0",
            alarmEnabled = true,
            alarmLabel = "aa:bb",
        )

        assertFalse(validation.isValid)
        assertEquals("Nama profile wajib diisi.", validation.nameError)
        assertEquals("Pilih minimal satu hari.", validation.dayError)
        assertEquals("Format jam mulai belum valid.", validation.startError)
        assertEquals("Obstacle harus 1-50.", validation.obstacleError)
        assertEquals("Format alarm belum valid.", validation.alarmError)
    }

    @Test
    fun profileFormRejectsSameStartAndEnd() {
        val validation = FormValidators.validateProfile(
            name = "Weeknight",
            dayMask = DayMasks.WEEKDAYS,
            startLabel = "21:00",
            endLabel = "21:00",
            obstacleLabel = "20",
            alarmEnabled = false,
            alarmLabel = "",
        )

        assertFalse(validation.isValid)
        assertEquals("Jam mulai dan selesai tidak boleh sama.", validation.endError)
    }

    @Test
    fun profileFormAllowsOvernightSchedule() {
        val validation = FormValidators.validateProfile(
            name = "Weeknight",
            dayMask = DayMasks.WEEKDAYS,
            startLabel = "21:00",
            endLabel = "05:00",
            obstacleLabel = "20",
            alarmEnabled = true,
            alarmLabel = "06:00",
        )

        assertTrue(validation.isValid)
    }

    @Test
    fun limitFormRejectsEmptyPackageAndZeroMinute() {
        val validation = FormValidators.validateLimit(
            label = "",
            packageName = "",
            minutes = "0",
        )

        assertFalse(validation.isValid)
        assertEquals("Label app wajib diisi.", validation.error("label"))
        assertEquals("Package name wajib diisi.", validation.error("packageName"))
        assertEquals("Limit minimal 1 menit.", validation.error("minutes"))
    }

    @Test
    fun whitelistFormRejectsEmptyFields() {
        val validation = FormValidators.validateWhitelist(label = "", packageName = "")

        assertFalse(validation.isValid)
        assertEquals("Label app wajib diisi.", validation.error("label"))
        assertEquals("Package name wajib diisi.", validation.error("packageName"))
    }

    @Test
    fun pinValidatorRequiresFourDigits() {
        assertEquals("PIN minimal 4 digit.", FormValidators.validatePin("123"))
        assertNull(FormValidators.validatePin("1234"))
    }

    @Test
    fun backupValidatorRejectsBlankAndBrokenJson() {
        assertEquals("JSON backup wajib diisi.", FormValidators.validateBackupJson(""))
        assertEquals("JSON backup belum valid.", FormValidators.validateBackupJson("{broken"))
        assertNull(FormValidators.validateBackupJson("""{"version":1}"""))
    }
}

