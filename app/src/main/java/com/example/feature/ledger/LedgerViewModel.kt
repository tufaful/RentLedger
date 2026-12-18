package com.example.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Account
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.TrialBalanceReport
import com.example.domain.repository.AccountingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class LedgerSourceFilter(val label: String) {
    ALL("All"),
    CHARGE("Charges"),
    PAYMENT("Payments"),
    DEPOSIT("Deposits"),
    EXPENSE("Expenses"),
    REVERSAL("Reversals")
}

data class LedgerUiState(
    val isLoading: Boolean = true,
    val accounts: List<Account> = emptyList(),
    val entries: List<JournalEntryWithLines> = emptyList(),
    val trialBalance: TrialBalanceReport = TrialBalanceReport(emptyList(), 0L, 0L),
    val selectedFilter: LedgerSourceFilter = LedgerSourceFilter.ALL
)

class LedgerViewModel(
    accountingRepository: AccountingRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(LedgerSourceFilter.ALL)

    val uiState: StateFlow<LedgerUiState> = combine(
        accountingRepository.observeAccounts(),
        accountingRepository.observeJournalEntriesWithLines(),
        accountingRepository.observeTrialBalance(),
        filterFlow
    ) { accounts, entries, trialBalance, filter ->
        val filtered = when (filter) {
            LedgerSourceFilter.ALL -> entries
            LedgerSourceFilter.CHARGE -> entries.filter { it.entry.sourceType.contains("CHARGE") || it.entry.sourceType.contains("ADJUSTMENT") }
            LedgerSourceFilter.PAYMENT -> entries.filter { it.entry.sourceType.contains("PAYMENT") || it.entry.sourceType.contains("ADVANCE") }
            LedgerSourceFilter.DEPOSIT -> entries.filter { it.entry.sourceType.contains("DEPOSIT") }
            LedgerSourceFilter.EXPENSE -> entries.filter { it.entry.sourceType.contains("EXPENSE") }
            LedgerSourceFilter.REVERSAL -> entries.filter { it.entry.reversalOfEntryId != null || it.entry.isReversed }
        }
        LedgerUiState(
            isLoading = false,
            accounts = accounts,
            entries = filtered,
            trialBalance = trialBalance,
            selectedFilter = filter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LedgerUiState())

    fun setFilter(filter: LedgerSourceFilter) {
        filterFlow.value = filter
    }
}
