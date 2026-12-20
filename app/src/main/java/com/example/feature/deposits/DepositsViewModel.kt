package com.example.feature.deposits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.DepositAccount
import com.example.domain.model.DepositTransaction
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Property
import com.example.domain.model.Tenancy
import com.example.domain.model.Tenant
import com.example.domain.model.UnitItem
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.DepositRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DepositsUiState(
    val isLoading: Boolean = true,
    val deposits: List<DepositAccount> = emptyList(),
    val transactions: List<DepositTransaction> = emptyList(),
    val tenancies: List<Tenancy> = emptyList(),
    val tenants: List<Tenant> = emptyList(),
    val properties: List<Property> = emptyList(),
    val units: List<UnitItem> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val openCharges: List<Charge> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class DepositsViewModel(
    private val depositRepository: DepositRepository,
    private val tenantRepository: TenantRepository,
    private val portfolioRepository: PortfolioRepository,
    private val paymentRepository: PaymentRepository,
    private val billingRepository: BillingRepository
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val _lastPostedJournalEntryId = MutableStateFlow<String?>(null)
    val lastPostedJournalEntryId: StateFlow<String?> = _lastPostedJournalEntryId
    private var isBengali: Boolean = false
    private var bengaliNumerals: Boolean = false

    fun setLanguagePrefs(isBengali: Boolean, bengaliNumerals: Boolean) {
        this.isBengali = isBengali
        this.bengaliNumerals = bengaliNumerals
    }

    private val baseFlow = combine(
        depositRepository.observeAllDeposits(),
        depositRepository.observeAllDepositTransactions(),
        tenantRepository.observeAllTenancies(),
        tenantRepository.observeAllTenants(),
        portfolioRepository.observeAllUnits()
    ) { deposits, txs, tenancies, tenants, units ->
        BaseDeps(deposits, txs, tenancies, tenants, units)
    }

    private val extraFlow = combine(
        portfolioRepository.observeAllProperties(),
        paymentRepository.observePaymentMethods(),
        billingRepository.observeAllCharges()
    ) { properties, methods, charges ->
        ExtraDeps(properties, methods, charges)
    }

    val uiState: StateFlow<DepositsUiState> = combine(
        baseFlow,
        extraFlow,
        statusMessage,
        errorMessage
    ) { base, extra, status, err ->
        DepositsUiState(
            isLoading = false,
            deposits = base.deposits,
            transactions = base.txs,
            tenancies = base.tenancies,
            tenants = base.tenants,
            properties = extra.properties,
            units = base.units,
            paymentMethods = extra.methods,
            openCharges = extra.charges.filter { it.status in listOf(ChargeStatus.UNPAID, ChargeStatus.PARTIAL) && it.outstandingPoisha > 0L },
            statusMessage = status,
            errorMessage = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DepositsUiState())

    fun receiveDeposit(
        tenancyId: String,
        amountText: String,
        methodCode: String,
        dateIso: String,
        desc: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val poisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (poisha == null || poisha <= 0L) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid positive BDT amount", "সঠিক ধনাত্মক টাকার পরিমাণ লিখুন", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            val normalizedDateIso = if (dateIso.isBlank()) DateUtil.todayIso() else DateUtil.normalizeIsoDateOrNull(dateIso)
            if (normalizedDateIso == null) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid date (YYYY-MM-DD)", "সঠিক তারিখ লিখুন (YYYY-MM-DD)", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            runCatching {
                depositRepository.receiveDeposit(tenancyId, poisha, methodCode, normalizedDateIso, desc)
            }.onSuccess { tx ->
                _lastPostedJournalEntryId.value = tx.journalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Security deposit recorded as liability.",
                    "জামানত দায় হিসেবে লিপিবদ্ধ হয়েছে।",
                    isBengali
                )
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg("Failed to receive deposit", "জামানত গ্রহণ করা যায়নি", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun applyToCharge(
        tenancyId: String,
        chargeId: String,
        amountText: String,
        dateIso: String,
        desc: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val poisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (poisha == null || poisha <= 0L) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid positive BDT amount", "সঠিক ধনাত্মক টাকার পরিমাণ লিখুন", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            val normalizedDateIso = if (dateIso.isBlank()) DateUtil.todayIso() else DateUtil.normalizeIsoDateOrNull(dateIso)
            if (normalizedDateIso == null) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid date (YYYY-MM-DD)", "সঠিক তারিখ লিখুন (YYYY-MM-DD)", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            runCatching {
                depositRepository.applyDepositToCharge(tenancyId, chargeId, poisha, normalizedDateIso, desc)
            }.onSuccess { tx ->
                _lastPostedJournalEntryId.value = tx.journalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Security deposit applied against unpaid charge.",
                    "অপরিশোধিত বিলের বিপরীতে জামানত সমন্বয় হয়েছে।",
                    isBengali
                )
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg("Failed to apply deposit", "জামানত সমন্বয় করা যায়নি", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deductDeposit(
        tenancyId: String,
        amountText: String,
        dateIso: String,
        desc: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val poisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (poisha == null || poisha <= 0L) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid positive BDT amount", "সঠিক ধনাত্মক টাকার পরিমাণ লিখুন", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            val normalizedDateIso = if (dateIso.isBlank()) DateUtil.todayIso() else DateUtil.normalizeIsoDateOrNull(dateIso)
            if (normalizedDateIso == null) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid date (YYYY-MM-DD)", "সঠিক তারিখ লিখুন (YYYY-MM-DD)", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            runCatching {
                depositRepository.deductDeposit(tenancyId, poisha, normalizedDateIso, desc)
            }.onSuccess { tx ->
                _lastPostedJournalEntryId.value = tx.journalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Deposit deduction posted.",
                    "জামানত কর্তন পোস্ট হয়েছে।",
                    isBengali
                )
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg("Failed to deduct deposit", "জামানত কর্তন করা যায়নি", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun refundDeposit(
        tenancyId: String,
        amountText: String,
        methodCode: String,
        dateIso: String,
        isFullRefund: Boolean,
        desc: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val poisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (poisha == null || poisha <= 0L) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid positive BDT amount", "সঠিক ধনাত্মক টাকার পরিমাণ লিখুন", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            val normalizedDateIso = if (dateIso.isBlank()) DateUtil.todayIso() else DateUtil.normalizeIsoDateOrNull(dateIso)
            if (normalizedDateIso == null) {
                val msg = LocalizationHelper.localizedMsg("Enter a valid date (YYYY-MM-DD)", "সঠিক তারিখ লিখুন (YYYY-MM-DD)", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            runCatching {
                depositRepository.refundDeposit(tenancyId, poisha, methodCode, normalizedDateIso, isFullRefund, desc)
            }.onSuccess { tx ->
                _lastPostedJournalEntryId.value = tx.journalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Security deposit refund posted.",
                    "জামানত ফেরত পোস্ট হয়েছে।",
                    isBengali
                )
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg("Failed to refund deposit", "জামানত ফেরত দেওয়া যায়নি", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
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

    private data class BaseDeps(
        val deposits: List<DepositAccount>,
        val txs: List<DepositTransaction>,
        val tenancies: List<Tenancy>,
        val tenants: List<Tenant>,
        val units: List<UnitItem>
    )

    private data class ExtraDeps(
        val properties: List<Property>,
        val methods: List<PaymentMethod>,
        val charges: List<Charge>
    )
}
