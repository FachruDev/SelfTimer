package com.example.selftimer.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.selftimer.domain.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.selfTimerDataStore by preferencesDataStore(name = "self_timer_settings")

data class PinState(
    val salt: String = "",
    val hash: String = "",
    val updatedAt: Long = 0,
) {
    val isConfigured: Boolean = salt.isNotBlank() && hash.isNotBlank()
}

class SettingsStore(private val context: Context) {
    private val pinSaltKey = stringPreferencesKey("pin_salt")
    private val pinHashKey = stringPreferencesKey("pin_hash")
    private val pinUpdatedAtKey = stringPreferencesKey("pin_updated_at")
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed")

    val pinState: Flow<PinState> = context.selfTimerDataStore.data.map { preferences ->
        PinState(
            salt = preferences[pinSaltKey].orEmpty(),
            hash = preferences[pinHashKey].orEmpty(),
            updatedAt = preferences[pinUpdatedAtKey]?.toLongOrNull() ?: 0,
        )
    }

    val onboardingCompleted: Flow<Boolean> = context.selfTimerDataStore.data.map { preferences ->
        preferences[onboardingCompletedKey] ?: false
    }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hashPin(pin, salt)
        context.selfTimerDataStore.edit { preferences ->
            preferences[pinSaltKey] = salt
            preferences[pinHashKey] = hash
            preferences[pinUpdatedAtKey] = System.currentTimeMillis().toString()
        }
    }

    suspend fun verifyPin(pin: String, state: PinState): Boolean =
        state.isConfigured && PinHasher.hashPin(pin, state.salt) == state.hash

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.selfTimerDataStore.edit { preferences ->
            preferences[onboardingCompletedKey] = completed
        }
    }
}
