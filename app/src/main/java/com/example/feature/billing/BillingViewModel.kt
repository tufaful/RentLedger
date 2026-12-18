package com.example.feature.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Charge
import com.example.domain.model.ChargeType
import com.example.domain.model.Property
import com.example.domain.model.Tenancy
import com.example.domain.model.Tenant
import com.example.domain.model.UnitItem
import com.example.domain.model.UtilityMeter
import com.example.domain.model.UtilityReading
import com.example.domain.model.UtilityType
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BillingUiState(
    val selectedMonth: String = DateUtil.currentYearMonth(),
    val charges: List<Charge> = emptyList(),
    val utilityTypes: List<UtilityType> = emptyList(),
    val meters: List<UtilityMeter> = emptyList(),
    val readings: List<UtilityReading> = emptyList(),
    val activeTenancies: List<Tenancy> = emptyList(),
    val tenants: List<Tenant> = emptyList(),
    val units: List<UnitItem> = emptyList(),
    val properties: List<Property> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class BillingViewModel(
    private val billingRepository: BillingRepository,
    private val tenantRepository: TenantRepository,
    private val portfolioRepository: PortfolioRepository
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(DateUtil.currentYearMonth())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val _lastPostedJournalEntryId = MutableStateFlow<String?>(null)
    val lastPostedJournalEntryId: StateFlow<String?> = _lastPostedJournalEntryId

    private val monthFlow = selectedMonth.flatMapLatest { month ->
        combine(
            billingRepository.observeChargesForMonth(month),
            billingRepository.observeReadingsForMonth(month)
        ) { charges, readings ->
            Triple(month, charges, readings)
        }
    }

    private val metaFlow = combine(
        billingRepository.observeUtilityTypes(),
        billingRepository.observeAllActiveMeters(),
        tenantRepository.observeActiveTenancies(),
        tenantRepository.observeAllTenants(),
        portfolioRepository.observeAllUnits(),
        portfolioRepository.observeAllProperties()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        BillingMeta(
            utilityTypes = arr[0] as List<UtilityType>,
            meters = arr[1] as List<UtilityMeter>,
            activeTenancies = arr[2] as List<Tenancy>,
            tenants = arr[3] as List<Tenant>,
            units = arr[4] as List<UnitItem>,
            properties = arr[5] as List<Property>
        )
    }

    val uiState: StateFlow<BillingUiState> = combine(
        monthFlow,
        metaFlow,
        statusMessage,
        errorMessage
    ) { (month, charges, readings), meta, status, err ->
        BillingUiState(
            selectedMonth = month,
            charges = charges,
            utilityTypes = meta.utilityTypes,
            meters = meta.meters,
            readings = readings,
            activeTenancies = meta.activeTenancies,
            tenants = meta.tenants,
            units = meta.units,
            properties = meta.properties,
            statusMessage = status,
            errorMessage = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BillingUiState())

    fun previousMonth() {
        selectedMonth.value = DateUtil.previousBillingMonth(selectedMonth.value, 1)
    }

    fun nextMonth() {
        selectedMonth.value = DateUtil.previousBillingMonth(selectedMonth.value, -1)
    }

    fun generateMonthlyRent() {
        viewModelScope.launch {
            runCatching {
                billingRepository.generateMonthlyRentCharges(selectedMonth.value)
            }.onSuccess { count ->
                val monthLabel = DateUtil.formatMonthYear(selectedMonth.value)
                statusMessage.value = if (count == 0) {
                    LocalizationHelper.localizedMsg(
                        "All active tenancies for $monthLabel are already billed.",
                        "$monthLabel-এর সকল সক্রিয় ভাড়া চুক্তির বিল ইতোমধ্যে তৈরি হয়েছে।"
                    )
                } else {
                    LocalizationHelper.localizedMsg(
                        "Generated $count monthly rent charge(s) for $monthLabel.",
                        "$monthLabel-এর জন্য ${count}টি মাসিক ভাড়া বিল তৈরি হয়েছে।"
                    )
                }
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to generate monthly rent",
                    "মাসিক ভাড়া বিল তৈরি করা যায়নি"
                )
            }
        }
    }

    fun createManualCharge(
        tenancyId: String,
        chargeType: ChargeType,
        utilityTypeId: String?,
        description: String,
        amountText: String,
        dueDateIso: String
    ) {
        viewModelScope.launch {
            val amountPoisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (amountPoisha == null || amountPoisha <= 0L) {
                errorMessage.value = LocalizationHelper.localizedMsg(
                    "Enter a valid positive BDT amount",
                    "সঠিক ধনাত্মক টাকার পরিমাণ লিখুন"
                )
                return@launch
            }
            val normalizedDueDateIso = if (dueDateIso.isBlank()) {
                DateUtil.dueDateForMonth(selectedMonth.value, 5)
            } else {
                DateUtil.normalizeIsoDateOrNull(dueDateIso) ?: run {
                    errorMessage.value = LocalizationHelper.localizedMsg(
                        "Enter a valid due date (YYYY-MM-DD)",
                        "সঠিক শেষ তারিখ লিখুন (YYYY-MM-DD)"
                    )
                    return@launch
                }
            }
            val isBn = LocalizationHelper.isSystemBengali()
            runCatching {
                billingRepository.createManualCharge(
                    tenancyId = tenancyId,
                    billingMonth = selectedMonth.value,
                    chargeType = chargeType,
                    utilityTypeId = utilityTypeId,
                    description = description.trim().ifBlank { LocalizationHelper.chargeTypeLabel(chargeType, isBn) },
                    amountPoisha = amountPoisha,
                    dueDateIso = normalizedDueDateIso
                )
            }.onSuccess { charge ->
                _lastPostedJournalEntryId.value = charge.journalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Charge posted to ledger.",
                    "চার্জটি খতিয়ানে পোস্ট হয়েছে।"
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to post charge",
                    "চার্জ পোস্ট করা যায়নি"
                )
            }
        }
    }

    fun applyDiscountOrWaiver(
        chargeId: String,
        amountText: String,
        isWaiver: Boolean,
        reason: String
    ) {
        viewModelScope.launch {
            val amountPoisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (amountPoisha == null || amountPoisha <= 0L) {
                errorMessage.value = LocalizationHelper.localizedMsg(
                    "Enter a valid adjustment amount",
                    "সঠিক সমন্বয়ের পরিমাণ লিখুন"
                )
                return@launch
            }
            runCatching {
                billingRepository.applyDiscountOrWaiver(chargeId, amountPoisha, isWaiver, reason)
            }.onSuccess { adjEntryId ->
                _lastPostedJournalEntryId.value = adjEntryId
                statusMessage.value = if (isWaiver) {
                    LocalizationHelper.localizedMsg("Waiver posted.", "মওকুফ পোস্ট হয়েছে।")
                } else {
                    LocalizationHelper.localizedMsg("Discount applied.", "ছাড় প্রয়োগ হয়েছে।")
                }
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Adjustment failed",
                    "সমন্বয় ব্যর্থ হয়েছে"
                )
            }
        }
    }

    fun saveUtilityMeter(
        unitId: String,
        utilityTypeId: String,
        meterNumber: String,
        rateText: String
    ) {
        viewModelScope.launch {
            val ratePoisha = MoneyFormatter.parseBdtToPoisha(rateText)
            if (ratePoisha == null || ratePoisha <= 0L) {
                errorMessage.value = LocalizationHelper.localizedMsg(
                    "Enter a valid per-unit rate",
                    "সঠিক প্রতি ইউনিট রেট লিখুন"
                )
                return@launch
            }
            runCatching {
                billingRepository.saveUtilityMeter(unitId, utilityTypeId, meterNumber, ratePoisha)
            }.onSuccess {
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Utility meter saved.",
                    "ইউটিলিটি মিটার সংরক্ষিত হয়েছে।"
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to save meter",
                    "মিটার সংরক্ষণ করা যায়নি"
                )
            }
        }
    }

    fun recordMeterReadingAndBill(
        meterId: String,
        currentReadingText: String,
        readingDateIso: String
    ) {
        viewModelScope.launch {
            val reading = MoneyFormatter.toAsciiDigits(currentReadingText.trim()).toLongOrNull()
            if (reading == null || reading < 0L) {
                errorMessage.value = LocalizationHelper.localizedMsg(
                    "Enter a valid numeric meter reading",
                    "সঠিক সংখ্যাসূচক মিটার রিডিং লিখুন"
                )
                return@launch
            }
            val normalizedReadingDateIso = if (readingDateIso.isBlank()) {
                DateUtil.todayIso()
            } else {
                DateUtil.normalizeIsoDateOrNull(readingDateIso) ?: run {
                    errorMessage.value = LocalizationHelper.localizedMsg(
                        "Enter a valid reading date (YYYY-MM-DD)",
                        "সঠিক রিডিংয়ের তারিখ লিখুন (YYYY-MM-DD)"
                    )
                    return@launch
                }
            }
            runCatching {
                billingRepository.recordMeterReadingAndBill(
                    meterId = meterId,
                    billingMonth = selectedMonth.value,
                    currentReading = reading,
                    readingDateIso = normalizedReadingDateIso
                )
            }.onSuccess { res ->
                res.chargeId?.let { chId ->
                    billingRepository.getChargeById(chId)?.let { ch ->
                        _lastPostedJournalEntryId.value = ch.journalEntryId
                    }
                }
                val isBn = LocalizationHelper.isSystemBengali()
                statusMessage.value = if (isBn) {
                    "মিটার রিডিং বিল হয়েছে (${res.consumption} ইউনিট = ${MoneyFormatter.formatBdt(res.computedAmountPoisha, bengaliNumerals = true)})।"
                } else {
                    "Meter reading billed (${res.consumption} units = ${MoneyFormatter.formatBdt(res.computedAmountPoisha)})."
                }
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to record reading",
                    "রিডিং রেকর্ড করা যায়নি"
                )
            }
        }
    }

    fun consumePostedVoucher() {
        _lastPostedJournalEntryId.value = null
    }

    fun clearMessages() {
        statusMessage.value = null
        errorMessage.value = null
    }

    private data class BillingMeta(
        val utilityTypes: List<UtilityType>,
        val meters: List<UtilityMeter>,
        val activeTenancies: List<Tenancy>,
        val tenants: List<Tenant>,
        val units: List<UnitItem>,
        val properties: List<Property>
    )
}
