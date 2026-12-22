package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.AppTheme
import com.example.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "rentledger_settings")

enum class AppLanguage(val tag: String, val displayName: String) {
    ENGLISH("en", "English"),
    BENGALI("bn", "বাংলা")
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val appTheme: AppTheme = AppTheme.BURGUNDY,
    val bengaliNumerals: Boolean = false,
    val datePattern: String = "dd MMM yyyy",
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinSaltBase64: String? = null,
    val pinHashBase64: String? = null,
    val pinLength: Int = 6,
    val pinFailedAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val demoSeeded: Boolean = false
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_THEME = stringPreferencesKey("app_theme")
        val BENGALI_NUMERALS = booleanPreferencesKey("bengali_numerals")
        val DATE_PATTERN = stringPreferencesKey("date_pattern")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val DEMO_SEEDED = booleanPreferencesKey("demo_seeded")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            language = AppLanguage.entries.firstOrNull { it.tag == prefs[Keys.LANGUAGE] }
                ?: AppLanguage.ENGLISH,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.LIGHT,
            appTheme = AppTheme.entries.firstOrNull { it.name == prefs[Keys.APP_THEME] }
                ?: AppTheme.BURGUNDY,
            bengaliNumerals = prefs[Keys.BENGALI_NUMERALS] ?: false,
            datePattern = prefs[Keys.DATE_PATTERN] ?: "dd MMM yyyy",
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            pinSaltBase64 = prefs[Keys.PIN_SALT],
            pinHashBase64 = prefs[Keys.PIN_HASH],
            pinLength = (prefs[Keys.PIN_LENGTH] ?: 6).coerceIn(4, 8),
            pinFailedAttempts = prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0,
            pinLockoutUntilMillis = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L,
            demoSeeded = prefs[Keys.DEMO_SEEDED] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppTheme(theme: AppTheme) {
        context.settingsDataStore.edit { it[Keys.APP_THEME] = theme.name }
    }

    suspend fun setBengaliNumerals(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BENGALI_NUMERALS] = enabled }
    }

    suspend fun setDatePattern(pattern: String) {
        context.settingsDataStore.edit { it[Keys.DATE_PATTERN] = pattern }
    }

    suspend fun savePinCredentials(saltBase64: String, hashBase64: String, pinLength: Int = 6) {
        context.settingsDataStore.edit {
            it[Keys.PIN_SALT] = saltBase64
            it[Keys.PIN_HASH] = hashBase64
            it[Keys.PIN_LENGTH] = pinLength.coerceIn(4, 8)
            it[Keys.PIN_ENABLED] = true
            it[Keys.PIN_FAILED_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordFailedPinAttempt(maxAttemptsBeforeLockout: Int = 5): Pair<Int, Long> {
        var newAttempts = 0
        var lockoutUntil = 0L
        context.settingsDataStore.edit { prefs ->
            newAttempts = (prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0) + 1
            prefs[Keys.PIN_FAILED_ATTEMPTS] = newAttempts
            if (newAttempts >= maxAttemptsBeforeLockout) {
                val multiplier = ((newAttempts - maxAttemptsBeforeLockout) / maxAttemptsBeforeLockout) + 1
                val durationMs = (30_000L * multiplier).coerceAtMost(300_000L)
                lockoutUntil = System.currentTimeMillis() + durationMs
                prefs[Keys.PIN_LOCKOUT_UNTIL] = lockoutUntil
            }
        }
        return newAttempts to lockoutUntil
    }

    suspend fun resetPinLockout() {
        context.settingsDataStore.edit {
            it[Keys.PIN_FAILED_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun disablePinLock() {
        context.settingsDataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it[Keys.BIOMETRIC_ENABLED] = false
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.PIN_HASH)
            it[Keys.PIN_LENGTH] = 6
            it[Keys.PIN_FAILED_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setDemoSeeded(seeded: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEMO_SEEDED] = seeded }
    }
}
