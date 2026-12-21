package com.example

import com.example.core.common.DateUtil
import com.example.core.common.MoneyFormatter
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.AuditLog
import com.example.domain.model.BackupHistoryItem
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DepositAccount
import com.example.domain.model.DepositTransaction
import com.example.domain.model.DepositTxType
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.NormalBalance
import com.example.domain.model.OwnerProfile
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Property
import com.example.domain.model.PropertyFinancialSummary
import com.example.domain.model.Reminder
import com.example.domain.model.ReminderType
import com.example.domain.model.RentTerm
import com.example.domain.model.Tenancy
import com.example.domain.model.TenancyStatus
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.TrialBalanceReport
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus
import com.example.domain.model.UtilityBillingMode
import com.example.domain.model.UtilityMeter
import com.example.domain.model.UtilityReading
import com.example.domain.model.UtilityType
import com.example.domain.model.ValidationException
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.DepositRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.SystemRepository
import com.example.domain.repository.TenantRepository
import com.example.feature.billing.BillingViewModel
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.deposits.DepositsViewModel
import com.example.feature.expenses.ExpensesViewModel
import com.example.feature.ledger.LedgerSourceFilter
import com.example.feature.ledger.LedgerViewModel
import com.example.feature.payments.PaymentsViewModel
import com.example.feature.properties.PropertiesViewModel
import com.example.feature.reminders.RemindersViewModel
import com.example.feature.reports.ReportType
import com.example.feature.reports.ReportsViewModel
import com.example.feature.tenants.TenantFilter
import com.example.feature.tenants.TenantsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class UserActionsAuditJvmTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `date and money input normalization handles Bengali digits and rejects invalid inputs`() {
        assertEquals("2026-12-05", DateUtil.normalizeIsoDateOrNull(" ২০২৬-১২-০৫ "))
        assertTrue(DateUtil.isValidIsoDate("২০২৪-০২-২৯"))
        assertNull(DateUtil.normalizeIsoDateOrNull("2026-02-30"))
        assertFalse(DateUtil.isValidIsoDate("2026-13-01"))
        assertFalse(DateUtil.isValidIsoDate("not-a-date"))

        assertEquals(2_500_050L, MoneyFormatter.parseBdtToPoisha("৳ ২৫,০০০.৫০"))
        assertNull(MoneyFormatter.parseBdtToPoisha("-100"))
        assertNull(MoneyFormatter.parseBdtToPoisha(""))
    }

    @Test
    fun `all user actions across every feature ViewModel execute, validate, and preserve balanced double entry`() = runBlocking {
        val env = StatefulTestEnv()
        val propertiesVm = PropertiesViewModel(env.portfolioRepo, env.tenantRepo)
        val tenantsVm = TenantsViewModel(env.tenantRepo, env.portfolioRepo, env.billingRepo, env.paymentRepo)
        val billingVm = BillingViewModel(env.billingRepo, env.tenantRepo, env.portfolioRepo)
        val paymentsVm = PaymentsViewModel(env.tenantRepo, env.billingRepo, env.paymentRepo)
        val depositsVm = DepositsViewModel(env.depositRepo, env.tenantRepo, env.portfolioRepo, env.paymentRepo, env.billingRepo)
        val expensesVm = ExpensesViewModel(env.expenseRepo, env.portfolioRepo, env.paymentRepo)
        val dashboardVm = DashboardViewModel(env.portfolioRepo, env.accountingRepo)
        val ledgerVm = LedgerViewModel(env.accountingRepo)
        val reportsVm = ReportsViewModel(
            env.portfolioRepo,
            env.tenantRepo,
            env.billingRepo,
            env.paymentRepo,
            env.depositRepo,
            env.expenseRepo,
            env.accountingRepo
        )
        val remindersVm = RemindersViewModel(env.systemRepo)

        val collectors = listOf(
            launch(testDispatcher) { propertiesVm.uiState.collect {} },
            launch(testDispatcher) { tenantsVm.uiState.collect {} },
            launch(testDispatcher) { billingVm.uiState.collect {} },
            launch(testDispatcher) { paymentsVm.uiState.collect {} },
            launch(testDispatcher) { depositsVm.uiState.collect {} },
            launch(testDispatcher) { expensesVm.uiState.collect {} },
            launch(testDispatcher) { dashboardVm.uiState.collect {} },
            launch(testDispatcher) { ledgerVm.uiState.collect {} },
            launch(testDispatcher) { reportsVm.uiState.collect {} },
            launch(testDispatcher) { remindersVm.uiState.collect {} }
        )

        try {
            // 1. Property & Unit actions (create, edit, invalid rent rejection, status toggle)
            propertiesVm.saveProperty(null, "Greenview Heights", "Banani, Dhaka", "Apartment", "Flagship residential", null)
            val property = propertiesVm.uiState.first { it.summaries.isNotEmpty() }.summaries.single().property
            propertiesVm.saveProperty(property.id, "Greenview Heights", "Road 11, Banani", "Residential", "Updated", null)
            assertEquals("Road 11, Banani", env.properties.value.single().address)

            var invalidUnitResult: Pair<Boolean, String?>? = null
            propertiesVm.saveUnit(null, property.id, "4A", "4", 1350, 3, 2, "invalid", UnitStatus.VACANT, "") { ok, err ->
                invalidUnitResult = ok to err
            }
            assertEquals(false, invalidUnitResult?.first)
            assertNotNull(invalidUnitResult?.second)

            propertiesVm.saveUnit(null, property.id, "4A", "4", 1350, 3, 2, "25000", UnitStatus.VACANT, "Corner unit")
            propertiesVm.saveUnit(null, property.id, "4B", "4", 1100, 2, 2, "18000", UnitStatus.VACANT, "Spare unit")
            val unit4A = env.units.value.first { it.unitNumber == "4A" }
            val unit4B = env.units.value.first { it.unitNumber == "4B" }

            propertiesVm.updateUnitStatus(unit4B.id, UnitStatus.MAINTENANCE)
            assertEquals(UnitStatus.MAINTENANCE, env.units.value.first { it.id == unit4B.id }.status)
            propertiesVm.updateUnitStatus(unit4B.id, UnitStatus.VACANT)
            assertEquals(UnitStatus.VACANT, env.units.value.first { it.id == unit4B.id }.status)

            // 2. Tenant & Tenancy actions (create, edit, invalid date rejection, Bengali date acceptance, rent revision)
            tenantsVm.saveTenant(null, "Kamrul Hasan", "01711000111", "Dhaka", null, "NID", "1234", "Nadia", "01711000222", "Prompt payer")
            val tenant = env.tenants.value.single()
            tenantsVm.saveTenant(tenant.id, "Kamrul Hasan", "01711000111", "Banani, Dhaka", null, "NID", "1234", "Nadia", "01711000222", "Updated")
            assertEquals("Banani, Dhaka", env.tenants.value.single().address)

            // Invalid end date before start date must fail
            var invalidTenancyResult: Pair<Boolean, String?>? = null
            propertiesVm.createTenancy(unit4A.id, tenant.id, "2026-01-01", "2025-12-01", "25000", "50000", 5, "AG-01", "") { ok, err ->
                invalidTenancyResult = ok to err
            }
            assertEquals(false, invalidTenancyResult?.first)
            assertNotNull(invalidTenancyResult?.second)

            // Valid Bengali digits startDate normalized and accepted
            propertiesVm.createTenancy(unit4A.id, tenant.id, "২০২৬-০১-০১", null, "25000", "50000", 5, "AG-01", "1-year lease")
            val tenancy = env.tenancies.value.single()
            assertEquals("2026-01-01", tenancy.startDateIso)
            assertEquals(UnitStatus.OCCUPIED, env.units.value.first { it.id == unit4A.id }.status)

            // Occupied unit cannot be manually switched to VACANT
            propertiesVm.updateUnitStatus(unit4A.id, UnitStatus.VACANT)
            assertNotNull(propertiesVm.uiState.first { it.errorMessage != null }.errorMessage)
            propertiesVm.clearError()

            // Rent revision: reject invalid date, accept Bengali date
            var invalidRevisionResult: Pair<Boolean, String?>? = null
            tenantsVm.addRentRevision(tenancy.id, "27000", "2026-02-31", "Bad date") { ok, err ->
                invalidRevisionResult = ok to err
            }
            assertEquals(false, invalidRevisionResult?.first)
            assertNotNull(invalidRevisionResult?.second)
            tenantsVm.addRentRevision(tenancy.id, "27000", "২০২৬-০৭-০১", "Annual increment")
            assertEquals(2, env.rentTerms.value.count { it.tenancyId == tenancy.id })

            // 3. Billing actions (monthly rent generation + idempotency + manual charge + meter reading + discount/waiver)
            billingVm.generateMonthlyRent()
            assertEquals(1, env.charges.value.size)
            val rentCharge = env.charges.value.single()
            assertEquals(2_500_000L, rentCharge.grossAmountPoisha)

            // Idempotent re-run creates 0 new charges
            billingVm.generateMonthlyRent()
            assertEquals(1, env.charges.value.size)

            // Manual charge: invalid date rejected, valid charge posted and emits voucher ID
            var invalidChargeResult: Pair<Boolean, String?>? = null
            billingVm.createManualCharge(tenancy.id, ChargeType.SERVICE_CHARGE, null, "Lift & Security", "1500", "2026-99-01") { ok, err ->
                invalidChargeResult = ok to err
            }
            assertEquals(false, invalidChargeResult?.first)
            assertNotNull(invalidChargeResult?.second)

            billingVm.createManualCharge(tenancy.id, ChargeType.SERVICE_CHARGE, null, "Lift & Security", "1500", "২০২৬-০১-০৫")
            assertEquals(2, env.charges.value.size)
            assertNotNull(billingVm.lastPostedJournalEntryId.value)
            billingVm.consumePostedVoucher()

            // Utility meter + meter reading billing: (350 - 0) * 10.29 BDT = 3,601.50 BDT = 360,150 poisha
            billingVm.saveUtilityMeter(unit4A.id, "ut_elec", "MTR-4A", "10.29")
            val meter = env.meters.value.single()
            billingVm.recordMeterReadingAndBill(meter.id, "৩৫০", "2026-01-31")
            val elecCharge = env.charges.value.first { it.chargeType == ChargeType.ELECTRICITY }
            assertEquals(360_150L, elecCharge.grossAmountPoisha)
            assertNotNull(billingVm.lastPostedJournalEntryId.value)
            billingVm.consumePostedVoucher()

            // Discount/waiver on service charge: 500 BDT waiver -> net 1,000 BDT
            val serviceCharge = env.charges.value.first { it.chargeType == ChargeType.SERVICE_CHARGE }
            billingVm.applyDiscountOrWaiver(serviceCharge.id, "500", true, "First month concession")
            assertEquals(100_000L, env.charges.value.first { it.id == serviceCharge.id }.netAmountPoisha)
            assertNotNull(billingVm.lastPostedJournalEntryId.value)
            billingVm.consumePostedVoucher()

            // 4. Security Deposit actions (receive, apply to charge, deduct, partial/full refund)
            depositsVm.receiveDeposit(tenancy.id, "50000", "BANK", "2026-02-30", "Bad date")
            assertNotNull(depositsVm.uiState.first { it.errorMessage != null }.errorMessage)
            depositsVm.clearMessages()

            depositsVm.receiveDeposit(tenancy.id, "50000", "BANK", "২০২৬-০১-০১", "Initial security deposit")
            assertEquals(5_000_000L, env.deposits.value.single().heldBalancePoisha)
            assertNotNull(depositsVm.lastPostedJournalEntryId.value)
            depositsVm.consumePostedVoucher()

            // Apply 1,000 BDT of deposit to service charge -> service charge fully paid!
            depositsVm.applyToCharge(tenancy.id, serviceCharge.id, "1000", "2026-01-10", "Settle service charge")
            assertEquals(ChargeStatus.PAID, env.charges.value.first { it.id == serviceCharge.id }.status)
            assertEquals(4_900_000L, env.deposits.value.single().heldBalancePoisha)
            depositsVm.consumePostedVoucher()

            // 5. Payment & Advance actions (invalid date, overpayment -> advance, reversal, apply advance)
            paymentsVm.postPayment(tenant.id, tenancy.id, "10000", "CASH", "R1", "2026-02-30", "")
            assertNotNull(paymentsVm.uiState.first { it.errorMessage != null }.errorMessage)
            paymentsVm.clearMessages()

            // Remaining open charges: rent (25,000) + elec (3,601.50) = 28,601.50 BDT.
            // Pay 30,000 BDT -> settles both and leaves 1,398.50 BDT (139,850 poisha) advance!
            paymentsVm.postPayment(tenant.id, tenancy.id, "30,000", "BKASH", "BKX-901", "২০২৬-০১-১৫", "Rent + Elec + Adv")
            assertNotNull(paymentsVm.lastPostedJournalEntryId.value)
            paymentsVm.consumePostedVoucher()
            assertEquals(139_850L, env.advanceBalanceForTenant(tenant.id))

            // Post a second manual charge of 2,000 BDT and apply advance 1,398.50 BDT to it
            billingVm.createManualCharge(tenancy.id, ChargeType.OTHER, null, "Parking Fee", "2000", "2026-01-20")
            val parkingCharge = env.charges.value.first { it.description == "Parking Fee" }
            paymentsVm.applyAdvanceToCharge(tenant.id, parkingCharge.id, 139_850L)
            assertEquals(0L, env.advanceBalanceForTenant(tenant.id))
            assertEquals(60_150L, env.charges.value.first { it.id == parkingCharge.id }.outstandingPoisha)

            // Post a separate payment for the remaining 601.50 BDT and then reverse it
            paymentsVm.postPayment(tenant.id, tenancy.id, "601.50", "CASH", "C-2", "2026-01-21", "Parking balance")
            val latestPayment = env.payments.value.last()
            assertEquals(0L, env.charges.value.first { it.id == parkingCharge.id }.outstandingPoisha)

            paymentsVm.reversePayment(latestPayment.id, "Cheque bounced / test reversal")
            assertEquals(60_150L, env.charges.value.first { it.id == parkingCharge.id }.outstandingPoisha)
            assertNotNull(paymentsVm.lastPostedJournalEntryId.value)
            paymentsVm.consumePostedVoucher()

            // 6. Expense actions (save draft -> post -> post immediate -> reverse; invalid date/amount rejected)
            expensesVm.saveAndMaybePostExpense(null, property.id, unit4A.id, "ec_rep", "Water Pump Fix", "-10", "CASH", "2026-01-12", null, "", true)
            assertNotNull(expensesVm.uiState.first { it.errorMessage != null }.errorMessage)
            expensesVm.clearMessages()

            expensesVm.saveAndMaybePostExpense(null, property.id, unit4A.id, "ec_rep", "Bad Date Exp", "500", "CASH", "2026-99-01", null, "", true)
            assertNotNull(expensesVm.uiState.first { it.errorMessage != null }.errorMessage)
            expensesVm.clearMessages()

            expensesVm.saveAndMaybePostExpense(null, property.id, null, "ec_rep", "Gate Painting", "2000", "CASH", "2026-01-12", null, "Draft", false)
            val draftExp = env.expenses.value.single()
            assertEquals(ExpenseStatus.DRAFT, draftExp.status)

            expensesVm.postExpense(draftExp.id)
            assertEquals(ExpenseStatus.POSTED, env.expenses.value.single().status)
            assertNotNull(expensesVm.lastPostedJournalEntryId.value)
            expensesVm.consumePostedVoucher()

            expensesVm.reverseExpense(draftExp.id, "Duplicate bill")
            assertEquals(ExpenseStatus.REVERSED, env.expenses.value.single().status)
            assertNotNull(expensesVm.lastPostedJournalEntryId.value)
            expensesVm.consumePostedVoucher()

            expensesVm.saveAndMaybePostExpense(null, property.id, unit4A.id, "ec_rep", "Plumbing Repair", "1200", "CASH", "২০২৬-০১-২২", null, "Plumber", true)
            assertNotNull(expensesVm.lastPostedJournalEntryId.value)
            expensesVm.consumePostedVoucher()

            // 7. Deposit deduction + full refund + end tenancy -> unit becomes VACANT
            depositsVm.deductDeposit(tenancy.id, "2000", "2026-01-25", "Wall touch-up")
            assertEquals(4_700_000L, env.deposits.value.single().heldBalancePoisha)
            depositsVm.refundDeposit(tenancy.id, "47000", "BANK", "2026-01-31", true, "Final refund")
            assertEquals(0L, env.deposits.value.single().heldBalancePoisha)

            tenantsVm.endTenancy(tenancy.id, "২০২৬-০১-৩১", terminate = false, reason = "Notice served")
            assertEquals(TenancyStatus.ENDED, env.tenancies.value.single().status)
            assertEquals(UnitStatus.VACANT, env.units.value.first { it.id == unit4A.id }.status)

            // 8. Tenants filters & search
            tenantsVm.setFilter(TenantFilter.DUE)
            tenantsVm.setSearch("Kamrul")
            assertTrue(tenantsVm.uiState.value.summaries.isNotEmpty())
            tenantsVm.setFilter(TenantFilter.ALL)

            // 9. Dashboard property filter & annual/monthly toggle
            dashboardVm.selectProperty(property.id)
            dashboardVm.setAnnualMode(true)
            assertEquals(property.id, dashboardVm.uiState.value.selectedPropertyId)
            assertTrue(dashboardVm.uiState.value.annualMode)

            // 10. General Ledger filters & Trial Balance equality after all actions + reversals
            for (filter in LedgerSourceFilter.entries) {
                ledgerVm.setFilter(filter)
                assertEquals(filter, ledgerVm.uiState.value.selectedFilter)
            }
            val tb = ledgerVm.uiState.value.trialBalance
            assertTrue("Trial balance must stay balanced after all user actions", tb.isBalanced)
            assertEquals(tb.totalDebitPoisha, tb.totalCreditPoisha)

            // 11. All 15 Financial Reports render cleanly
            for (reportType in ReportType.entries) {
                reportsVm.selectReport(reportType)
                val state = reportsVm.uiState.first { !it.isLoading && it.selectedReport == reportType }
                assertTrue("${reportType.name} headers must exist", state.reportData.headers.isNotEmpty())
            }

            // 12. Reminders refresh & mark completed
            remindersVm.refreshReminders()
            val rem1 = env.reminders.value.firstOrNull()
            assertNotNull(rem1)
            remindersVm.markCompleted(rem1!!.id)
            assertTrue(env.reminders.value.first { it.id == rem1.id }.isCompleted)

            // Double-entry fundamental identity across all generated entries
            val assets = tb.rows.filter { it.account.accountType == AccountType.ASSET }.sumOf { it.netBalancePoisha }
            val liabilities = tb.rows.filter { it.account.accountType == AccountType.LIABILITY }.sumOf { it.netBalancePoisha }
            val income = tb.rows.filter { it.account.accountType == AccountType.INCOME }.sumOf { it.netBalancePoisha }
            val expenses = tb.rows.filter { it.account.accountType == AccountType.EXPENSE }.sumOf { it.netBalancePoisha }
            assertEquals(assets - liabilities, income - expenses)
        } finally {
            collectors.forEach { it.cancel() }
        }
    }

    private class StatefulTestEnv {
        val accounts = listOf(
            Account("a_cash", "1010", "Cash in Hand", AccountType.ASSET, NormalBalance.DEBIT, true, true),
            Account("a_bank", "1020", "Bank Account", AccountType.ASSET, NormalBalance.DEBIT, true, true),
            Account("a_bkash", "1030", "bKash Wallet", AccountType.ASSET, NormalBalance.DEBIT, true, true),
            Account("a_ar", "1100", "Tenant Receivables", AccountType.ASSET, NormalBalance.DEBIT, true, true),
            Account("a_dep", "2100", "Security Deposit Liability", AccountType.LIABILITY, NormalBalance.CREDIT, true, true),
            Account("a_adv", "2200", "Tenant Advance Liability", AccountType.LIABILITY, NormalBalance.CREDIT, true, true),
            Account("a_rent", "4010", "Rental Income", AccountType.INCOME, NormalBalance.CREDIT, true, true),
            Account("a_elec", "4110", "Electricity Recovery", AccountType.INCOME, NormalBalance.CREDIT, true, true),
            Account("a_svc", "4200", "Service Charge Income", AccountType.INCOME, NormalBalance.CREDIT, true, true),
            Account("a_ded", "4300", "Deposit Deduction Income", AccountType.INCOME, NormalBalance.CREDIT, true, true),
            Account("a_oth", "4900", "Other Income", AccountType.INCOME, NormalBalance.CREDIT, true, true),
            Account("a_rep", "5010", "Repairs & Maintenance", AccountType.EXPENSE, NormalBalance.DEBIT, true, true)
        )
        val paymentMethods = listOf(
            PaymentMethod("pm_cash", "CASH", "Cash", "a_cash", true),
            PaymentMethod("pm_bank", "BANK", "Bank Transfer", "a_bank", true),
            PaymentMethod("pm_bkash", "BKASH", "bKash", "a_bkash", true)
        )
        val utilityTypes = listOf(
            UtilityType("ut_elec", "Electricity", ChargeType.ELECTRICITY, UtilityBillingMode.METERED, 1000L, "kWh", true)
        )
        val categories = listOf(
            ExpenseCategory("ec_rep", "REPAIR", "Repairs & Maintenance", "a_rep")
        )

        val ownerProfile = MutableStateFlow<OwnerProfile?>(null)
        val properties = MutableStateFlow<List<Property>>(emptyList())
        val units = MutableStateFlow<List<UnitItem>>(emptyList())
        val tenants = MutableStateFlow<List<Tenant>>(emptyList())
        val tenancies = MutableStateFlow<List<Tenancy>>(emptyList())
        val rentTerms = MutableStateFlow<List<RentTerm>>(emptyList())
        val meters = MutableStateFlow<List<UtilityMeter>>(emptyList())
        val readings = MutableStateFlow<List<UtilityReading>>(emptyList())
        val charges = MutableStateFlow<List<Charge>>(emptyList())
        val payments = MutableStateFlow<List<Payment>>(emptyList())
        val deposits = MutableStateFlow<List<DepositAccount>>(emptyList())
        val depositTxs = MutableStateFlow<List<DepositTransaction>>(emptyList())
        val expenses = MutableStateFlow<List<Expense>>(emptyList())
        val entries = MutableStateFlow<List<JournalEntryWithLines>>(emptyList())
        val reminders = MutableStateFlow<List<Reminder>>(emptyList())
        val auditLogs = MutableStateFlow<List<AuditLog>>(emptyList())
        val backups = MutableStateFlow<List<BackupHistoryItem>>(emptyList())
        private val advanceBalances = mutableMapOf<String, Long>()
        private val paymentAllocations = mutableMapOf<String, List<Pair<String, Long>>>()

        private var seq = 1L
        private fun nextId(prefix: String) = "$prefix-${seq++}"
        private fun nextEntryNo() = "JE-${seq++}"

        fun advanceBalanceForTenant(tenantId: String): Long = advanceBalances[tenantId] ?: 0L

        private fun cashAccountForMethod(code: String): String =
            paymentMethods.firstOrNull { it.code == code }?.accountId ?: "a_cash"

        private fun incomeAccountForCharge(type: ChargeType): String = when (type) {
            ChargeType.RENT -> "a_rent"
            ChargeType.ELECTRICITY -> "a_elec"
            ChargeType.SERVICE_CHARGE -> "a_svc"
            else -> "a_oth"
        }

        val portfolioRepo = object : PortfolioRepository {
            override fun observeOwnerProfile() = ownerProfile
            override suspend fun saveOwnerProfile(name: String, phone: String, email: String, businessName: String, address: String) {
                ownerProfile.value = OwnerProfile("owner", name, phone, email, businessName, address, 1L, System.currentTimeMillis())
            }
            override fun observeActiveProperties() = properties.map { list -> list.filter { !it.isArchived } }
            override fun observeAllProperties() = properties
            override fun observeProperty(propertyId: String) = properties.map { list -> list.firstOrNull { it.id == propertyId } }
            override suspend fun saveProperty(id: String?, name: String, address: String, propertyType: String, description: String, imageUri: String?): Property {
                val p = Property(id ?: nextId("prop"), name.trim(), address.trim(), propertyType, description.trim(), imageUri, false, 1L, 1L)
                properties.value = properties.value.filterNot { it.id == p.id } + p
                return p
            }
            override suspend fun archiveProperty(propertyId: String, archived: Boolean) {
                properties.value = properties.value.map { if (it.id == propertyId) it.copy(isArchived = archived) else it }
            }
            override fun observeUnitsForProperty(propertyId: String) = units.map { list -> list.filter { it.propertyId == propertyId } }
            override fun observeAllUnits() = units
            override suspend fun saveUnit(id: String?, propertyId: String, unitNumber: String, floorNumber: String, areaSqFt: Int, bedrooms: Int, bathrooms: Int, defaultRentPoisha: Long, status: UnitStatus, notes: String): UnitItem {
                if (defaultRentPoisha < 0L) throw ValidationException("Negative rent")
                val u = UnitItem(id ?: nextId("unit"), propertyId, unitNumber, floorNumber, areaSqFt, bedrooms, bathrooms, defaultRentPoisha, status, notes, 1L, 1L)
                units.value = units.value.filterNot { it.id == u.id } + u
                return u
            }
            override suspend fun updateUnitStatus(unitId: String, status: UnitStatus) {
                val active = tenancies.value.any { it.unitId == unitId && it.status == TenancyStatus.ACTIVE }
                if (active && status != UnitStatus.OCCUPIED) throw ValidationException("Unit has active tenancy")
                units.value = units.value.map { if (it.id == unitId) it.copy(status = status) else it }
            }
            override fun observePropertySummaries(billingMonth: String): Flow<List<PropertyFinancialSummary>> =
                combine(properties, units, charges, expenses) { props, allUnits, allCharges, allExpenses ->
                    props.filter { !it.isArchived }.map { p ->
                        val pUnits = allUnits.filter { it.propertyId == p.id && it.status != UnitStatus.ARCHIVED }
                        val monthCharges = allCharges.filter { it.propertyId == p.id && it.billingMonth == billingMonth && it.status != ChargeStatus.REVERSED }
                        val allPropCharges = allCharges.filter { it.propertyId == p.id && it.status != ChargeStatus.REVERSED }
                        val col = monthCharges.sumOf { it.paidAmountPoisha }
                        val exp = allExpenses.filter { it.propertyId == p.id && it.status == ExpenseStatus.POSTED }.sumOf { it.amountPoisha }
                        PropertyFinancialSummary(p, pUnits.size, pUnits.count { it.status == UnitStatus.OCCUPIED }, pUnits.count { it.status == UnitStatus.VACANT }, monthCharges.sumOf { it.netAmountPoisha }, col, allPropCharges.sumOf { it.outstandingPoisha }, exp, col - exp)
                    }
                }
        }

        val tenantRepo = object : TenantRepository {
            override fun observeActiveTenants() = tenants.map { it.filter { t -> !t.isArchived } }
            override fun observeAllTenants() = tenants
            override fun observeTenant(tenantId: String) = tenants.map { it.firstOrNull { t -> t.id == tenantId } }
            override suspend fun saveTenant(id: String?, fullName: String, mobileNumber: String, address: String, photoUri: String?, identityType: String?, identityNumberMasked: String?, emergencyContactName: String?, emergencyContactPhone: String?, notes: String): Tenant {
                val t = Tenant(id ?: nextId("ten"), fullName, mobileNumber, address, photoUri, identityType, identityNumberMasked, emergencyContactName, emergencyContactPhone, notes, false, 1L, 1L)
                tenants.value = tenants.value.filterNot { it.id == t.id } + t
                return t
            }
            override suspend fun archiveTenant(tenantId: String, archived: Boolean) {
                tenants.value = tenants.value.map { if (it.id == tenantId) it.copy(isArchived = archived) else it }
            }
            override fun observeAllTenancies() = tenancies
            override fun observeActiveTenancies() = tenancies.map { it.filter { tn -> tn.status == TenancyStatus.ACTIVE } }
            override fun observeTenanciesForUnit(unitId: String) = tenancies.map { it.filter { tn -> tn.unitId == unitId } }
            override fun observeTenanciesForTenant(tenantId: String) = tenancies.map { it.filter { tn -> tn.tenantId == tenantId } }
            override fun observeRentTerms(tenancyId: String) = rentTerms.map { it.filter { rt -> rt.tenancyId == tenancyId } }
            override suspend fun createTenancy(unitId: String, tenantId: String, startDateIso: String, endDateIso: String?, monthlyRentPoisha: Long, securityDepositRequiredPoisha: Long, dueDay: Int, agreementNumber: String?, agreementNotes: String): Tenancy {
                val tn = Tenancy(nextId("tenancy"), unitId, tenantId, startDateIso, endDateIso, securityDepositRequiredPoisha, dueDay, "MONTHLY", agreementNumber, agreementNotes, TenancyStatus.ACTIVE, null, null, 1L, 1L)
                tenancies.value = tenancies.value + tn
                rentTerms.value = rentTerms.value + RentTerm(nextId("rt"), tn.id, monthlyRentPoisha, startDateIso, null, "Initial", 1L)
                deposits.value = deposits.value + DepositAccount(nextId("dep"), tn.id, tenantId, securityDepositRequiredPoisha, 0L, 1L)
                units.value = units.value.map { if (it.id == unitId) it.copy(status = UnitStatus.OCCUPIED) else it }
                return tn
            }
            override suspend fun updateRentTerm(tenancyId: String, newMonthlyRentPoisha: Long, effectiveFromIso: String, reason: String): RentTerm {
                val rt = RentTerm(nextId("rt"), tenancyId, newMonthlyRentPoisha, effectiveFromIso, null, reason, 1L)
                rentTerms.value = rentTerms.value + rt
                return rt
            }
            override suspend fun endOrTerminateTenancy(tenancyId: String, endDateIso: String, terminate: Boolean, reason: String?) {
                val target = tenancies.value.first { it.id == tenancyId }
                val nextStatus = if (terminate) TenancyStatus.TERMINATED else TenancyStatus.ENDED
                tenancies.value = tenancies.value.map { if (it.id == tenancyId) it.copy(status = nextStatus, endDateIso = endDateIso, terminationReason = reason) else it }
                units.value = units.value.map { if (it.id == target.unitId) it.copy(status = UnitStatus.VACANT) else it }
            }
            override fun observeTenantFinancialSummary(tenantId: String) = observeAllTenantSummaries().map { it.firstOrNull { s -> s.tenant.id == tenantId } }
            override fun observeAllTenantSummaries(): Flow<List<TenantFinancialSummary>> =
                combine(tenants, tenancies, charges) { allT, allTn, allCh ->
                    allT.filter { !it.isArchived }.map { t ->
                        val active = allTn.firstOrNull { it.tenantId == t.id && it.status == TenancyStatus.ACTIVE }
                        val tCharges = allCh.filter { it.tenantId == t.id && it.status != ChargeStatus.REVERSED }
                        TenantFinancialSummary(
                            tenant = t,
                            activeTenancy = active,
                            totalBilledPoisha = tCharges.sumOf { it.netAmountPoisha },
                            totalPaidPoisha = tCharges.sumOf { it.paidAmountPoisha },
                            outstandingPoisha = tCharges.sumOf { it.outstandingPoisha },
                            advanceBalancePoisha = advanceBalances[t.id] ?: 0L,
                            securityDepositHeldPoisha = deposits.value.filter { it.tenantId == t.id }.sumOf { it.heldBalancePoisha }
                        )
                    }
                }
        }

        val billingRepo = object : BillingRepository {
            override fun observeUtilityTypes() = MutableStateFlow(utilityTypes)
            override suspend fun addUtilityType(name: String, category: ChargeType, billingMode: UtilityBillingMode, defaultRatePoishaPerUnit: Long, unitLabel: String) = throw UnsupportedOperationException()
            override fun observeAllActiveMeters() = meters
            override fun observeMetersForUnit(unitId: String) = meters.map { it.filter { m -> m.unitId == unitId } }
            override suspend fun saveUtilityMeter(unitId: String, utilityTypeId: String, meterNumber: String, ratePoishaPerUnit: Long): UtilityMeter {
                val m = UtilityMeter(nextId("mtr"), unitId, utilityTypeId, meterNumber, ratePoishaPerUnit, true)
                meters.value = meters.value + m
                return m
            }
            override fun observeReadingsForMonth(billingMonth: String) = readings.map { it.filter { r -> r.billingMonth == billingMonth } }
            override suspend fun recordMeterReadingAndBill(meterId: String, billingMonth: String, currentReading: Long, readingDateIso: String): UtilityReading {
                val m = meters.value.first { it.id == meterId }
                val prev = readings.value.filter { it.meterId == meterId }.maxOfOrNull { it.currentReading } ?: 0L
                val consumption = currentReading - prev
                val amount = consumption * m.ratePoishaPerUnit
                val tn = tenancies.value.first { it.unitId == m.unitId && it.status == TenancyStatus.ACTIVE }
                val u = units.value.first { it.id == m.unitId }
                val chId = nextId("ch")
                val entry = AccountingEngine.createChargeEntry(nextEntryNo(), readingDateIso, chId, ChargeType.ELECTRICITY, amount, "a_ar", "a_elec", u.propertyId, u.id, tn.tenantId, "Electricity $billingMonth", 1L)
                entries.value = entries.value + entry
                charges.value = charges.value + Charge(chId, tn.id, u.propertyId, u.id, tn.tenantId, billingMonth, "UTILITY:${m.utilityTypeId}:$meterId", ChargeType.ELECTRICITY, m.utilityTypeId, "Electricity $billingMonth", amount, 0L, amount, 0L, DateUtil.dueDateForMonth(billingMonth, tn.dueDay), ChargeStatus.UNPAID, entry.entry.id, 1L)
                val r = UtilityReading(nextId("rd"), meterId, billingMonth, prev, currentReading, consumption, m.ratePoishaPerUnit, amount, readingDateIso, chId)
                readings.value = readings.value + r
                return r
            }
            override fun observeAllCharges() = charges
            override fun observeChargesForMonth(billingMonth: String) = charges.map { it.filter { c -> c.billingMonth == billingMonth } }
            override fun observeChargesForTenant(tenantId: String) = charges.map { it.filter { c -> c.tenantId == tenantId } }
            override suspend fun getOpenChargesForTenant(tenantId: String) = charges.value.filter { it.tenantId == tenantId && it.outstandingPoisha > 0L && it.status != ChargeStatus.REVERSED }
            override suspend fun getChargeById(chargeId: String) = charges.value.firstOrNull { it.id == chargeId }
            override suspend fun generateMonthlyRentCharges(billingMonth: String): Int {
                var count = 0
                for (tn in tenancies.value.filter { it.status == TenancyStatus.ACTIVE }) {
                    val exists = charges.value.any { it.tenancyId == tn.id && it.billingMonth == billingMonth && it.chargeKey == "RENT" && it.status != ChargeStatus.REVERSED }
                    if (!exists) {
                        val rent = rentTerms.value.firstOrNull { it.tenancyId == tn.id }?.monthlyRentPoisha ?: 0L
                        val u = units.value.first { it.id == tn.unitId }
                        val chId = nextId("ch")
                        val dueIso = DateUtil.dueDateForMonth(billingMonth, tn.dueDay)
                        val entry = AccountingEngine.createChargeEntry(nextEntryNo(), "$billingMonth-01", chId, ChargeType.RENT, rent, "a_ar", "a_rent", u.propertyId, u.id, tn.tenantId, "Rent $billingMonth", 1L)
                        entries.value = entries.value + entry
                        charges.value = charges.value + Charge(chId, tn.id, u.propertyId, u.id, tn.tenantId, billingMonth, "RENT", ChargeType.RENT, null, "Rent $billingMonth", rent, 0L, rent, 0L, dueIso, ChargeStatus.UNPAID, entry.entry.id, 1L)
                        count++
                    }
                }
                return count
            }
            override suspend fun createManualCharge(tenancyId: String, billingMonth: String, chargeType: ChargeType, utilityTypeId: String?, description: String, amountPoisha: Long, dueDateIso: String): Charge {
                val tn = tenancies.value.first { it.id == tenancyId }
                val u = units.value.first { it.id == tn.unitId }
                val chId = nextId("ch")
                val entry = AccountingEngine.createChargeEntry(nextEntryNo(), dueDateIso, chId, chargeType, amountPoisha, "a_ar", incomeAccountForCharge(chargeType), u.propertyId, u.id, tn.tenantId, description, 1L)
                entries.value = entries.value + entry
                val ch = Charge(chId, tn.id, u.propertyId, u.id, tn.tenantId, billingMonth, "MANUAL:${UUID.randomUUID()}", chargeType, utilityTypeId, description, amountPoisha, 0L, amountPoisha, 0L, dueDateIso, ChargeStatus.UNPAID, entry.entry.id, 1L)
                charges.value = charges.value + ch
                return ch
            }
            override suspend fun applyDiscountOrWaiver(chargeId: String, amountPoisha: Long, isWaiver: Boolean, reason: String): String {
                val ch = charges.value.first { it.id == chargeId }
                val newAdj = ch.adjustmentPoisha + amountPoisha
                val newNet = (ch.grossAmountPoisha - newAdj).coerceAtLeast(ch.paidAmountPoisha)
                val newStatus = if (newNet == ch.paidAmountPoisha) (if (isWaiver && ch.paidAmountPoisha == 0L) ChargeStatus.WAIVED else ChargeStatus.PAID) else ch.status
                charges.value = charges.value.map { if (it.id == chargeId) it.copy(adjustmentPoisha = newAdj, netAmountPoisha = newNet, status = newStatus) else it }
                val entry = AccountingEngine.createChargeDiscountOrWaiverEntry(nextEntryNo(), DateUtil.todayIso(), nextId("adj"), amountPoisha, incomeAccountForCharge(ch.chargeType), "a_ar", ch.propertyId, ch.unitId, ch.tenantId, reason, 1L)
                entries.value = entries.value + entry
                return entry.entry.id
            }
        }

        val paymentRepo = object : PaymentRepository {
            override fun observePaymentMethods() = MutableStateFlow(paymentMethods)
            override fun observeAllPayments() = payments
            override fun observePaymentsForTenant(tenantId: String) = payments.map { it.filter { p -> p.tenantId == tenantId } }
            override fun observeTenantAdvanceBalance(tenantId: String) = payments.map { advanceBalances[tenantId] ?: 0L }
            override suspend fun receivePayment(tenantId: String, tenancyId: String?, totalAmountPoisha: Long, paymentMethodCode: String, referenceNumber: String, transactionDateIso: String, notes: String, explicitAllocations: Map<String, Long>?, idempotencyKey: String): Payment {
                var remaining = totalAmountPoisha
                val allocs = mutableListOf<Pair<String, Long>>()
                val updated = charges.value.toMutableList()
                for (i in updated.indices) {
                    val ch = updated[i]
                    if (ch.tenantId == tenantId && ch.status != ChargeStatus.REVERSED && ch.outstandingPoisha > 0L && remaining > 0L) {
                        val apply = minOf(ch.outstandingPoisha, remaining)
                        remaining -= apply
                        allocs += ch.id to apply
                        val newPaid = ch.paidAmountPoisha + apply
                        val newStatus = if (newPaid >= ch.netAmountPoisha) ChargeStatus.PAID else ChargeStatus.PARTIAL
                        updated[i] = ch.copy(paidAmountPoisha = newPaid, status = newStatus)
                    }
                }
                charges.value = updated
                val allocated = totalAmountPoisha - remaining
                if (remaining > 0L) {
                    advanceBalances[tenantId] = (advanceBalances[tenantId] ?: 0L) + remaining
                }
                val payId = nextId("pay")
                paymentAllocations[payId] = allocs
                val recNo = "REC-$seq"
                val entry = AccountingEngine.createPaymentEntry(nextEntryNo(), transactionDateIso, payId, recNo, cashAccountForMethod(paymentMethodCode), "a_ar", "a_adv", totalAmountPoisha, allocated, remaining, null, null, tenantId, notes.ifBlank { recNo }, 1L)
                entries.value = entries.value + entry
                val p = Payment(payId, tenantId, tenancyId, paymentMethodCode, referenceNumber, idempotencyKey, transactionDateIso, totalAmountPoisha, allocated, remaining, recNo, notes, "POSTED", entry.entry.id, null, 1L)
                payments.value = payments.value + p
                return p
            }
            override suspend fun applyTenantAdvanceToCharge(tenantId: String, chargeId: String, amountPoisha: Long, transactionDateIso: String): String {
                val avail = advanceBalances[tenantId] ?: 0L
                if (amountPoisha > avail) throw ValidationException("Insufficient advance")
                advanceBalances[tenantId] = avail - amountPoisha
                val ch = charges.value.first { it.id == chargeId }
                val newPaid = ch.paidAmountPoisha + amountPoisha
                val newStatus = if (newPaid >= ch.netAmountPoisha) ChargeStatus.PAID else ChargeStatus.PARTIAL
                charges.value = charges.value.map { if (it.id == chargeId) it.copy(paidAmountPoisha = newPaid, status = newStatus) else it }
                val entry = AccountingEngine.createAdvanceApplicationEntry(nextEntryNo(), transactionDateIso, chargeId, "a_adv", "a_ar", amountPoisha, ch.propertyId, ch.unitId, tenantId, "Advance applied", 1L)
                entries.value = entries.value + entry
                return entry.entry.id
            }
            override suspend fun reversePayment(paymentId: String, reason: String): String {
                val p = payments.value.first { it.id == paymentId }
                val currentAdv = advanceBalances[p.tenantId] ?: 0L
                if (p.advanceAmountPoisha > currentAdv) throw ValidationException("Advance already applied")
                advanceBalances[p.tenantId] = currentAdv - p.advanceAmountPoisha
                val allocMap = paymentAllocations[paymentId].orEmpty().toMap()
                charges.value = charges.value.map { ch ->
                    val alloc = allocMap[ch.id] ?: 0L
                    if (alloc > 0L) {
                        val np = (ch.paidAmountPoisha - alloc).coerceAtLeast(0L)
                        val ns = when {
                            np == 0L -> ChargeStatus.UNPAID
                            np < ch.netAmountPoisha -> ChargeStatus.PARTIAL
                            else -> ChargeStatus.PAID
                        }
                        ch.copy(paidAmountPoisha = np, status = ns)
                    } else ch
                }
                val orig = entries.value.first { it.entry.id == p.journalEntryId }
                val rev = AccountingEngine.createReversalEntry(orig, nextEntryNo(), DateUtil.todayIso(), reason, 1L)
                entries.value = entries.value + rev
                payments.value = payments.value.map { if (it.id == paymentId) it.copy(status = "REVERSED", reversalJournalEntryId = rev.entry.id) else it }
                return rev.entry.id
            }
        }

        val depositRepo = object : DepositRepository {
            override fun observeAllDeposits() = deposits
            override fun observeAllDepositTransactions() = depositTxs
            override suspend fun receiveDeposit(tenancyId: String, amountPoisha: Long, paymentMethodCode: String, transactionDateIso: String, description: String): DepositTransaction {
                val d = deposits.value.first { it.tenancyId == tenancyId }
                val txId = nextId("dtx")
                val entry = AccountingEngine.createDepositReceiveEntry(nextEntryNo(), transactionDateIso, txId, cashAccountForMethod(paymentMethodCode), "a_dep", amountPoisha, null, null, d.tenantId, description, 1L)
                entries.value = entries.value + entry
                deposits.value = deposits.value.map { if (it.id == d.id) it.copy(heldBalancePoisha = it.heldBalancePoisha + amountPoisha) else it }
                val tx = DepositTransaction(txId, d.id, DepositTxType.RECEIVE, amountPoisha, paymentMethodCode, null, description, transactionDateIso, entry.entry.id, 1L)
                depositTxs.value = depositTxs.value + tx
                return tx
            }
            override suspend fun applyDepositToCharge(tenancyId: String, chargeId: String, amountPoisha: Long, transactionDateIso: String, description: String): DepositTransaction {
                val d = deposits.value.first { it.tenancyId == tenancyId }
                val ch = charges.value.first { it.id == chargeId }
                val txId = nextId("dtx")
                val entry = AccountingEngine.createDepositSettlementEntry(nextEntryNo(), transactionDateIso, txId, "a_dep", "a_ar", amountPoisha, ch.propertyId, ch.unitId, d.tenantId, "DEPOSIT_APPLY", description, 1L)
                entries.value = entries.value + entry
                deposits.value = deposits.value.map { if (it.id == d.id) it.copy(heldBalancePoisha = it.heldBalancePoisha - amountPoisha) else it }
                val np = ch.paidAmountPoisha + amountPoisha
                charges.value = charges.value.map { if (it.id == chargeId) it.copy(paidAmountPoisha = np, status = if (np >= ch.netAmountPoisha) ChargeStatus.PAID else ChargeStatus.PARTIAL) else it }
                val tx = DepositTransaction(txId, d.id, DepositTxType.APPLY_TO_DUE, amountPoisha, "", chargeId, description, transactionDateIso, entry.entry.id, 1L)
                depositTxs.value = depositTxs.value + tx
                return tx
            }
            override suspend fun deductDeposit(tenancyId: String, amountPoisha: Long, transactionDateIso: String, description: String): DepositTransaction {
                val d = deposits.value.first { it.tenancyId == tenancyId }
                val txId = nextId("dtx")
                val entry = AccountingEngine.createDepositSettlementEntry(nextEntryNo(), transactionDateIso, txId, "a_dep", "a_ded", amountPoisha, null, null, d.tenantId, "DEPOSIT_DEDUCT", description, 1L)
                entries.value = entries.value + entry
                deposits.value = deposits.value.map { if (it.id == d.id) it.copy(heldBalancePoisha = it.heldBalancePoisha - amountPoisha) else it }
                val tx = DepositTransaction(txId, d.id, DepositTxType.DEDUCT, amountPoisha, "", null, description, transactionDateIso, entry.entry.id, 1L)
                depositTxs.value = depositTxs.value + tx
                return tx
            }
            override suspend fun refundDeposit(tenancyId: String, amountPoisha: Long, paymentMethodCode: String, transactionDateIso: String, isFullRefund: Boolean, description: String): DepositTransaction {
                val d = deposits.value.first { it.tenancyId == tenancyId }
                val txId = nextId("dtx")
                val entry = AccountingEngine.createDepositRefundEntry(nextEntryNo(), transactionDateIso, txId, "a_dep", cashAccountForMethod(paymentMethodCode), amountPoisha, null, null, d.tenantId, description, 1L)
                entries.value = entries.value + entry
                deposits.value = deposits.value.map { if (it.id == d.id) it.copy(heldBalancePoisha = it.heldBalancePoisha - amountPoisha) else it }
                val tx = DepositTransaction(txId, d.id, if (isFullRefund) DepositTxType.FULL_REFUND else DepositTxType.PARTIAL_REFUND, amountPoisha, paymentMethodCode, null, description, transactionDateIso, entry.entry.id, 1L)
                depositTxs.value = depositTxs.value + tx
                return tx
            }
        }

        val expenseRepo = object : ExpenseRepository {
            override fun observeCategories() = MutableStateFlow(categories)
            override fun observeAllExpenses() = expenses
            override suspend fun saveDraftExpense(id: String?, propertyId: String?, unitId: String?, categoryId: String, title: String, amountPoisha: Long, paymentMethodCode: String, expenseDateIso: String, receiptAttachmentId: String?, notes: String): Expense {
                val e = Expense(id ?: nextId("exp"), propertyId, unitId, categoryId, title, amountPoisha, paymentMethodCode, expenseDateIso, receiptAttachmentId, notes, ExpenseStatus.DRAFT, null, null, 1L)
                expenses.value = expenses.value.filterNot { it.id == e.id } + e
                return e
            }
            override suspend fun postExpense(expenseId: String): Expense {
                val e = expenses.value.first { it.id == expenseId }
                val entry = AccountingEngine.createExpenseEntry(nextEntryNo(), e.expenseDateIso, e.id, "a_rep", cashAccountForMethod(e.paymentMethodCode), e.amountPoisha, e.propertyId, e.unitId, e.title, 1L)
                entries.value = entries.value + entry
                val posted = e.copy(status = ExpenseStatus.POSTED, journalEntryId = entry.entry.id)
                expenses.value = expenses.value.map { if (it.id == expenseId) posted else it }
                return posted
            }
            override suspend fun reverseExpense(expenseId: String, reason: String): String {
                val e = expenses.value.first { it.id == expenseId }
                val orig = entries.value.first { it.entry.id == e.journalEntryId }
                val rev = AccountingEngine.createReversalEntry(orig, nextEntryNo(), DateUtil.todayIso(), reason, 1L)
                entries.value = entries.value + rev
                expenses.value = expenses.value.map { if (it.id == expenseId) it.copy(status = ExpenseStatus.REVERSED, reversalJournalEntryId = rev.entry.id) else it }
                return rev.entry.id
            }
        }

        val accountingRepo = object : AccountingRepository {
            override fun observeAccounts() = MutableStateFlow(accounts)
            override fun observeJournalEntriesWithLines() = entries
            override fun observeTrialBalance(): Flow<TrialBalanceReport> =
                entries.map { list -> AccountingEngine.computeTrialBalance(accounts, list.flatMap { it.lines }) }
            override fun observeDashboardSummary(selectedPropertyId: String?, billingMonth: String, annualMode: Boolean): Flow<DashboardSummary> =
                combine(properties, units, charges, expenses) { props, allU, allC, allE ->
                    val filteredU = allU.filter { (selectedPropertyId == null || it.propertyId == selectedPropertyId) && it.status != UnitStatus.ARCHIVED }
                    val filteredC = allC.filter { (selectedPropertyId == null || it.propertyId == selectedPropertyId) && it.status != ChargeStatus.REVERSED }
                    val filteredE = allE.filter { (selectedPropertyId == null || it.propertyId == selectedPropertyId) && it.status == ExpenseStatus.POSTED }
                    val collected = filteredC.sumOf { it.paidAmountPoisha }
                    val expTotal = filteredE.sumOf { it.amountPoisha }
                    DashboardSummary(
                        totalProperties = props.count { !it.isArchived },
                        totalUnits = filteredU.size,
                        occupiedUnits = filteredU.count { it.status == UnitStatus.OCCUPIED },
                        vacantUnits = filteredU.count { it.status == UnitStatus.VACANT },
                        maintenanceUnits = filteredU.count { it.status == UnitStatus.MAINTENANCE },
                        currentMonthRentBilledPoisha = filteredC.sumOf { it.netAmountPoisha },
                        totalRentCollectionPoisha = collected,
                        outstandingReceivablesPoisha = filteredC.sumOf { it.outstandingPoisha },
                        securityDepositLiabilityPoisha = deposits.value.sumOf { it.heldBalancePoisha },
                        tenantAdvanceLiabilityPoisha = advanceBalances.values.sum(),
                        totalExpensesPoisha = expTotal,
                        netOperatingIncomePoisha = collected - expTotal,
                        chartPoints = emptyList(),
                        recentEntries = entries.value.takeLast(5)
                    )
                }
        }

        val systemRepo = object : SystemRepository {
            override fun observeReminders() = reminders
            override suspend fun refreshAutomatedReminders(todayIso: String) {
                reminders.value = listOf(
                    Reminder("rem-1", ReminderType.DUE, "Overdue Check", "Check open balances", todayIso, null, null, false, false, 1L)
                )
            }
            override suspend fun markReminderCompleted(id: String) {
                reminders.value = reminders.value.map { if (it.id == id) it.copy(isCompleted = true) else it }
            }
            override suspend fun dismissReminder(id: String) {
                reminders.value = reminders.value.map { if (it.id == id) it.copy(isDismissed = true) else it }
            }
            override fun observeAuditLogs() = auditLogs
            override fun observeBackupHistory() = backups
            override suspend fun recordBackupHistory(item: BackupHistoryItem) {
                backups.value = backups.value + item
            }
        }
    }
}
