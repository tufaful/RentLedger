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
    val totalEntryCount: Int = 0,
    val trialBalance: TrialBalanceReport = TrialBalanceReport(emptyList(), 0L, 0L),
    val selectedFilter: LedgerSourceFilter = LedgerSourceFilter.ALL,
    val searchQuery: String = "",
    val selectedMonth: String? = null
)

class LedgerViewModel(
    accountingRepository: AccountingRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(LedgerSourceFilter.ALL)
    private val searchFlow = MutableStateFlow("")
    private val monthFlow = MutableStateFlow<String?>(null)

    private val controlsFlow = combine(filterFlow, searchFlow, monthFlow) { filter, query, month ->
        Triple(filter, query, month)
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        accountingRepository.observeAccounts(),
        accountingRepository.observeJournalEntriesWithLines(),
        accountingRepository.observeTrialBalance(),
        controlsFlow
    ) { accounts, entries, trialBalance, (filter, query, selectedMonth) ->
        val accountMap = accounts.associateBy { it.id }
        val q = query.trim()
        val filtered = entries.filter { item ->
            val matchesSource = when (filter) {
                LedgerSourceFilter.ALL -> true
                LedgerSourceFilter.CHARGE -> item.entry.sourceType.contains("CHARGE") || item.entry.sourceType.contains("ADJUSTMENT")
                LedgerSourceFilter.PAYMENT -> item.entry.sourceType.contains("PAYMENT") || item.entry.sourceType.contains("ADVANCE")
                LedgerSourceFilter.DEPOSIT -> item.entry.sourceType.contains("DEPOSIT")
                LedgerSourceFilter.EXPENSE -> item.entry.sourceType.contains("EXPENSE")
                LedgerSourceFilter.REVERSAL -> item.entry.reversalOfEntryId != null || item.entry.isReversed
            }
            if (!matchesSource) return@filter false
            if (selectedMonth != null && !item.entry.transactionDateIso.startsWith(selectedMonth)) return@filter false
            if (q.isEmpty()) return@filter true
            item.entry.description.contains(q, ignoreCase = true) ||
                item.entry.entryNumber.contains(q, ignoreCase = true) ||
                item.entry.sourceType.contains(q, ignoreCase = true) ||
                item.lines.any { line ->
                    val acc = accountMap[line.accountId]
                    acc?.name?.contains(q, ignoreCase = true) == true ||
                        acc?.code?.contains(q, ignoreCase = true) == true
                }
        }
        LedgerUiState(
            isLoading = false,
            accounts = accounts,
            entries = filtered,
            totalEntryCount = entries.size,
            trialBalance = trialBalance,
            selectedFilter = filter,
            searchQuery = query,
            selectedMonth = selectedMonth
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LedgerUiState())

    fun setFilter(filter: LedgerSourceFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchFlow.value = query
    }

    fun setSelectedMonth(month: String?) {
        monthFlow.value = month
    }

    fun resetFilters() {
        filterFlow.value = LedgerSourceFilter.ALL
        searchFlow.value = ""
        monthFlow.value = null
    }
}
