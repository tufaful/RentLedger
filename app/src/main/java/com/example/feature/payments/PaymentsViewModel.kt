package com.example.feature.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Charge
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class PaymentsUiState(
    val tenantSummaries: List<TenantFinancialSummary> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val allCharges: List<Charge> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val selectedTenantId: String? = null,
    val lastPostedPayment: Payment? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val isLoading: Boolean = true
)

class PaymentsViewModel(
    tenantRepository: TenantRepository,
    billingRepository: BillingRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    private val selectedTenantId = MutableStateFlow<String?>(null)
    private val lastPostedPayment = MutableStateFlow<Payment?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val _lastPostedJournalEntryId = MutableStateFlow<String?>(null)
    val lastPostedJournalEntryId: StateFlow<String?> = _lastPostedJournalEntryId
    private var isBengali: Boolean = false
    private var bengaliNumerals: Boolean = false

    fun setLanguagePrefs(isBengali: Boolean, bengaliNumerals: Boolean) {
        this.isBengali = isBengali
        this.bengaliNumerals = bengaliNumerals
    }

    val uiState: StateFlow<PaymentsUiState> = combine(
        tenantRepository.observeAllTenantSummaries(),
        paymentRepository.observePaymentMethods(),
        billingRepository.observeAllCharges(),
        paymentRepository.observeAllPayments(),
        selectedTenantId,
        lastPostedPayment,
        errorMessage,
        statusMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val summaries = values[0] as List<TenantFinancialSummary>
        @Suppress("UNCHECKED_CAST")
        val methods = values[1] as List<PaymentMethod>
        @Suppress("UNCHECKED_CAST")
        val charges = values[2] as List<Charge>
        @Suppress("UNCHECKED_CAST")
        val payments = values[3] as List<Payment>
        val chosenId = (values[4] as String?) ?: summaries.firstOrNull()?.tenant?.id

        PaymentsUiState(
            tenantSummaries = summaries,
            paymentMethods = methods,
            allCharges = charges,
            payments = payments,
            selectedTenantId = chosenId,
            lastPostedPayment = values[5] as Payment?,
            errorMessage = values[6] as String?,
            statusMessage = values[7] as String?,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PaymentsUiState()
    )

    fun selectTenant(tenantId: String) {
        selectedTenantId.value = tenantId
    }

    fun dismissReceipt() {
        lastPostedPayment.value = null
    }

    fun consumePostedVoucher() {
        _lastPostedJournalEntryId.value = null
    }

    fun clearMessages() {
        errorMessage.value = null
        statusMessage.value = null
    }

    fun postPayment(
        tenantId: String,
        tenancyId: String?,
        amountText: String,
        methodCode: String,
        referenceNumber: String,
        transactionDateIso: String,
        notes: String,
        explicitAllocations: Map<String, Long>? = null
    ) {
        val amountPoisha = MoneyFormatter.parseBdtToPoisha(amountText)
        if (amountPoisha == null || amountPoisha <= 0L) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid positive payment amount",
                "সঠিক ধনাত্মক পেমেন্টের পরিমাণ লিখুন",
                isBengali
            )
            return
        }
        val normalizedDateIso = DateUtil.normalizeIsoDateOrNull(transactionDateIso)
        if (normalizedDateIso == null) {
            errorMessage.value = LocalizationHelper.localizedMsg(
                "Enter a valid date (YYYY-MM-DD)",
                "সঠিক তারিখ লিখুন (YYYY-MM-DD)",
                isBengali
            )
            return
        }
        if (!explicitAllocations.isNullOrEmpty()) {
            val allocSum = explicitAllocations.values.sum()
            if (allocSum > amountPoisha) {
                errorMessage.value = LocalizationHelper.localizedMsg(
                    "Selected bill allocations exceed the payment amount.",
                    "নির্বাচিত বিলের যোগফল পেমেন্টের পরিমাণের চেয়ে বেশি।",
                    isBengali
                )
                return
            }
        }
        viewModelScope.launch {
            runCatching {
                paymentRepository.receivePayment(
                    tenantId = tenantId,
                    tenancyId = tenancyId,
                    totalAmountPoisha = amountPoisha,
                    paymentMethodCode = methodCode,
                    referenceNumber = referenceNumber,
                    transactionDateIso = normalizedDateIso,
                    notes = notes,
                    explicitAllocations = explicitAllocations?.takeIf { it.isNotEmpty() },
                    idempotencyKey = UUID.randomUUID().toString()
                )
            }.onSuccess { posted ->
                _lastPostedJournalEntryId.value = posted.journalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Posted ${posted.receiptNumber}",
                    "${posted.receiptNumber} পোস্ট হয়েছে",
                    isBengali
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to post payment",
                    "পেমেন্ট পোস্ট করা যায়নি",
                    isBengali
                )
            }
        }
    }

    fun reversePayment(paymentId: String, reason: String) {
        viewModelScope.launch {
            val safeReason = reason.trim().ifBlank {
                LocalizationHelper.localizedMsg(
                    "Owner correction reversal",
                    "মালিকের সংশোধনী রিভার্সাল",
                    isBengali
                )
            }
            runCatching {
                paymentRepository.reversePayment(paymentId, safeReason)
            }.onSuccess { reversalEntryId ->
                _lastPostedJournalEntryId.value = reversalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Payment reversed with offsetting journal entry",
                    "সংশোধনী জার্নালের মাধ্যমে পেমেন্ট রিভার্স হয়েছে",
                    isBengali
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to reverse payment",
                    "পেমেন্ট রিভার্স করা যায়নি",
                    isBengali
                )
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
                    "Applied advance credit (${MoneyFormatter.formatBdt(amountPoisha, bengaliNumerals = bengaliNumerals)})",
                    "অগ্রিম জমা সমন্বয় হয়েছে (${MoneyFormatter.formatBdt(amountPoisha, bengaliNumerals = bengaliNumerals)})",
                    isBengali
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg(
                    "Failed to apply advance",
                    "অগ্রিম সমন্বয় করা যায়নি",
                    isBengali
                )
            }
        }
    }
}
