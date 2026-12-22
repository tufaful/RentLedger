package com.example.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.LocalizationHelper
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.UserSettings
import com.example.core.designsystem.AppTheme
import com.example.core.designsystem.ThemeMode
import com.example.core.security.PinSecurityManager
import com.example.data.demo.DemoDataSeeder
import com.example.domain.model.AuditLog
import com.example.domain.model.OwnerProfile
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.SystemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val ownerProfile: OwnerProfile? = null,
    val auditLogs: List<AuditLog> = emptyList(),
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val settingsDataStore: SettingsDataStore,
    private val pinSecurityManager: PinSecurityManager,
    private val portfolioRepository: PortfolioRepository,
    systemRepository: SystemRepository,
    private val demoDataSeeder: DemoDataSeeder
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val transientState = combine(isBusy, statusMessage, errorMessage) { busy, status, err ->
        Triple(busy, status, err)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsDataStore.settingsFlow,
        portfolioRepository.observeOwnerProfile(),
        systemRepository.observeAuditLogs(),
        transientState
    ) { settings, owner, logs, (busy, status, err) ->
        SettingsUiState(
            settings = settings,
            ownerProfile = owner,
            auditLogs = logs,
            isBusy = busy,
            statusMessage = status,
            errorMessage = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    private fun isBn(): Boolean = uiState.value.settings.language == AppLanguage.BENGALI

    fun verifyCurrentPin(pin: String): Boolean {
        val s = uiState.value.settings
        return pinSecurityManager.verifyPin(pin, s.pinSaltBase64, s.pinHashBase64)
    }

    fun saveOwnerProfile(name: String, phone: String, email: String, business: String, address: String) {
        viewModelScope.launch {
            runCatching {
                portfolioRepository.saveOwnerProfile(name, phone, email, business, address)
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg("Owner profile saved.", "মালিকের প্রোফাইল সংরক্ষিত হয়েছে।", isBn())
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Failed to save owner profile", "মালিকের প্রোফাইল সংরক্ষণ করা যায়নি", isBn())
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsDataStore.setLanguage(language)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsDataStore.setThemeMode(mode)
        }
    }

    fun setAppTheme(theme: AppTheme) {
        viewModelScope.launch {
            settingsDataStore.setAppTheme(theme)
        }
    }

    fun setBengaliNumerals(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setBengaliNumerals(enabled)
        }
    }

    fun setDatePattern(pattern: String) {
        viewModelScope.launch {
            settingsDataStore.setDatePattern(pattern)
        }
    }

    fun setupPin(pin: String) {
        viewModelScope.launch {
            runCatching {
                val (salt, hash) = pinSecurityManager.hashPin(pin)
                settingsDataStore.savePinCredentials(salt, hash, pin.length)
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg("App PIN lock updated.", "অ্যাপ পিন লক সংরক্ষিত হয়েছে।", isBn())
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Invalid PIN", "অবৈধ পিন", isBn())
            }
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            settingsDataStore.disablePinLock()
            statusMessage.value = LocalizationHelper.localizedMsg("App PIN lock disabled.", "অ্যাপ পিন লক বন্ধ হয়েছে।", isBn())
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setBiometricEnabled(enabled)
        }
    }

    fun resetDemoData() {
        if (isBusy.value) return
        viewModelScope.launch {
            isBusy.value = true
            clearMessages()
            runCatching {
                demoDataSeeder.resetToDemoData()
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Realistic demo portfolio loaded and balanced.",
                    "বাস্তবসম্মত ডেমো ডেটা লোড ও ব্যালেন্স সম্পন্ন হয়েছে।",
                    isBn()
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Failed to reset demo data", "ডেমো ডেটা রিসেট করা যায়নি", isBn())
            }
            isBusy.value = false
        }
    }

    fun clearAllBusinessData() {
        if (isBusy.value) return
        viewModelScope.launch {
            isBusy.value = true
            clearMessages()
            runCatching {
                demoDataSeeder.clearAllBusinessData()
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "All business data cleared. Chart of Accounts preserved.",
                    "সকল ব্যবসার ডেটা মুছে ফেলা হয়েছে। হিসাবের তালিকা সংরক্ষিত আছে।",
                    isBn()
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Failed to clear business data", "ডেটা মুছে ফেলা যায়নি", isBn())
            }
            isBusy.value = false
        }
    }

    fun clearMessages() {
        statusMessage.value = null
        errorMessage.value = null
    }
}
