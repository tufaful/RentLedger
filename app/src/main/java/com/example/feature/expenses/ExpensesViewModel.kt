package com.example.feature.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Property
import com.example.domain.model.UnitItem
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExpensesUiState(
    val isLoading: Boolean = true,
    val expenses: List<Expense> = emptyList(),
    val categories: List<ExpenseCategory> = emptyList(),
    val properties: List<Property> = emptyList(),
    val units: List<UnitItem> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val selectedCategoryId: String? = null,
    val selectedPropertyId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class ExpensesViewModel(
    private val expenseRepository: ExpenseRepository,
    portfolioRepository: PortfolioRepository,
    paymentRepository: PaymentRepository
) : ViewModel() {

    private val selectedCategory = MutableStateFlow<String?>(null)
    private val selectedProperty = MutableStateFlow<String?>(null)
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

    fun showError(message: String) {
        errorMessage.value = message
    }

    private val dataFlow = combine(
        expenseRepository.observeAllExpenses(),
        expenseRepository.observeCategories(),
        portfolioRepository.observeAllProperties(),
        portfolioRepository.observeAllUnits(),
        paymentRepository.observePaymentMethods()
    ) { expenses, cats, props, units, methods ->
        ExpenseDataBundle(expenses, cats, props, units, methods)
    }

    val uiState: StateFlow<ExpensesUiState> = combine(
        dataFlow,
        selectedCategory,
        selectedProperty,
        statusMessage,
        errorMessage
    ) { bundle, catId, propId, status, err ->
        val filtered = bundle.expenses.filter { exp ->
            (catId == null || exp.categoryId == catId) &&
                (propId == null || exp.propertyId == propId)
        }
        ExpensesUiState(
            isLoading = false,
            expenses = filtered,
            categories = bundle.categories,
            properties = bundle.properties,
            units = bundle.units,
            paymentMethods = bundle.methods,
            selectedCategoryId = catId,
            selectedPropertyId = propId,
            statusMessage = status,
            errorMessage = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExpensesUiState())

    fun selectCategory(categoryId: String?) {
        selectedCategory.value = categoryId
    }

    fun selectProperty(propertyId: String?) {
        selectedProperty.value = propertyId
    }

    fun saveAndMaybePostExpense(
        id: String?,
        propertyId: String?,
        unitId: String?,
        categoryId: String,
        title: String,
        amountText: String,
        methodCode: String,
        dateIso: String,
        receiptUri: String?,
        notes: String,
        postImmediately: Boolean,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val poisha = MoneyFormatter.parseBdtToPoisha(amountText)
            if (poisha == null || poisha <= 0L) {
                val msg = LocalizationHelper.localizedMsg(
                    "Enter a valid positive BDT amount",
                    "সঠিক ধনাত্মক টাকার পরিমাণ লিখুন",
                    isBengali
                )
                errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            val normalizedDateIso = if (dateIso.isBlank()) {
                DateUtil.todayIso()
            } else {
                DateUtil.normalizeIsoDateOrNull(dateIso) ?: run {
                    val msg = LocalizationHelper.localizedMsg(
                        "Enter a valid date (YYYY-MM-DD)",
                        "সঠিক তারিখ লিখুন (YYYY-MM-DD)",
                        isBengali
                    )
                    errorMessage.value = msg
                    onResult(false, msg)
                    return@launch
                }
            }
            runCatching {
                val saved = expenseRepository.saveDraftExpense(
                    id = id,
                    propertyId = propertyId,
                    unitId = unitId,
                    categoryId = categoryId,
                    title = title,
                    amountPoisha = poisha,
                    paymentMethodCode = methodCode,
                    expenseDateIso = normalizedDateIso,
                    receiptAttachmentId = receiptUri,
                    notes = notes
                )
                if (postImmediately) {
                    expenseRepository.postExpense(saved.id)
                } else {
                    null
                }
            }.onSuccess { posted ->
                if (posted?.journalEntryId != null) {
                    _lastPostedJournalEntryId.value = posted.journalEntryId
                }
                statusMessage.value = if (postImmediately) {
                    LocalizationHelper.localizedMsg("Expense posted to ledger.", "খরচটি খতিয়ানে পোস্ট হয়েছে।", isBengali)
                } else {
                    LocalizationHelper.localizedMsg("Expense draft saved.", "খরচের খসড়া সংরক্ষিত হয়েছে।", isBengali)
                }
                onResult(true, null)
            }.onFailure {
                val msg = it.message ?: LocalizationHelper.localizedMsg("Failed to save expense", "খরচ সংরক্ষণ করা যায়নি", isBengali)
                errorMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun postExpense(expenseId: String) {
        viewModelScope.launch {
            runCatching {
                expenseRepository.postExpense(expenseId)
            }.onSuccess { posted ->
                if (posted.journalEntryId != null) {
                    _lastPostedJournalEntryId.value = posted.journalEntryId
                }
                statusMessage.value = LocalizationHelper.localizedMsg("Expense posted to ledger.", "খরচটি খতিয়ানে পোস্ট হয়েছে।", isBengali)
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Failed to post expense", "খরচ পোস্ট করা যায়নি", isBengali)
            }
        }
    }

    fun reverseExpense(expenseId: String, reason: String) {
        viewModelScope.launch {
            val safeReason = reason.trim().ifBlank {
                LocalizationHelper.localizedMsg(
                    "Owner correction reversal",
                    "মালিকের সংশোধনী রিভার্সাল",
                    isBengali
                )
            }
            runCatching {
                expenseRepository.reverseExpense(expenseId, safeReason)
            }.onSuccess { reversalEntryId ->
                _lastPostedJournalEntryId.value = reversalEntryId
                statusMessage.value = LocalizationHelper.localizedMsg(
                    "Expense reversed via offsetting journal entry.",
                    "সংশোধনী জার্নালের মাধ্যমে খরচ রিভার্স হয়েছে।",
                    isBengali
                )
            }.onFailure {
                errorMessage.value = it.message ?: LocalizationHelper.localizedMsg("Failed to reverse expense", "খরচ রিভার্স করা যায়নি", isBengali)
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

    private data class ExpenseDataBundle(
        val expenses: List<Expense>,
        val categories: List<ExpenseCategory>,
        val properties: List<Property>,
        val units: List<UnitItem>,
        val methods: List<PaymentMethod>
    )
}
