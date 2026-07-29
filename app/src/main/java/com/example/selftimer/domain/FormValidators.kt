package com.example.selftimer.domain

import com.google.gson.JsonParser

data class ProfileFormValidation(
    val nameError: String? = null,
    val dayError: String? = null,
    val startError: String? = null,
    val endError: String? = null,
    val obstacleError: String? = null,
    val alarmError: String? = null,
) {
    val isValid: Boolean
        get() = listOf(nameError, dayError, startError, endError, obstacleError, alarmError).all { it == null }
}

data class SimpleFormValidation(
    val errors: Map<String, String?>,
) {
    val isValid: Boolean
        get() = errors.values.all { it == null }

    fun error(key: String): String? = errors[key]
}

object FormValidators {
    fun validateProfile(
        name: String,
        dayMask: Int,
        startLabel: String,
        endLabel: String,
        obstacleLabel: String,
        alarmEnabled: Boolean,
        alarmLabel: String,
    ): ProfileFormValidation {
        val startMinute = ScheduleEngine.labelToMinutes(startLabel)
        val endMinute = ScheduleEngine.labelToMinutes(endLabel)
        val obstacle = obstacleLabel.toIntOrNull()
        val alarmMinute = ScheduleEngine.labelToMinutes(alarmLabel)

        return ProfileFormValidation(
            nameError = if (name.isBlank()) "Nama profile wajib diisi." else null,
            dayError = if (dayMask == 0) "Pilih minimal satu hari." else null,
            startError = if (startMinute == null) "Format jam mulai belum valid." else null,
            endError = when {
                endMinute == null -> "Format jam selesai belum valid."
                startMinute != null && startMinute == endMinute -> "Jam mulai dan selesai tidak boleh sama."
                else -> null
            },
            obstacleError = if (obstacle == null || obstacle !in 1..50) "Obstacle harus 1-50." else null,
            alarmError = if (alarmEnabled && alarmMinute == null) "Format alarm belum valid." else null,
        )
    }

    fun validateLimit(label: String, packageName: String, minutes: String): SimpleFormValidation {
        val minuteValue = minutes.toIntOrNull()
        return SimpleFormValidation(
            mapOf(
                "label" to if (label.isBlank()) "Label app wajib diisi." else null,
                "packageName" to if (packageName.isBlank()) "Package name wajib diisi." else null,
                "minutes" to if (minuteValue == null || minuteValue < 1) "Limit minimal 1 menit." else null,
            ),
        )
    }

    fun validateWhitelist(label: String, packageName: String): SimpleFormValidation =
        SimpleFormValidation(
            mapOf(
                "label" to if (label.isBlank()) "Label app wajib diisi." else null,
                "packageName" to if (packageName.isBlank()) "Package name wajib diisi." else null,
            ),
        )

    fun validateManualStat(label: String, packageName: String, minutes: String): SimpleFormValidation {
        val minuteValue = minutes.toIntOrNull()
        return SimpleFormValidation(
            mapOf(
                "label" to if (label.isBlank()) "Label app wajib diisi." else null,
                "packageName" to if (packageName.isBlank()) "Package name wajib diisi." else null,
                "minutes" to if (minuteValue == null || minuteValue < 0) "Durasi minimal 0 menit." else null,
            ),
        )
    }

    fun validatePin(pin: String): String? =
        if (pin.length < 4) "PIN minimal 4 digit." else null

    fun validateBackupJson(json: String): String? {
        if (json.isBlank()) return "JSON backup wajib diisi."
        return runCatching { JsonParser.parseString(json) }
            .fold(
                onSuccess = { null },
                onFailure = { "JSON backup belum valid." },
            )
    }
}

