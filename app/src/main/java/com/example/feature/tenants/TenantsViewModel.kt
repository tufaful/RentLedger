package com.example.feature.tenants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Charge
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.Payment
import com.example.domain.model.Property
import com.example.domain.model.Tenancy
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.UnitItem
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TenantFilter { ALL, DUE, ADVANCE, PAID, UNASSIGNED }

data class TenantsUiState(
    val summaries: List<TenantFinancialSummary> = emptyList(),
    val archivedTenants: List<Tenant> = emptyList(),
    val showArchived: Boolean = false,
    val tenancies: List<Tenancy> = emptyList(),
    val units: List<UnitItem> = emptyList(),
    val properties: List<Property> = emptyList(),
    val charges: List<Charge> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val activeAdvanceEntries: List<JournalEntryWithLines> = emptyList(),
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
    private val paymentRepository: PaymentRepository,
    accountingRepository: AccountingRepository? = null
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TenantFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val showArchived = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val _lastPostedJournalEntryId = MutableStateFlow<String?>(null)
    val lastPostedJournalEntryId: StateFlow<String?> = _lastPostedJournalEntryId

    private val entriesFlow = accountingRepository?.observeJournalEntriesWithLines() ?: flowOf(emptyList())

    private val extraUiFlow = combine(
        tenantRepository.observeAllTenants(),
        showArchived,
        entriesFlow
    ) { allTenants, archToggle, entries ->
        Triple(
            allTenants.filter { it.isArchived },
            archToggle,
            entries.filter { it.entry.sourceType in setOf("ADVANCE_ADJUSTMENT", "ADVANCE_APPLY") && !it.entry.isReversed }
        )
    }

    val uiState: StateFlow<TenantsUiState> = combine(
        combine(
            tenantRepository.observeAllTenantSummaries(),
            tenantRepository.observeAllTenancies(),
            portfolioRepository.observeAllUnits(),
            portfolioRepository.observeAllProperties(),
            billingRepository.observeAllCharges()
        ) { summaries, tenancies, units, properties, charges ->
            TenantsCoreBundle(summaries, tenancies, units, properties, charges)
        },
        combine(
            paymentRepository.observeAllPayments(),
            selectedFilter,
            searchQuery,
            errorMessage,
            statusMessage
        ) { payments, filter, query, err, status ->
            TenantsMetaBundle(payments, filter, query, err, status)
        },
        extraUiFlow
    ) { core, meta, (archived, archToggle, advEntries) ->
        TenantsUiState(
            summaries = core.summaries,
            archivedTenants = archived,
            showArchived = archToggle,
            tenancies = core.tenancies,
            units = core.units,
            properties = core.properties,
            charges = core.charges,
            payments = meta.payments,
            activeAdvanceEntries = advEntries,
            selectedFilter = meta.selectedFilter,
            searchQuery = meta.searchQuery,
            errorMessage = meta.errorMessage,
            statusMessage = meta.statusMessage,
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

    fun toggleShowArchived(show: Boolean) {
        showArchived.value = show
    }

    fun showError(message: String) {
        errorMessage.value = message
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
        notes: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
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
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to save tenant",
                    "ভাড়াটিয়া সংরক্ষণ করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun archiveTenant(tenantId: String, archived: Boolean) {
        viewModelScope.launch {
            runCatching { tenantRepository.archiveTenant(tenantId, archived) }
                .onSuccess {
                    statusMessage.value = if (archived) {
                        LocalizationHelper.localizedMsg("Tenant archived.", "ভাড়াটিয়া আর্কাইভ হয়েছে।")
                    } else {
                        LocalizationHelper.localizedMsg("Tenant restored.", "ভাড়াটিয়া পুনরুদ্ধার হয়েছে।")
                    }
                }
                .onFailure { errorMessage.value = it.message }
        }
    }

    fun updateTenancyDetails(
        tenancyId: String,
        endDateIso: String?,
        dueDay: Int,
        agreementNo: String?,
        notes: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val normalizedEnd = if (endDateIso.isNullOrBlank()) {
            null
        } else {
            DateUtil.normalizeIsoDateOrNull(endDateIso) ?: run {
                onResult(
                    false,
                    LocalizationHelper.localizedMsg(
                        "Enter a valid end date",
                        "সঠিক শেষ তারিখ নির্বাচন করুন"
                    )
                )
                return
            }
        }
        viewModelScope.launch {
            runCatching {
                tenantRepository.updateTenancyDetails(
                    tenancyId = tenancyId,
                    endDateIso = normalizedEnd,
                    dueDay = dueDay.coerceIn(1, 28),
                    agreementNumber = agreementNo?.trim()?.ifBlank { null },
                    agreementNotes = notes.trim()
                )
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Tenancy details updated.",
                    "চুক্তির তথ্য হালনাগাদ হয়েছে।"
                )
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to update tenancy",
                    "চুক্তির তথ্য হালনাগাদ করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun addRentRevision(
        tenancyId: String,
        newRentText: String,
        effectiveFromIso: String,
        reason: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val newRentPoisha = MoneyFormatter.parseBdtToPoisha(newRentText)
        if (newRentPoisha == null || newRentPoisha <= 0L) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid positive rent amount",
                    "সঠিক ধনাত্মক ভাড়ার পরিমাণ লিখুন"
                )
            )
            return
        }
        val normalizedEffectiveIso = DateUtil.normalizeIsoDateOrNull(effectiveFromIso)
        if (normalizedEffectiveIso == null) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid effective date",
                    "সঠিক কার্যকর তারিখ নির্বাচন করুন"
                )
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
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to add rent revision",
                    "নতুন ভাড়া যোগ করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun endTenancy(
        tenancyId: String,
        endDateIso: String,
        terminate: Boolean,
        reason: String?,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val normalizedEndDateIso = if (endDateIso.isBlank()) DateUtil.todayIso() else DateUtil.normalizeIsoDateOrNull(endDateIso)
        if (normalizedEndDateIso == null) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid end date",
                    "সঠিক সমাপ্তির তারিখ নির্বাচন করুন"
                )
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
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to end tenancy",
                    "ভাড়া চুক্তি সমাপ্ত করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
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

    fun reverseAdvanceApplication(
        journalEntryId: String,
        reason: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            runCatching {
                paymentRepository.reverseAdvanceApplication(journalEntryId, reason)
            }.onSuccess { reversalId ->
                if (reversalId.isNotBlank()) {
                    _lastPostedJournalEntryId.value = reversalId
                }
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Advance application reversed.",
                    "অগ্রিম সমন্বয় বাতিল হয়েছে।"
                )
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to reverse advance application",
                    "অগ্রিম সমন্বয় বাতিল করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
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
        notes: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val rentPoisha = MoneyFormatter.parseBdtToPoisha(rentText)
        val depositPoisha = if (depositText.isBlank()) 0L else MoneyFormatter.parseBdtToPoisha(depositText)
        if (rentPoisha == null || rentPoisha <= 0L) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid positive monthly rent",
                    "সঠিক ধনাত্মক মাসিক ভাড়া লিখুন"
                )
            )
            return
        }
        if (depositPoisha == null || depositPoisha < 0L) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid security deposit amount",
                    "সঠিক জামানতের পরিমাণ লিখুন"
                )
            )
            return
        }
        val normalizedStartIso = DateUtil.normalizeIsoDateOrNull(startDateIso)
        if (normalizedStartIso == null) {
            onResult(
                false,
                LocalizationHelper.localizedMsg(
                    "Enter a valid start date",
                    "সঠিক শুরুর তারিখ নির্বাচন করুন"
                )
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
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to assign tenant",
                    "ভাড়াটিয়া বরাদ্দ করা যায়নি"
                )
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    private data class TenantsCoreBundle(
        val summaries: List<TenantFinancialSummary>,
        val tenancies: List<Tenancy>,
        val units: List<UnitItem>,
        val properties: List<Property>,
        val charges: List<Charge>
    )

    private data class TenantsMetaBundle(
        val payments: List<Payment>,
        val selectedFilter: TenantFilter,
        val searchQuery: String,
        val errorMessage: String?,
        val statusMessage: String?
    )
}
