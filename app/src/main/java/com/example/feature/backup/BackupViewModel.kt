package com.example.feature.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.backup.BackupManager
import com.example.core.common.LocalizationHelper
import com.example.domain.model.BackupHistoryItem
import com.example.domain.repository.SystemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BackupUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val history: List<BackupHistoryItem> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class BackupViewModel(
    private val backupManager: BackupManager,
    private val systemRepositoryProvider: () -> SystemRepository,
    private val onRestoreSuccess: (String) -> Unit = {}
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private var pendingExportPassword: String = ""

    fun setPendingExportPassword(password: String) {
        pendingExportPassword = password
    }

    fun consumePendingExportPassword(): String {
        val value = pendingExportPassword
        pendingExportPassword = ""
        return value
    }

    val uiState: StateFlow<BackupUiState> = combine(
        systemRepositoryProvider().observeBackupHistory(),
        isBusy,
        statusMessage,
        errorMessage
    ) { history, busy, status, err ->
        BackupUiState(
            isLoading = false,
            isBusy = busy,
            history = history,
            statusMessage = status,
            errorMessage = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupUiState())

    fun exportBackup(
        context: Context,
        uri: Uri,
        password: String,
        fileName: String,
        bengaliNumerals: Boolean = false
    ) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching {
                val os = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException(
                        LocalizationHelper.localizedMsg("Unable to open destination file", "গন্তব্য ফাইল খোলা যায়নি")
                    )
                os.use { stream ->
                    val record = backupManager.createEncryptedBackup(stream, password, fileName)
                    systemRepositoryProvider().recordBackupHistory(record)
                    record
                }
            }.onSuccess { rec ->
                val kbStr = LocalizationHelper.toDisplayDigits(
                    maxOf(1L, rec.sizeBytes / 1024).toString(),
                    bengaliNumerals
                )
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Encrypted backup saved ($kbStr KB, verified).",
                    "এনক্রিপ্টেড ব্যাকআপ সংরক্ষিত হয়েছে ($kbStr KB, যাচাইকৃত)।"
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Backup export failed", "ব্যাকআপ রপ্তানি ব্যর্থ হয়েছে")
            }
            isBusy.value = false
        }
    }

    fun restoreBackup(context: Context, uri: Uri, password: String, fileName: String) {
        viewModelScope.launch {
            isBusy.value = true
            runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException(
                        LocalizationHelper.localizedMsg("Unable to read selected backup file", "নির্বাচিত ব্যাকআপ ফাইল পড়া যায়নি")
                    )
                input.use { stream ->
                    val record = backupManager.restoreEncryptedBackup(stream, password, fileName)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        systemRepositoryProvider().recordBackupHistory(record)
                        val msg = LocalizationHelper.localizedMsg(
                            "Backup restored and verified! All accounts and records are reloaded.",
                            "ব্যাকআপ পুনরুদ্ধার ও যাচাই সম্পন্ন! সকল হিসাব রিলোড হয়েছে।"
                        )
                        onRestoreSuccess(msg)
                        msg
                    }
                }
            }.onSuccess { msg ->
                statusMessage.value = msg
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Restore failed", "পুনরুদ্ধার ব্যর্থ হয়েছে")
            }
            isBusy.value = false
        }
    }

    fun clearMessages() {
        statusMessage.value = null
        errorMessage.value = null
    }
}
