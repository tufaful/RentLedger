package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
    val bengaliNumerals: Boolean = false,
    val datePattern: String = "dd MMM yyyy",
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinSaltBase64: String? = null,
    val pinHashBase64: String? = null,
    val demoSeeded: Boolean = false
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BENGALI_NUMERALS = booleanPreferencesKey("bengali_numerals")
        val DATE_PATTERN = stringPreferencesKey("date_pattern")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val DEMO_SEEDED = booleanPreferencesKey("demo_seeded")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            language = AppLanguage.entries.firstOrNull { it.tag == prefs[Keys.LANGUAGE] }
                ?: AppLanguage.ENGLISH,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.LIGHT,
            bengaliNumerals = prefs[Keys.BENGALI_NUMERALS] ?: false,
            datePattern = prefs[Keys.DATE_PATTERN] ?: "dd MMM yyyy",
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            pinSaltBase64 = prefs[Keys.PIN_SALT],
            pinHashBase64 = prefs[Keys.PIN_HASH],
            demoSeeded = prefs[Keys.DEMO_SEEDED] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBengaliNumerals(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BENGALI_NUMERALS] = enabled }
    }

    suspend fun setDatePattern(pattern: String) {
        context.settingsDataStore.edit { it[Keys.DATE_PATTERN] = pattern }
    }

    suspend fun savePinCredentials(saltBase64: String, hashBase64: String) {
        context.settingsDataStore.edit {
            it[Keys.PIN_SALT] = saltBase64
            it[Keys.PIN_HASH] = hashBase64
            it[Keys.PIN_ENABLED] = true
        }
    }

    suspend fun disablePinLock() {
        context.settingsDataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it[Keys.BIOMETRIC_ENABLED] = false
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.PIN_HASH)
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setDemoSeeded(seeded: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEMO_SEEDED] = seeded }
    }
}
