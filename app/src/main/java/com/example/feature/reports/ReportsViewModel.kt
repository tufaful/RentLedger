package com.example.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.UserSettings
import com.example.core.export.ExportFormat
import com.example.core.export.ReportExportEngine
import com.example.core.export.TabularReportData
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.DepositAccount
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.Payment
import com.example.domain.model.Property
import com.example.domain.model.Tenancy
import com.example.domain.model.TenancyStatus
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.TrialBalanceReport
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.DepositRepository
import com.example.domain.repository.ExpenseRepository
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
import java.io.File

enum class ReportType(val title: String, val titleBn: String) {
    GENERAL_LEDGER("General Ledger", "সাধারণ খতিয়ান"),
    MONTHLY_RENT("Monthly Rent Report", "মাসিক ভাড়া রিপোর্ট"),
    ANNUAL_RENT("Annual Rent Report", "বার্ষিক ভাড়া রিপোর্ট"),
    PROPERTY_WISE("Property-wise Report", "প্রপার্টি-ভিত্তিক রিপোর্ট"),
    TENANT_WISE("Tenant-wise Report", "ভাড়াটিয়া-ভিত্তিক রিপোর্ট"),
    UNIT_WISE("Unit-wise Report", "ইউনিট-ভিত্তিক রিপোর্ট"),
    COLLECTION("Collection Report", "আদায় রিপোর্ট"),
    OUTSTANDING("Outstanding Report", "বকেয়া রিপোর্ট"),
    ADVANCE("Advance Report", "অগ্রিম রিপোর্ট"),
    SECURITY_DEPOSIT("Security Deposit Report", "জামানত রিপোর্ট"),
    UTILITY("Utility Report", "ইউটিলিটি রিপোর্ট"),
    EXPENSE("Expense Report", "খরচের রিপোর্ট"),
    CASH_BOOK("Cash Book", "ক্যাশ বুক"),
    TRIAL_BALANCE("Trial Balance", "রেওয়ামিল (ট্রায়াল ব্যালেন্স)"),
    INCOME_EXPENSE("Income & Expense Statement", "আয় ও ব্যয় বিবরণী");

    fun localizedTitle(isBengali: Boolean): String = if (isBengali) titleBn else title
}

data class ReportsUiState(
    val isLoading: Boolean = true,
    val selectedReport: ReportType = ReportType.GENERAL_LEDGER,
    val selectedMonth: String = DateUtil.currentYearMonth(),
    val selectedPropertyId: String? = null,
    val properties: List<Property> = emptyList(),
    val reportData: TabularReportData = TabularReportData("", "", emptyList(), emptyList()),
    val lastExportedFile: Pair<File, ExportFormat>? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isBengali: Boolean = false,
    val bengaliNumerals: Boolean = false
)

class ReportsViewModel(
    portfolioRepository: PortfolioRepository,
    tenantRepository: TenantRepository,
    billingRepository: BillingRepository,
    paymentRepository: PaymentRepository,
    depositRepository: DepositRepository,
    expenseRepository: ExpenseRepository,
    accountingRepository: AccountingRepository,
    private val exportEngine: ReportExportEngine? = null,
    private val settingsDataStore: SettingsDataStore? = null
) : ViewModel() {

    private val selectedReport = MutableStateFlow(ReportType.GENERAL_LEDGER)
    private val selectedMonth = MutableStateFlow(DateUtil.currentYearMonth())
    private val selectedPropertyId = MutableStateFlow<String?>(null)
    private val lastExportedFile = MutableStateFlow<Pair<File, ExportFormat>?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val settingsFlow = settingsDataStore?.settingsFlow
        ?: flowOf(UserSettings(language = AppLanguage.ENGLISH, bengaliNumerals = false))

    private val dataFlowA = combine(
        portfolioRepository.observeAllProperties(),
        portfolioRepository.observeAllUnits(),
        tenantRepository.observeAllTenants(),
        tenantRepository.observeAllTenancies(),
        tenantRepository.observeAllTenantSummaries()
    ) { props, units, tenants, tenancies, summaries ->
        BundleA(props, units, tenants, tenancies, summaries)
    }

    private val dataFlowB = combine(
        billingRepository.observeAllCharges(),
        paymentRepository.observeAllPayments(),
        depositRepository.observeAllDeposits(),
        expenseRepository.observeAllExpenses(),
        expenseRepository.observeCategories()
    ) { charges, payments, deposits, expenses, cats ->
        BundleB(charges, payments, deposits, expenses, cats)
    }

    private val dataFlowC = combine(
        accountingRepository.observeAccounts(),
        accountingRepository.observeJournalEntriesWithLines(),
        accountingRepository.observeTrialBalance()
    ) { accounts, entries, tb ->
        BundleC(accounts, entries, tb)
    }

    private val combinedData = combine(dataFlowA, dataFlowB, dataFlowC) { a, b, c ->
        Triple(a, b, c)
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        combinedData,
        selectedReport,
        selectedMonth,
        selectedPropertyId,
        lastExportedFile,
        statusMessage,
        errorMessage,
        settingsFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val triple = arr[0] as Triple<BundleA, BundleB, BundleC>
        val type = arr[1] as ReportType
        val month = arr[2] as String
        val propId = arr[3] as String?
        @Suppress("UNCHECKED_CAST")
        val exported = arr[4] as Pair<File, ExportFormat>?
        val status = arr[5] as String?
        val err = arr[6] as String?
        val settings = arr[7] as UserSettings

        val isBn = settings.language == AppLanguage.BENGALI
        val bnDigits = settings.bengaliNumerals
        val scopedA = if (propId == null) {
            triple.first
        } else {
            val filteredUnits = triple.first.units.filter { it.propertyId == propId }
            val unitIds = filteredUnits.map { it.id }.toSet()
            val filteredTenancies = triple.first.tenancies.filter { it.unitId in unitIds }
            val tenantIds = filteredTenancies.map { it.tenantId }.toSet()
            triple.first.copy(
                properties = triple.first.properties.filter { it.id == propId },
                units = filteredUnits,
                tenancies = filteredTenancies,
                tenants = triple.first.tenants.filter { it.id in tenantIds }
            )
        }
        val scopedB = if (propId == null) {
            triple.second
        } else {
            val tenancyIds = scopedA.tenancies.map { it.id }.toSet()
            triple.second.copy(
                charges = triple.second.charges.filter { it.propertyId == propId },
                payments = triple.second.payments.filter { it.tenancyId != null && it.tenancyId in tenancyIds },
                deposits = triple.second.deposits.filter { it.tenancyId in tenancyIds },
                expenses = triple.second.expenses.filter { it.propertyId == propId }
            )
        }
        val scopedC = if (propId == null) {
            triple.third
        } else {
            triple.third.copy(
                entries = triple.third.entries.filter { je -> je.lines.any { it.propertyId == propId } }
            )
        }

        val tabular = buildReport(
            type = type,
            month = month,
            a = scopedA,
            b = scopedB,
            c = scopedC,
            isBn = isBn,
            bnDigits = bnDigits
        )
        ReportsUiState(
            isLoading = false,
            selectedReport = type,
            selectedMonth = month,
            selectedPropertyId = propId,
            properties = triple.first.properties.filter { !it.isArchived },
            reportData = tabular,
            lastExportedFile = exported,
            statusMessage = status,
            errorMessage = err,
            isBengali = isBn,
            bengaliNumerals = bnDigits
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportsUiState())

    fun selectReport(type: ReportType) {
        if (selectedReport.value != type) {
            lastExportedFile.value = null
            selectedReport.value = type
        }
    }

    fun selectProperty(propertyId: String?) {
        if (selectedPropertyId.value != propertyId) {
            lastExportedFile.value = null
            selectedPropertyId.value = propertyId
        }
    }

    fun previousMonth() {
        lastExportedFile.value = null
        selectedMonth.value = DateUtil.previousBillingMonth(selectedMonth.value, 1)
    }

    fun nextMonth() {
        val current = DateUtil.currentYearMonth()
        val candidate = DateUtil.nextBillingMonth(selectedMonth.value, 1)
        if (candidate <= current) {
            lastExportedFile.value = null
            selectedMonth.value = candidate
        }
    }

    fun exportReport(format: ExportFormat) {
        val current = uiState.value
        val isBn = current.isBengali
        viewModelScope.launch {
            runCatching {
                val engine = exportEngine ?: error(if (isBn) "রপ্তানি ইঞ্জিন সক্রিয় নয়" else "Export engine unavailable")
                val baseName = "${current.selectedReport.name.lowercase()}_${current.selectedMonth}"
                engine.export(current.reportData, format, baseName)
            }.onSuccess { file ->
                lastExportedFile.value = file to format
                statusMessage.value = if (isBn) {
                    "${format.extension.uppercase()} রপ্তানি হয়েছে: ${file.name}"
                } else {
                    "Exported ${format.extension.uppercase()}: ${file.name}"
                }
            }.onFailure {
                val fallback = if (isBn) "রপ্তানি ব্যর্থ হয়েছে" else "Export failed"
                errorMessage.value = com.example.core.common.ErrorMessageFormatter.format(
                    it.message ?: fallback,
                    isBn,
                    current.bengaliNumerals
                )
            }
        }
    }

    fun saveExportedToUri(context: android.content.Context, targetUri: android.net.Uri) {
        val current = uiState.value
        val exported = current.lastExportedFile ?: return
        val isBn = current.isBengali
        viewModelScope.launch {
            runCatching {
                val engine = exportEngine ?: error(if (isBn) "রপ্তানি ইঞ্জিন সক্রিয় নয়" else "Export engine unavailable")
                engine.saveFileToUri(exported.first, targetUri)
            }.onSuccess {
                statusMessage.value = if (isBn) {
                    "ফাইল ডিভাইসে সংরক্ষণ করা হয়েছে।"
                } else {
                    "Report saved to device."
                }
            }.onFailure {
                val fallback = if (isBn) "সংরক্ষণ ব্যর্থ হয়েছে" else "Failed to save file"
                errorMessage.value = com.example.core.common.ErrorMessageFormatter.format(
                    it.message ?: fallback,
                    isBn,
                    current.bengaliNumerals
                )
            }
        }
    }

    fun showError(message: String) {
        errorMessage.value = message
    }

    fun clearExportedFile() {
        lastExportedFile.value = null
    }

    fun clearMessages() {
        statusMessage.value = null
        errorMessage.value = null
    }

    private fun buildReport(
        type: ReportType,
        month: String,
        a: BundleA,
        b: BundleB,
        c: BundleC,
        isBn: Boolean,
        bnDigits: Boolean
    ): TabularReportData {
        val propMap = a.properties.associateBy { it.id }
        val unitMap = a.units.associateBy { it.id }
        val tenantMap = a.tenants.associateBy { it.id }
        val catMap = b.categories.associateBy { it.id }
        val accMap = c.accounts.associateBy { it.id }
        val yearPrefix = month.take(4)

        fun fmtMoney(poisha: Long) = MoneyFormatter.formatBdt(poisha, bengaliNumerals = bnDigits)
        fun fmtDate(iso: String) = DateUtil.formatDisplayDate(iso, isBengali = isBn, bengaliNumerals = bnDigits)
        fun fmtMonth(m: String, short: Boolean = false) = DateUtil.formatMonthYear(m, short = short, isBengali = isBn, bengaliNumerals = bnDigits)
        fun fmtNum(n: Int) = LocalizationHelper.toDisplayDigits(n.toString(), bnDigits)
        fun txt(en: String, bn: String) = if (isBn) bn else en

        return when (type) {
            ReportType.MONTHLY_RENT -> {
                val filtered = b.charges.filter { it.billingMonth == month && it.chargeType == ChargeType.RENT && it.status != ChargeStatus.REVERSED }
                val rows = filtered.map { ch ->
                    listOf(
                        propMap[ch.propertyId]?.name ?: "-",
                        unitMap[ch.unitId]?.unitNumber ?: "-",
                        tenantMap[ch.tenantId]?.fullName ?: "-",
                        fmtMoney(ch.netAmountPoisha),
                        fmtMoney(ch.paidAmountPoisha),
                        fmtMoney(ch.outstandingPoisha),
                        LocalizationHelper.chargeStatusLabel(ch.status, isBn)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = fmtMonth(month),
                    headers = listOf(
                        txt("Property", "প্রপার্টি"),
                        txt("Unit", "ইউনিট"),
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Net Rent", "নিট ভাড়া"),
                        txt("Paid", "পরিশোধিত"),
                        txt("Due", "বকেয়া"),
                        txt("Status", "অবস্থা")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Rent Billed", "মোট ভাড়া বিল") to fmtMoney(filtered.sumOf { it.netAmountPoisha }),
                        txt("Total Collected", "মোট আদায়") to fmtMoney(filtered.sumOf { it.paidAmountPoisha }),
                        txt("Total Due", "মোট বকেয়া") to fmtMoney(filtered.sumOf { it.outstandingPoisha })
                    )
                )
            }

            ReportType.ANNUAL_RENT -> {
                val yearCharges = b.charges.filter { it.billingMonth.startsWith(yearPrefix) && it.status != ChargeStatus.REVERSED }
                val byMonth = yearCharges.groupBy { it.billingMonth }.toSortedMap()
                val rows = byMonth.map { (m, list) ->
                    listOf(
                        fmtMonth(m, true),
                        fmtNum(list.size),
                        fmtMoney(list.sumOf { it.netAmountPoisha }),
                        fmtMoney(list.sumOf { it.paidAmountPoisha }),
                        fmtMoney(list.sumOf { it.outstandingPoisha })
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt(
                        "Fiscal Year $yearPrefix (Rent & Utilities)",
                        "অর্থবছর ${LocalizationHelper.toDisplayDigits(yearPrefix, isBn || bnDigits)} (ভাড়া ও ইউটিলিটি)"
                    ),
                    headers = listOf(
                        txt("Month", "মাস"),
                        txt("Charges", "চার্জসমূহ"),
                        txt("Net Billed", "নিট বিল"),
                        txt("Collected", "আদায়"),
                        txt("Outstanding", "বকেয়া")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Annual Rent Billed", "বার্ষিক ভাড়া বিল") to fmtMoney(yearCharges.filter { it.chargeType == ChargeType.RENT }.sumOf { it.netAmountPoisha }),
                        txt("Annual Billed", "বার্ষিক মোট বিল") to fmtMoney(yearCharges.sumOf { it.netAmountPoisha }),
                        txt("Annual Collected", "বার্ষিক মোট আদায়") to fmtMoney(yearCharges.sumOf { it.paidAmountPoisha }),
                        txt("Annual Outstanding", "বার্ষিক বকেয়া") to fmtMoney(yearCharges.sumOf { it.outstandingPoisha })
                    )
                )
            }

            ReportType.PROPERTY_WISE -> {
                val monthCharges = b.charges.filter { it.billingMonth == month && it.status != ChargeStatus.REVERSED }
                val monthExpenses = b.expenses.filter { it.expenseDateIso.startsWith(month) && it.status == ExpenseStatus.POSTED }
                val rows = buildList {
                    a.properties.filter { !it.isArchived }.forEach { p ->
                        val pCharges = monthCharges.filter { it.propertyId == p.id }
                        val pExpenses = monthExpenses.filter { it.propertyId == p.id }
                        val billed = pCharges.sumOf { it.netAmountPoisha }
                        val collected = pCharges.sumOf { it.paidAmountPoisha }
                        val exp = pExpenses.sumOf { it.amountPoisha }
                        add(
                            listOf(
                                p.name,
                                fmtNum(a.units.count { it.propertyId == p.id && it.status != UnitStatus.ARCHIVED }),
                                fmtMoney(billed),
                                fmtMoney(collected),
                                fmtMoney(exp),
                                fmtMoney(collected - exp)
                            )
                        )
                    }
                    val generalExp = monthExpenses.filter { it.propertyId == null }.sumOf { it.amountPoisha }
                    if (generalExp > 0L) {
                        add(
                            listOf(
                                txt("General / Portfolio", "সাধারণ / পোর্টফোলিও"),
                                "-",
                                fmtMoney(0L),
                                fmtMoney(0L),
                                fmtMoney(generalExp),
                                fmtMoney(-generalExp)
                            )
                        )
                    }
                }
                val totalBilled = monthCharges.sumOf { it.netAmountPoisha }
                val totalCollected = monthCharges.sumOf { it.paidAmountPoisha }
                val totalExp = monthExpenses.sumOf { it.amountPoisha }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = fmtMonth(month),
                    headers = listOf(
                        txt("Property", "প্রপার্টি"),
                        txt("Units", "ইউনিট"),
                        txt("Billed", "বিলকৃত"),
                        txt("Collected", "আদায়"),
                        txt("Expense", "খরচ"),
                        txt("Net", "নিট")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Billed", "মোট বিলকৃত") to fmtMoney(totalBilled),
                        txt("Total Collected", "মোট আদায়") to fmtMoney(totalCollected),
                        txt("Total Expenses", "মোট খরচ") to fmtMoney(totalExp),
                        txt("Net Cashflow", "নিট নগদ প্রবাহ") to fmtMoney(totalCollected - totalExp)
                    )
                )
            }

            ReportType.TENANT_WISE -> {
                val advAccId = c.accounts.firstOrNull { it.code == AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY }?.id
                val allLines = c.entries.flatMap { it.lines }
                val linesByTenant = allLines.groupBy { it.tenantId }
                val chargesByTenant = b.charges.filter { it.status != ChargeStatus.REVERSED }.groupBy { it.tenantId }

                var totalBilled = 0L
                var totalPaid = 0L
                var totalDue = 0L
                var totalAdv = 0L
                val rows = a.tenants.mapNotNull { t ->
                    val tCharges = chargesByTenant[t.id].orEmpty()
                    val billed = tCharges.sumOf { it.netAmountPoisha }
                    val paid = tCharges.sumOf { it.paidAmountPoisha }
                    val due = tCharges.sumOf { it.outstandingPoisha }
                    val adv = if (advAccId != null) {
                        AccountingEngine.computeTenantAdvanceBalance(advAccId, linesByTenant[t.id].orEmpty())
                    } else 0L
                    if (t.isArchived && billed == 0L && paid == 0L && due == 0L && adv == 0L) {
                        null
                    } else {
                        totalBilled += billed
                        totalPaid += paid
                        totalDue += due
                        totalAdv += adv
                        listOf(
                            t.fullName,
                            t.mobileNumber,
                            fmtMoney(billed),
                            fmtMoney(paid),
                            fmtMoney(due),
                            fmtMoney(adv)
                        )
                    }
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("Cumulative Tenant Balances", "ভাড়াটিয়াদের সামগ্রিক ব্যালেন্স"),
                    headers = listOf(
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Phone", "ফোন"),
                        txt("Billed", "বিলকৃত"),
                        txt("Paid", "পরিশোধিত"),
                        txt("Due", "বকেয়া"),
                        txt("Advance", "অগ্রিম")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Billed", "মোট বিলকৃত") to fmtMoney(totalBilled),
                        txt("Total Paid", "মোট পরিশোধিত") to fmtMoney(totalPaid),
                        txt("Total Due", "মোট বকেয়া") to fmtMoney(totalDue),
                        txt("Total Advance", "মোট অগ্রিম") to fmtMoney(totalAdv)
                    )
                )
            }

            ReportType.UNIT_WISE -> {
                val activeTenancyByUnit = a.tenancies.filter { it.status == TenancyStatus.ACTIVE }.associateBy { it.unitId }
                val activeUnits = a.units.filter { it.status != UnitStatus.ARCHIVED }
                var totalBaseRent = 0L
                var totalMonthDue = 0L
                val rows = activeUnits.map { u ->
                    val ten = activeTenancyByUnit[u.id]
                    val tenantName = ten?.let { tenantMap[it.tenantId]?.fullName } ?: "-"
                    val uCharges = b.charges.filter { it.unitId == u.id && it.billingMonth == month && it.status != ChargeStatus.REVERSED }
                    val uDue = uCharges.sumOf { it.outstandingPoisha }
                    totalBaseRent += u.defaultRentPoisha
                    totalMonthDue += uDue
                    listOf(
                        propMap[u.propertyId]?.name ?: "-",
                        u.unitNumber,
                        LocalizationHelper.unitStatusLabel(u.status, isBn),
                        tenantName,
                        fmtMoney(u.defaultRentPoisha),
                        fmtMoney(uDue)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = fmtMonth(month),
                    headers = listOf(
                        txt("Property", "প্রপার্টি"),
                        txt("Unit", "ইউনিট"),
                        txt("Status", "অবস্থা"),
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Base Rent", "মূল ভাড়া"),
                        txt("Month Due", "মাসের বকেয়া")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Active Units", "সক্রিয় ইউনিট") to fmtNum(activeUnits.size),
                        txt("Total Base Rent", "মোট মূল ভাড়া") to fmtMoney(totalBaseRent),
                        txt("Total Month Due", "মোট মাসের বকেয়া") to fmtMoney(totalMonthDue)
                    )
                )
            }

            ReportType.COLLECTION -> {
                val monthPayments = b.payments.filter { it.transactionDateIso.startsWith(month) && it.status == "POSTED" }
                val rows = monthPayments.map { p ->
                    listOf(
                        fmtDate(p.transactionDateIso),
                        p.receiptNumber,
                        tenantMap[p.tenantId]?.fullName ?: "-",
                        LocalizationHelper.paymentMethodLabel(p.paymentMethodCode, isBn),
                        fmtMoney(p.allocatedAmountPoisha),
                        fmtMoney(p.advanceAmountPoisha),
                        fmtMoney(p.totalAmountPoisha)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = fmtMonth(month),
                    headers = listOf(
                        txt("Date", "তারিখ"),
                        txt("Receipt", "রসিদ"),
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Method", "মাধ্যম"),
                        txt("Applied", "সমন্বিত"),
                        txt("Advance", "অগ্রিম"),
                        txt("Total", "মোট")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Applied to Bills", "বিলে সমন্বয়") to fmtMoney(monthPayments.sumOf { it.allocatedAmountPoisha }),
                        txt("Added to Advance", "অগ্রিমে জমা") to fmtMoney(monthPayments.sumOf { it.advanceAmountPoisha }),
                        txt("Total Collected", "মোট আদায়") to fmtMoney(monthPayments.sumOf { it.totalAmountPoisha })
                    )
                )
            }

            ReportType.OUTSTANDING -> {
                val open = b.charges
                    .filter { it.status in listOf(ChargeStatus.UNPAID, ChargeStatus.PARTIAL) && it.outstandingPoisha > 0L }
                    .sortedWith(compareBy<Charge> { it.dueDateIso }.thenBy { it.billingMonth })
                val rows = open.map { ch ->
                    listOf(
                        tenantMap[ch.tenantId]?.fullName ?: "-",
                        unitMap[ch.unitId]?.unitNumber ?: "-",
                        ch.description,
                        fmtDate(ch.dueDateIso),
                        fmtMoney(ch.netAmountPoisha),
                        fmtMoney(ch.paidAmountPoisha),
                        fmtMoney(ch.outstandingPoisha)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("All Unpaid & Partial Charges (Oldest First)", "সকল অপরিশোধিত ও আংশিক বিল (পুরানো আগে)"),
                    headers = listOf(
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Unit", "ইউনিট"),
                        txt("Description", "বিবরণ"),
                        txt("Due Date", "বকেয়া তারিখ"),
                        txt("Net", "নিট"),
                        txt("Paid", "পরিশোধিত"),
                        txt("Due", "বকেয়া")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Open Bills", "বকেয়া বিল সংখ্যা") to fmtNum(open.size),
                        txt("Total Outstanding Receivables", "মোট বকেয়া পাওনা") to fmtMoney(open.sumOf { it.outstandingPoisha })
                    )
                )
            }

            ReportType.ADVANCE -> {
                val advAccId = c.accounts.firstOrNull { it.code == AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY }?.id
                val linesByTenant = c.entries.flatMap { it.lines }.groupBy { it.tenantId }
                val chargesByTenant = b.charges.filter { it.status != ChargeStatus.REVERSED }.groupBy { it.tenantId }
                var totalAdv = 0L
                val rows = a.tenants.mapNotNull { t ->
                    val adv = if (advAccId != null) {
                        AccountingEngine.computeTenantAdvanceBalance(advAccId, linesByTenant[t.id].orEmpty())
                    } else 0L
                    if (adv <= 0L) {
                        null
                    } else {
                        totalAdv += adv
                        val due = chargesByTenant[t.id].orEmpty().sumOf { it.outstandingPoisha }
                        listOf(
                            t.fullName,
                            t.mobileNumber,
                            fmtMoney(adv),
                            fmtMoney(due)
                        )
                    }
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("Tenant Advance Liability Balances", "ভাড়াটিয়া অগ্রিম দায় হিসাব"),
                    headers = listOf(
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Mobile", "মোবাইল"),
                        txt("Advance Held", "জমা অগ্রিম"),
                        txt("Open Due", "বকেয়া")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Advance Liability", "মোট অগ্রিম দায়") to fmtMoney(totalAdv)
                    )
                )
            }

            ReportType.SECURITY_DEPOSIT -> {
                val tenancyMap = a.tenancies.associateBy { it.id }
                var totalShortfall = 0L
                val rows = b.deposits.map { d ->
                    val tenancy = tenancyMap[d.tenancyId]
                    val isClosed = tenancy?.status == TenancyStatus.ENDED || tenancy?.status == TenancyStatus.TERMINATED
                    val shortfall = if (isClosed) 0L else (d.requiredAmountPoisha - d.heldBalancePoisha).coerceAtLeast(0L)
                    totalShortfall += shortfall
                    listOf(
                        tenantMap[d.tenantId]?.fullName ?: "-",
                        fmtMoney(d.requiredAmountPoisha),
                        fmtMoney(d.heldBalancePoisha),
                        fmtMoney(shortfall)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("Security Deposit Liability Register", "জামানত দায় রেজিস্টার"),
                    headers = listOf(
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Required", "নির্ধারিত"),
                        txt("Held Liability", "জমাকৃত দায়"),
                        txt("Shortfall", "ঘাটতি")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Deposit Liability", "মোট জামানত দায়") to fmtMoney(b.deposits.sumOf { it.heldBalancePoisha }),
                        txt("Total Active Shortfall", "সক্রিয় মোট ঘাটতি") to fmtMoney(totalShortfall)
                    )
                )
            }

            ReportType.UTILITY -> {
                val utils = b.charges.filter { it.billingMonth == month && it.chargeType != ChargeType.RENT && it.status != ChargeStatus.REVERSED }
                val rows = utils.map { ch ->
                    listOf(
                        unitMap[ch.unitId]?.unitNumber ?: "-",
                        tenantMap[ch.tenantId]?.fullName ?: "-",
                        LocalizationHelper.chargeTypeLabel(ch.chargeType, isBn),
                        ch.description,
                        fmtMoney(ch.netAmountPoisha),
                        fmtMoney(ch.outstandingPoisha)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = fmtMonth(month),
                    headers = listOf(
                        txt("Unit", "ইউনিট"),
                        txt("Tenant", "ভাড়াটিয়া"),
                        txt("Type", "ধরন"),
                        txt("Description", "বিবরণ"),
                        txt("Net", "নিট"),
                        txt("Due", "বকেয়া")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Utilities Billed", "মোট ইউটিলিটি বিল") to fmtMoney(utils.sumOf { it.netAmountPoisha }),
                        txt("Total Collected", "মোট আদায়") to fmtMoney(utils.sumOf { it.paidAmountPoisha }),
                        txt("Total Due", "মোট বকেয়া") to fmtMoney(utils.sumOf { it.outstandingPoisha })
                    )
                )
            }

            ReportType.EXPENSE -> {
                val exps = b.expenses.filter { it.expenseDateIso.startsWith(month) && it.status == ExpenseStatus.POSTED }
                val rows = exps.map { e ->
                    val catName = catMap[e.categoryId]?.let { LocalizationHelper.expenseCategoryName(it, isBn) } ?: "-"
                    listOf(
                        fmtDate(e.expenseDateIso),
                        catName,
                        e.propertyId?.let { propMap[it]?.name } ?: txt("General", "সাধারণ"),
                        e.title,
                        LocalizationHelper.paymentMethodLabel(e.paymentMethodCode, isBn),
                        fmtMoney(e.amountPoisha)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = fmtMonth(month),
                    headers = listOf(
                        txt("Date", "তারিখ"),
                        txt("Category", "খাত"),
                        txt("Property", "প্রপার্টি"),
                        txt("Title", "বিবরণ"),
                        txt("Method", "মাধ্যম"),
                        txt("Amount", "পরিমাণ")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Posted Expenses", "মোট পোস্টকৃত খরচ") to fmtMoney(exps.sumOf { it.amountPoisha })
                    )
                )
            }

            ReportType.CASH_BOOK -> {
                val cashAccCodes = setOf("1010", "1020", "1030", "1031", "1032", "1033")
                val cashAccIds = c.accounts.filter { it.code in cashAccCodes }.map { it.id }.toSet()
                var totalIn = 0L
                var totalOut = 0L
                val cashRows = c.entries.flatMap { j ->
                    j.lines.filter { it.accountId in cashAccIds }.map { l ->
                        totalIn += l.debitPoisha
                        totalOut += l.creditPoisha
                        val acc = accMap[l.accountId]
                        val accName = if (acc != null) LocalizationHelper.accountName(acc, isBn) else "-"
                        listOf(
                            fmtDate(j.entry.transactionDateIso),
                            j.entry.entryNumber,
                            accName,
                            j.entry.description,
                            if (l.debitPoisha > 0) fmtMoney(l.debitPoisha) else "-",
                            if (l.creditPoisha > 0) fmtMoney(l.creditPoisha) else "-"
                        )
                    }
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("Cumulative Cash, Bank & MFS Ledger", "সর্বমোট নগদ, ব্যাংক ও MFS খতিয়ান"),
                    headers = listOf(
                        txt("Date", "তারিখ"),
                        txt("Entry", "এন্ট্রি"),
                        txt("Account", "হিসাব"),
                        txt("Description", "বিবরণ"),
                        txt("In (Dr)", "জমা (ডেবিট)"),
                        txt("Out (Cr)", "খরচ (ক্রেডিট)")
                    ),
                    rows = cashRows,
                    footerSummary = listOf(
                        txt("Total Cash In", "মোট নগদ জমা") to fmtMoney(totalIn),
                        txt("Total Cash Out", "মোট নগদ প্রদান") to fmtMoney(totalOut),
                        txt("Net Cash Balance", "নিট নগদ স্থিতি") to fmtMoney(totalIn - totalOut)
                    )
                )
            }

            ReportType.GENERAL_LEDGER -> {
                var totalDr = 0L
                var totalCr = 0L
                val glRows = c.entries.flatMap { j ->
                    j.lines.map { l ->
                        totalDr += l.debitPoisha
                        totalCr += l.creditPoisha
                        val acc = accMap[l.accountId]
                        val accLabel = if (acc != null) "${acc.code} ${LocalizationHelper.accountName(acc, isBn)}" else ""
                        listOf(
                            fmtDate(j.entry.transactionDateIso),
                            j.entry.entryNumber,
                            accLabel,
                            j.entry.description,
                            fmtMoney(l.debitPoisha),
                            fmtMoney(l.creditPoisha)
                        )
                    }
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("All-Time Double-Entry Journal Lines", "সর্বমোট ডাবল-এন্ট্রি জার্নাল লাইন"),
                    headers = listOf(
                        txt("Date", "তারিখ"),
                        txt("Entry #", "এন্ট্রি নং"),
                        txt("Account", "হিসাব"),
                        txt("Description", "বিবরণ"),
                        txt("Debit", "ডেবিট"),
                        txt("Credit", "ক্রেডিট")
                    ),
                    rows = glRows,
                    footerSummary = listOf(
                        txt("Total Debits", "মোট ডেবিট") to fmtMoney(totalDr),
                        txt("Total Credits", "মোট ক্রেডিট") to fmtMoney(totalCr)
                    )
                )
            }

            ReportType.TRIAL_BALANCE -> {
                val rows = c.trialBalance.rows.map { r ->
                    listOf(
                        r.account.code,
                        LocalizationHelper.accountName(r.account, isBn),
                        LocalizationHelper.accountTypeLabel(r.account.accountType, isBn),
                        fmtMoney(r.totalDebitPoisha),
                        fmtMoney(r.totalCreditPoisha),
                        fmtMoney(r.netBalancePoisha)
                    )
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = if (c.trialBalance.isBalanced) {
                        txt("Balanced (Debit == Credit)", "সামঞ্জস্যপূর্ণ (ডেবিট == ক্রেডিট)")
                    } else {
                        txt("Unbalanced", "অসামঞ্জস্যপূর্ণ")
                    },
                    headers = listOf(
                        txt("Code", "কোড"),
                        txt("Account", "হিসাব"),
                        txt("Type", "ধরন"),
                        txt("Total Dr", "মোট ডেবিট"),
                        txt("Total Cr", "মোট ক্রেডিট"),
                        txt("Net Balance", "নিট স্থিতি")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Debits", "মোট ডেবিট") to fmtMoney(c.trialBalance.totalDebitPoisha),
                        txt("Total Credits", "মোট ক্রেডিট") to fmtMoney(c.trialBalance.totalCreditPoisha)
                    )
                )
            }

            ReportType.INCOME_EXPENSE -> {
                val incomeRows = c.trialBalance.rows.filter { it.account.accountType == AccountType.INCOME }
                val expenseRows = c.trialBalance.rows.filter { it.account.accountType == AccountType.EXPENSE }
                val totalIncome = incomeRows.sumOf { it.netBalancePoisha }
                val totalExpense = expenseRows.sumOf { it.netBalancePoisha }
                val rows = buildList {
                    incomeRows.forEach {
                        add(
                            listOf(
                                txt("INCOME", "আয়"),
                                it.account.code,
                                LocalizationHelper.accountName(it.account, isBn),
                                fmtMoney(it.netBalancePoisha)
                            )
                        )
                    }
                    expenseRows.forEach {
                        add(
                            listOf(
                                txt("EXPENSE", "ব্যয়"),
                                it.account.code,
                                LocalizationHelper.accountName(it.account, isBn),
                                fmtMoney(it.netBalancePoisha)
                            )
                        )
                    }
                }
                TabularReportData(
                    title = type.localizedTitle(isBn),
                    subtitle = txt("Cumulative Operating Statement", "সামগ্রিক আয়-ব্যয় বিবরণী"),
                    headers = listOf(
                        txt("Section", "বিভাগ"),
                        txt("Code", "কোড"),
                        txt("Account", "হিসাব"),
                        txt("Amount", "পরিমাণ")
                    ),
                    rows = rows,
                    footerSummary = listOf(
                        txt("Total Income", "মোট আয়") to fmtMoney(totalIncome),
                        txt("Total Expenses", "মোট খরচ") to fmtMoney(totalExpense),
                        txt("Net Operating Income", "নিট পরিচালন আয়") to fmtMoney(totalIncome - totalExpense)
                    )
                )
            }
        }
    }

    private data class BundleA(
        val properties: List<Property>,
        val units: List<UnitItem>,
        val tenants: List<Tenant>,
        val tenancies: List<Tenancy>,
        val summaries: List<TenantFinancialSummary>
    )

    private data class BundleB(
        val charges: List<Charge>,
        val payments: List<Payment>,
        val deposits: List<DepositAccount>,
        val expenses: List<Expense>,
        val categories: List<ExpenseCategory>
    )

    private data class BundleC(
        val accounts: List<Account>,
        val entries: List<JournalEntryWithLines>,
        val trialBalance: TrialBalanceReport
    )
}
