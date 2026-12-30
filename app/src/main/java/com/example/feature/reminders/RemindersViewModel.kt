package com.example.feature.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.domain.model.Reminder
import com.example.domain.repository.SystemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RemindersUiState(
    val isLoading: Boolean = true,
    val reminders: List<Reminder> = emptyList(),
    val statusMessage: String? = null
)

class RemindersViewModel(
    private val systemRepository: SystemRepository
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private var isBengali: Boolean = false
    private var bengaliNumerals: Boolean = false
    private var hasInitialSynced: Boolean = false

    fun setLanguagePrefs(isBengali: Boolean, bengaliNumerals: Boolean) {
        val changed = this.isBengali != isBengali || this.bengaliNumerals != bengaliNumerals
        this.isBengali = isBengali
        this.bengaliNumerals = bengaliNumerals
        if (!hasInitialSynced || changed) {
            hasInitialSynced = true
            refreshReminders(showToast = false)
        }
    }

    val uiState: StateFlow<RemindersUiState> = combine(
        systemRepository.observeReminders(),
        statusMessage
    ) { list, msg ->
        RemindersUiState(
            isLoading = false,
            reminders = list,
            statusMessage = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RemindersUiState())

    fun refreshReminders(showToast: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                systemRepository.refreshAutomatedReminders(
                    todayIso = DateUtil.todayIso(),
                    isBengali = isBengali,
                    bengaliNumerals = bengaliNumerals
                )
            }.onSuccess {
                if (showToast) {
                    statusMessage.value = LocalizationHelper.localizedMsg(
                        "Automated rent & expiry reminders synced.",
                        "স্বয়ংক্রিয় ভাড়া ও মেয়াদ রিমাইন্ডার আপডেট হয়েছে।",
                        isBengali
                    )
                }
            }.onFailure { err ->
                if (showToast) {
                    val fallback = LocalizationHelper.localizedMsg(
                        "Failed to sync reminders. Please try again.",
                        "রিমাইন্ডার আপডেট করা যায়নি। আবার চেষ্টা করুন।",
                        isBengali
                    )
                    statusMessage.value = com.example.core.common.ErrorMessageFormatter.format(
                        err.message ?: fallback,
                        isBengali,
                        bengaliNumerals
                    )
                }
            }
        }
    }

    fun markCompleted(id: String) {
        viewModelScope.launch {
            systemRepository.markReminderCompleted(id)
        }
    }

    fun dismiss(id: String) {
        viewModelScope.launch {
            systemRepository.dismissReminder(id)
        }
    }

    fun clearMessage() {
        statusMessage.value = null
    }
}
