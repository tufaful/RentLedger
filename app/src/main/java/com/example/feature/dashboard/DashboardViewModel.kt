package com.example.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.domain.model.DashboardSummary
import com.example.domain.model.Property
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.PortfolioRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val selectedPropertyId: String? = null,
    val annualMode: Boolean = false,
    val billingMonth: String = DateUtil.currentYearMonth(),
    val properties: List<Property> = emptyList(),
    val summary: DashboardSummary? = null,
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    portfolioRepository: PortfolioRepository,
    private val accountingRepository: AccountingRepository
) : ViewModel() {

    private val selectedPropertyId = MutableStateFlow<String?>(null)
    private val annualMode = MutableStateFlow(false)
    private val billingMonth = MutableStateFlow(DateUtil.currentYearMonth())

    private val filterFlow = combine(selectedPropertyId, annualMode, billingMonth) { p, a, m ->
        Triple(p, a, m)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        filterFlow,
        portfolioRepository.observeActiveProperties(),
        filterFlow.flatMapLatest { (propId, annual, month) ->
            accountingRepository.observeDashboardSummary(propId, month, annual)
        }
    ) { (propId, annual, month), properties, summary ->
        DashboardUiState(
            selectedPropertyId = propId,
            annualMode = annual,
            billingMonth = month,
            properties = properties,
            summary = summary,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun selectProperty(propertyId: String?) {
        selectedPropertyId.value = propertyId
    }

    fun setAnnualMode(annual: Boolean) {
        annualMode.value = annual
    }

    fun previousMonth() {
        billingMonth.value = DateUtil.previousBillingMonth(billingMonth.value, 1)
    }

    fun nextMonth() {
        val current = DateUtil.currentYearMonth()
        val candidate = DateUtil.nextBillingMonth(billingMonth.value, 1)
        if (candidate <= current) {
            billingMonth.value = candidate
        }
    }

    fun previousYear() {
        billingMonth.value = DateUtil.previousBillingMonth(billingMonth.value, 12)
    }

    fun nextYear() {
        val currentYear = DateUtil.currentYearMonth().take(4)
        val candidate = DateUtil.nextBillingMonth(billingMonth.value, 12)
        if (candidate.take(4) <= currentYear) {
            billingMonth.value = candidate.coerceAtMost(DateUtil.currentYearMonth())
        }
    }
}
