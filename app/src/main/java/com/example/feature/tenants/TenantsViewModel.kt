package com.example.feature.tenants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Charge
import com.example.domain.model.Payment
import com.example.domain.model.Property
import com.example.domain.model.RentTerm
import com.example.domain.model.Tenancy
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.UnitItem
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TenantFilter { ALL, DUE, ADVANCE, PAID }

data class TenantsUiState(
    val summaries: List<TenantFinancialSummary> = emptyList(),
    val tenancies: List<Tenancy> = emptyList(),
    val units: List<UnitItem> = emptyList(),
    val properties: List<Property> = emptyList(),
    val charges: List<Charge> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val selectedFilter: TenantFilter = TenantFilter.ALL,
    val searchQuery: String = "",
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val isLoading: Boolean = true
)

class TenantsViewModel(
    private val tenantRepository: TenantRepository,
    portfolioRepository: PortfolioRepository,
    billingRepository: BillingRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TenantFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val _lastPostedJournalEntryId = MutableStateFlow<String?>(null)
    val lastPostedJournalEntryId: StateFlow<String?> = _lastPostedJournalEntryId

    val uiState: StateFlow<TenantsUiState> = combine(
        tenantRepository.observeAllTenantSummaries(),
        tenantRepository.observeAllTenancies(),
        portfolioRepository.observeAllUnits(),
        portfolioRepository.observeAllProperties(),
        billingRepository.observeAllCharges(),
        paymentRepository.observeAllPayments(),
        selectedFilter,
        searchQuery,
        errorMessage,
        statusMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        TenantsUiState(
            summaries = values[0] as List<TenantFinancialSummary>,
            tenancies = values[1] as List<Tenancy>,
            units = values[2] as List<UnitItem>,
            properties = values[3] as List<Property>,
            charges = values[4] as List<Charge>,
            payments = values[5] as List<Payment>,
            selectedFilter = values[6] as TenantFilter,
            searchQuery = values[7] as String,
            errorMessage = values[8] as String?,
            statusMessage = values[9] as String?,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TenantsUiState()
    )

    fun setFilter(filter: TenantFilter) {
        selectedFilter.value = filter
    }

    fun setSearch(query: String) {
        searchQuery.value = query
    }

    fun consumePostedVoucher() {
        _lastPostedJournalEntryId.value = null
    }

    fun clearMessages() {
        errorMessage.value = null
        statusMessage.value = null
    }

    fun observeRentTerms(tenancyId: String) = tenantRepository.observeRentTerms(tenancyId)

    fun saveTenant(
        id: String?,
        fullName: String,
        mobile: String,
        address: String,
        photoUri: String?,
        identityType: String?,
        identityNumber: String?,
        emergencyName: String?,
        emergencyPhone: String?,
        notes: String
    ) {
        viewModelScope.launch {
            runCatching {
                tenantRepository.saveTenant(
                    id = id,
                    fullName = fullName,
                    mobileNumber = mobile,
                    address = address,
                    photoUri = photoUri,
                    identityType = identityType,
                    identityNumberMasked = identityNumber,
                    emergencyContactName = emergencyName,
                    emergencyContactPhone = emergencyPhone,
                    notes = notes
                )
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Saved tenant ${it.fullName}",
                    "ভাড়াটিয়া ${it.fullName} সংরক্ষিত হয়েছে"
                )
            }.onFailure {
                errorMessage.value = it.message
            }
        }
    }

    fun archiveTenant(tenantId: String, archived: Boolean) {
        viewModelScope.launch {
            runCatching { tenantRepository.archiveTenant(tenantId, archived) }
                .onFailure { errorMessage.value = it.message }
        }
    }

    fun addRentRevision(tenancyId: String, newRentText: String, effectiveFromIso: String, reason: String) {
        val newRentPoisha = MoneyFormatter.parseBdtToPoisha(newRentText)
        if (newRentPoisha == null || newRentPoisha <= 0L) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid positive rent amount",
                "সঠিক ধনাত্মক ভাড়ার পরিমাণ লিখুন"
            )
            return
        }
        val normalizedEffectiveIso = DateUtil.normalizeIsoDateOrNull(effectiveFromIso)
        if (normalizedEffectiveIso == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid effective date (YYYY-MM-DD)",
                "সঠিক কার্যকর তারিখ লিখুন (YYYY-MM-DD)"
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                tenantRepository.updateRentTerm(tenancyId, newRentPoisha, normalizedEffectiveIso, reason)
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "New rent term added effective $normalizedEffectiveIso",
                    "$normalizedEffectiveIso থেকে কার্যকর নতুন ভাড়া যোগ হয়েছে"
                )
            }.onFailure {
                errorMessage.value = it.message
            }
        }
    }

    fun endTenancy(tenancyId: String, endDateIso: String, terminate: Boolean, reason: String?) {
        val normalizedEndDateIso = if (endDateIso.isBlank()) DateUtil.todayIso() else DateUtil.normalizeIsoDateOrNull(endDateIso)
        if (normalizedEndDateIso == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid end date (YYYY-MM-DD)",
                "সঠিক সমাপ্তির তারিখ লিখুন (YYYY-MM-DD)"
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                tenantRepository.endOrTerminateTenancy(tenancyId, normalizedEndDateIso, terminate, reason)
            }.onSuccess {
                statusMessage.value = if (terminate) {
                    LocalizationHelper.localizedMsg("Tenancy terminated", "ভাড়া চুক্তি বাতিল হয়েছে")
                } else {
                    LocalizationHelper.localizedMsg("Tenancy ended", "ভাড়া চুক্তি সমাপ্ত হয়েছে")
                }
            }.onFailure {
                errorMessage.value = it.message
            }
        }
    }

    fun applyAdvanceToCharge(tenantId: String, chargeId: String, amountPoisha: Long) {
        viewModelScope.launch {
            runCatching {
                paymentRepository.applyTenantAdvanceToCharge(
                    tenantId = tenantId,
                    chargeId = chargeId,
                    amountPoisha = amountPoisha,
                    transactionDateIso = DateUtil.todayIso()
                )
            }.onSuccess { entryId ->
                _lastPostedJournalEntryId.value = entryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Applied advance to charge",
                    "বিলের বিপরীতে অগ্রিম সমন্বয় হয়েছে"
                )
            }.onFailure {
                errorMessage.value = it.message
            }
        }
    }

    fun assignTenantToUnit(
        unitId: String,
        tenantId: String,
        startDateIso: String,
        rentText: String,
        depositText: String,
        dueDay: Int,
        agreementNo: String?,
        notes: String
    ) {
        val rentPoisha = MoneyFormatter.parseBdtToPoisha(rentText)
        val depositPoisha = if (depositText.isBlank()) 0L else MoneyFormatter.parseBdtToPoisha(depositText)
        if (rentPoisha == null || rentPoisha <= 0L) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid positive monthly rent",
                "সঠিক ধনাত্মক মাসিক ভাড়া লিখুন"
            )
            return
        }
        if (depositPoisha == null || depositPoisha < 0L) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid security deposit amount",
                "সঠিক জামানতের পরিমাণ লিখুন"
            )
            return
        }
        val normalizedStartIso = DateUtil.normalizeIsoDateOrNull(startDateIso)
        if (normalizedStartIso == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid start date (YYYY-MM-DD)",
                "সঠিক শুরুর তারিখ লিখুন (YYYY-MM-DD)"
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                tenantRepository.createTenancy(
                    unitId = unitId,
                    tenantId = tenantId,
                    startDateIso = normalizedStartIso,
                    endDateIso = null,
                    monthlyRentPoisha = rentPoisha,
                    securityDepositRequiredPoisha = depositPoisha,
                    dueDay = dueDay,
                    agreementNumber = agreementNo?.ifBlank { null },
                    agreementNotes = notes
                )
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Tenant assigned to unit",
                    "ভাড়াটিয়াকে ইউনিটে বরাদ্দ করা হয়েছে"
                )
            }.onFailure {
                errorMessage.value = it.message
            }
        }
    }
}
