package com.example

import com.example.core.common.DateUtil
import com.example.core.common.MoneyFormatter
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DepositAccount
import com.example.domain.model.DepositTransaction
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.JournalLine
import com.example.domain.model.NormalBalance
import com.example.domain.model.OwnerProfile
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Property
import com.example.domain.model.PropertyFinancialSummary
import com.example.domain.model.RentTerm
import com.example.domain.model.Tenancy
import com.example.domain.model.TenancyStatus
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.TrialBalanceReport
import com.example.domain.model.UnbalancedJournalException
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
import com.example.domain.repository.TenantRepository
import com.example.feature.reports.ReportType
import com.example.feature.reports.ReportsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountingAndReportsAuditJvmTest {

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
    fun `money formatter handles South Asian commas, half-up rounding, negative rejection, and Bengali digits`() {
        assertEquals("৳ 4,52,117.50", MoneyFormatter.formatBdt(45_211_750L))
        assertEquals("৳ ৪,৫২,১১৭.৫০", MoneyFormatter.formatBdt(45_211_750L, bengaliNumerals = true))
        assertEquals("-৳ 3,500", MoneyFormatter.formatBdt(-350_000L))
        assertEquals("+৳ 1,250", MoneyFormatter.formatBdt(125_000L, showSign = true))

        assertEquals(288_120L, MoneyFormatter.parseBdtToPoisha("2,881.20"))
        assertEquals(288_120L, MoneyFormatter.parseBdtToPoisha("৳ ২,৮৮১.২০"))
        assertEquals(1_029L, MoneyFormatter.parseBdtToPoisha("10.29"))
        assertEquals(106L, MoneyFormatter.parseBdtToPoisha("1.055"))
        assertNull(MoneyFormatter.parseBdtToPoisha("-500"))
        assertNull(MoneyFormatter.parseBdtToPoisha("abc"))
        assertEquals("930", MoneyFormatter.toAsciiDigits("৯৩০"))
    }

    @Test
    fun `date util clamps due days across leap and non-leap February and handles year rollovers`() {
        assertEquals("2026-02-28", DateUtil.dueDateForMonth("2026-02", 31))
        assertEquals("2024-02-29", DateUtil.dueDateForMonth("2024-02", 30))
        assertEquals("2025-12", DateUtil.previousBillingMonth("2026-01", 1))
        assertEquals("2027-01", DateUtil.previousBillingMonth("2026-12", -1))
        assertEquals(28L, DateUtil.daysBetween("2026-02-01", "2026-03-01"))
        assertTrue(DateUtil.isValidIsoDate("2026-12-31"))
        assertFalse(DateUtil.isValidIsoDate("2026-02-30"))
    }

    @Test
    fun `accounting engine enforces double entry, equation balance, deposits as liabilities, and reversals`() {
        val accounts = listOf(
            Account("a_cash", "1010", "Cash in Hand", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, isActive = true),
            Account("a_bank", "1020", "Bank Account", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, isActive = true),
            Account("a_ar", "1100", "Tenant Receivables", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, isActive = true),
            Account("a_dep", "2100", "Security Deposit Liability", AccountType.LIABILITY, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_adv", "2200", "Tenant Advance Liability", AccountType.LIABILITY, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_rent", "4010", "Rental Income", AccountType.INCOME, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_elec", "4110", "Electricity Recovery Income", AccountType.INCOME, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_ded", "4300", "Deposit Deduction Income", AccountType.INCOME, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_rep", "5010", "Repairs & Maintenance", AccountType.EXPENSE, NormalBalance.DEBIT, isSystemAccount = true, isActive = true)
        )
        val accountsById = accounts.associateBy { it.id }

        val entries = mutableListOf<JournalEntryWithLines>()

        // 1. Security deposit received 40,000 BDT (Asset +40,000, Liability +40,000 -> 0 income)
        entries += AccountingEngine.createDepositReceiveEntry(
            entryNumber = "JE-1", transactionDateIso = "2026-12-01", txId = "d1",
            cashOrBankAccountId = "a_bank", depositLiabilityAccountId = "a_dep",
            amountPoisha = 40_000_00L, propertyId = "p1", unitId = "u1", tenantId = "t1",
            description = "Deposit", createdAt = 1L
        )
        // 2. Monthly rent charge 20,000 BDT + electricity 2,881.20 BDT (280 * 10.29)
        entries += AccountingEngine.createChargeEntry(
            entryNumber = "JE-2", transactionDateIso = "2026-12-01", chargeId = "c1",
            chargeType = ChargeType.RENT, amountPoisha = 20_000_00L, receivableAccountId = "a_ar",
            incomeAccountId = "a_rent", propertyId = "p1", unitId = "u1", tenantId = "t1",
            description = "Dec Rent", createdAt = 2L
        )
        val elecPoisha = 280L * 1_029L
        assertEquals(288_120L, elecPoisha)
        entries += AccountingEngine.createChargeEntry(
            entryNumber = "JE-3", transactionDateIso = "2026-12-02", chargeId = "c2",
            chargeType = ChargeType.ELECTRICITY, amountPoisha = elecPoisha, receivableAccountId = "a_ar",
            incomeAccountId = "a_elec", propertyId = "p1", unitId = "u1", tenantId = "t1",
            description = "Dec Electricity", createdAt = 3L
        )
        // 3. Waiver 500 BDT on rent
        entries += AccountingEngine.createChargeDiscountOrWaiverEntry(
            entryNumber = "JE-4", transactionDateIso = "2026-12-03", adjustmentId = "adj1",
            amountPoisha = 500_00L, incomeAccountId = "a_rent", receivableAccountId = "a_ar",
            propertyId = "p1", unitId = "u1", tenantId = "t1", description = "Waiver", createdAt = 4L
        )
        // 4. Overpayment 25,000 BDT -> settles 19,500 + 2,881.20 = 22,381.20, remainder 2,618.80 advance
        val applied = 19_500_00L + elecPoisha
        val advance = 25_000_00L - applied
        assertEquals(261_880L, advance)
        entries += AccountingEngine.createPaymentEntry(
            entryNumber = "JE-5", transactionDateIso = "2026-12-05", paymentId = "pay1",
            receiptNumber = "REC-001", cashOrBankAccountId = "a_cash", receivableAccountId = "a_ar",
            advanceLiabilityAccountId = "a_adv", totalAmountPoisha = 25_000_00L,
            allocatedToReceivablePoisha = applied, advanceCreditPoisha = advance,
            propertyId = "p1", unitId = "u1", tenantId = "t1", description = "Rent & Elec + Adv", createdAt = 5L
        )
        // 5. Deposit deduction 3,000 BDT + Deposit refund 37,000 BDT
        entries += AccountingEngine.createDepositSettlementEntry(
            entryNumber = "JE-6", transactionDateIso = "2026-12-20", txId = "d2",
            depositLiabilityAccountId = "a_dep", targetCreditAccountId = "a_ded",
            amountPoisha = 3_000_00L, propertyId = "p1", unitId = "u1", tenantId = "t1",
            sourceType = "DEPOSIT_DEDUCT", description = "Repair deduction", createdAt = 6L
        )
        entries += AccountingEngine.createDepositRefundEntry(
            entryNumber = "JE-7", transactionDateIso = "2026-12-20", txId = "d3",
            depositLiabilityAccountId = "a_dep", cashOrBankAccountId = "a_bank",
            amountPoisha = 37_000_00L, propertyId = "p1", unitId = "u1", tenantId = "t1",
            description = "Final refund", createdAt = 7L
        )
        // 6. Operating expense 4,200 BDT posted & reversed -> net 0 expense
        val expEntry = AccountingEngine.createExpenseEntry(
            entryNumber = "JE-8", transactionDateIso = "2026-12-22", expenseId = "e1",
            expenseAccountId = "a_rep", cashOrBankAccountId = "a_cash",
            amountPoisha = 4_200_00L, propertyId = "p1", unitId = "u1",
            description = "Repairs", createdAt = 8L
        )
        entries += expEntry
        entries += AccountingEngine.createReversalEntry(
            original = expEntry, entryNumber = "JE-9", transactionDateIso = "2026-12-23",
            reason = "Void", createdAt = 9L
        )

        val allLines = entries.flatMap { it.lines }
        val tb = AccountingEngine.computeTrialBalance(accounts, allLines)
        assertTrue(tb.isBalanced)
        assertEquals(tb.totalDebitPoisha, tb.totalCreditPoisha)

        val assets = tb.rows.filter { it.account.accountType == AccountType.ASSET }.sumOf { it.netBalancePoisha }
        val liabilities = tb.rows.filter { it.account.accountType == AccountType.LIABILITY }.sumOf { it.netBalancePoisha }
        val income = tb.rows.filter { it.account.accountType == AccountType.INCOME }.sumOf { it.netBalancePoisha }
        val expenses = tb.rows.filter { it.account.accountType == AccountType.EXPENSE }.sumOf { it.netBalancePoisha }

        // Assets: Bank (40k - 37k = 3k) + Cash (25k) + AR (0) = 28,000 BDT
        assertEquals(2_800_000L, assets)
        // Liabilities: Deposit (0) + Advance (2,618.80 BDT) = 2,618.80 BDT
        assertEquals(261_880L, liabilities)
        // Income: Rent (19,500) + Elec (2,881.20) + Deposit Deduction (3,000) = 25,381.20 BDT
        assertEquals(2_538_120L, income)
        assertEquals(0L, expenses)
        assertEquals(assets - liabilities, income - expenses)
        assertEquals(income - expenses, AccountingEngine.computeNetIncomeFromLines(accountsById, allLines))
    }

    @Test(expected = UnbalancedJournalException::class)
    fun `unbalanced journal entry throws UnbalancedJournalException`() {
        AccountingEngine.buildAndValidateEntry(
            entryNumber = "JE-BAD",
            transactionDateIso = "2026-12-01",
            referenceNumber = "",
            sourceType = "TEST",
            sourceId = "1",
            description = "Bad",
            createdAt = 1L,
            lines = listOf(
                JournalLine("1", "", "a_cash", null, null, null, 100_00L, 0L, "Dr"),
                JournalLine("2", "", "a_rent", null, null, null, 0L, 99_00L, "Cr")
            )
        )
    }

    @Test(expected = ValidationException::class)
    fun `single line journal entry throws ValidationException`() {
        AccountingEngine.buildAndValidateEntry(
            entryNumber = "JE-1L",
            transactionDateIso = "2026-12-01",
            referenceNumber = "",
            sourceType = "TEST",
            sourceId = "1",
            description = "Single",
            createdAt = 1L,
            lines = listOf(
                JournalLine("1", "", "a_cash", null, null, null, 100_00L, 0L, "Dr")
            )
        )
    }

    @Test
    fun `all 15 reports reconcile archived units, general expenses, closed deposits, advances, and trial balance`() = runBlocking {
        val month = "2026-12"
        val accounts = listOf(
            Account("a_cash", "1010", "Cash in Hand", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, isActive = true),
            Account("a_ar", "1100", "Tenant Receivables", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, isActive = true),
            Account("a_dep", "2100", "Security Deposit Liability", AccountType.LIABILITY, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_adv", "2200", "Tenant Advance Liability", AccountType.LIABILITY, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_rent", "4010", "Rental Income", AccountType.INCOME, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_elec", "4110", "Electricity Recovery Income", AccountType.INCOME, NormalBalance.CREDIT, isSystemAccount = true, isActive = true),
            Account("a_rep", "5010", "Repairs & Maintenance", AccountType.EXPENSE, NormalBalance.DEBIT, isSystemAccount = true, isActive = true)
        )
        val properties = listOf(
            Property("p1", "Shapla Villa", "Dhaka", "Residential", "", null, false, 1L, 1L)
        )
        val units = listOf(
            UnitItem("u1", "p1", "2A", "2", 1200, 3, 2, 20_000_00L, UnitStatus.OCCUPIED, "", 1L, 1L),
            UnitItem("u_arch", "p1", "OLD", "1", 900, 2, 1, 15_000_00L, UnitStatus.ARCHIVED, "", 1L, 1L)
        )
        val tenants = listOf(
            Tenant("t1", "Tariqul Islam", "01712000001", "Dhaka", null, null, null, null, null, "", isArchived = false, 1L, 1L),
            Tenant("t_arch", "Former Tenant", "01712000002", "Dhaka", null, null, null, null, null, "", isArchived = true, 1L, 1L)
        )
        val tenancies = listOf(
            Tenancy("ten1", "u1", "t1", "2026-01-01", null, 40_000_00L, 5, "MONTHLY", null, "", TenancyStatus.ACTIVE, null, null, 1L, 1L),
            Tenancy("ten_ended", "u_arch", "t_arch", "2025-01-01", "2026-11-30", 30_000_00L, 5, "MONTHLY", null, "", TenancyStatus.ENDED, null, "Moved out", 1L, 1L)
        )
        val charges = listOf(
            Charge("ch1", "ten1", "p1", "u1", "t1", month, "RENT", ChargeType.RENT, null, "Dec Rent 2A", 20_000_00L, 0L, 20_000_00L, 15_000_00L, "2026-12-05", ChargeStatus.PARTIAL, "je1", 1L),
            Charge("ch2", "ten1", "p1", "u1", "t1", month, "UTILITY:u_elec", ChargeType.ELECTRICITY, "u_elec", "Dec Elec 2A", 2_000_00L, 0L, 2_000_00L, 2_000_00L, "2026-12-05", ChargeStatus.PAID, "je2", 1L),
            Charge("ch_arch", "ten_ended", "p1", "u_arch", "t_arch", "2026-11", "RENT", ChargeType.RENT, null, "Nov Final Rent", 15_000_00L, 0L, 15_000_00L, 10_000_00L, "2026-11-05", ChargeStatus.PARTIAL, "je_arch", 1L)
        )
        val payments = listOf(
            Payment("pay1", "t1", "ten1", "CASH", "R1", "k1", "$month-05", 17_000_00L, 17_000_00L, 0L, "REC-001", "", "POSTED", "je_pay1", null, 1L)
        )
        val deposits = listOf(
            DepositAccount("dep1", "ten1", "t1", 40_000_00L, 30_000_00L, 1L),
            DepositAccount("dep2", "ten_ended", "t_arch", 30_000_00L, 0L, 1L)
        )
        val cats = listOf(ExpenseCategory("ec_rep", "REPAIR", "Repairs & Maintenance", "a_rep"))
        val expenses = listOf(
            Expense("e1", "p1", "u1", "ec_rep", "Pump Fix", 3_000_00L, "CASH", "$month-10", null, "", ExpenseStatus.POSTED, "je_exp1", null, 1L),
            Expense("e2", null, null, "ec_rep", "Office Stationery", 500_00L, "CASH", "$month-12", null, "", ExpenseStatus.POSTED, "je_exp2", null, 1L)
        )

        val entries = listOf(
            AccountingEngine.createChargeEntry("JE-1", "$month-01", "ch1", ChargeType.RENT, 20_000_00L, "a_ar", "a_rent", "p1", "u1", "t1", "Rent", 1L),
            AccountingEngine.createChargeEntry("JE-2", "$month-01", "ch2", ChargeType.ELECTRICITY, 2_000_00L, "a_ar", "a_elec", "p1", "u1", "t1", "Elec", 2L),
            AccountingEngine.createChargeEntry("JE-3", "2026-11-01", "ch_arch", ChargeType.RENT, 15_000_00L, "a_ar", "a_rent", "p1", "u_arch", "t_arch", "Old Rent", 3L),
            AccountingEngine.createPaymentEntry("JE-4", "$month-05", "pay1", "REC-001", "a_cash", "a_ar", "a_adv", 17_000_00L, 17_000_00L, 0L, "p1", "u1", "t1", "Pay t1", 4L),
            AccountingEngine.createPaymentEntry("JE-5", "2026-11-06", "pay_arch", "REC-002", "a_cash", "a_ar", "a_adv", 12_500_00L, 10_000_00L, 2_500_00L, "p1", "u_arch", "t_arch", "Pay + Adv t_arch", 5L),
            AccountingEngine.createDepositReceiveEntry("JE-6", "2026-01-01", "d1", "a_cash", "a_dep", 30_000_00L, "p1", "u1", "t1", "Deposit", 6L),
            AccountingEngine.createExpenseEntry("JE-7", "$month-10", "e1", "a_rep", "a_cash", 3_000_00L, "p1", "u1", "Pump Fix", 7L),
            AccountingEngine.createExpenseEntry("JE-8", "$month-12", "e2", "a_rep", "a_cash", 500_00L, null, null, "Stationery", 8L)
        )
        val tb = AccountingEngine.computeTrialBalance(accounts, entries.flatMap { it.lines })
        assertTrue(tb.isBalanced)

        val vm = ReportsViewModel(
            portfolioRepository = FakePortfolioRepo(properties, units),
            tenantRepository = FakeTenantRepo(tenants, tenancies),
            billingRepository = FakeBillingRepo(charges),
            paymentRepository = FakePaymentRepo(payments),
            depositRepository = FakeDepositRepo(deposits),
            expenseRepository = FakeExpenseRepo(expenses, cats),
            accountingRepository = FakeAccountingRepo(accounts, entries, tb)
        )

        var guard = 0
        while (vm.uiState.first { !it.isLoading }.selectedMonth != month && guard < 36) {
            if (vm.uiState.value.selectedMonth > month) vm.previousMonth() else vm.nextMonth()
            guard++
        }

        for (reportType in ReportType.entries) {
            vm.selectReport(reportType)
            val data = vm.uiState.first { !it.isLoading && it.selectedReport == reportType }.reportData
            assertTrue("${reportType.name} should not be empty", data.rows.isNotEmpty())
        }

        // Property-wise: excludes archived unit (count == 1), includes General/Portfolio expense (500), and sums to 3,500
        vm.selectReport(ReportType.PROPERTY_WISE)
        val propReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.PROPERTY_WISE }.reportData
        assertEquals(2, propReport.rows.size)
        assertEquals("1", propReport.rows[0][1])
        assertTrue(propReport.rows[1][4].contains("500"))
        assertTrue(propReport.footerSummary.any { it.first == "Total Expenses" && it.second.contains("3,500") })

        // Unit-wise excludes ARCHIVED unit
        vm.selectReport(ReportType.UNIT_WISE)
        val unitReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.UNIT_WISE }.reportData
        assertEquals(1, unitReport.rows.size)

        // Tenant-wise includes archived tenant with open dues/advance & reconciles Total Due (10,000) & Advance (2,500)
        vm.selectReport(ReportType.TENANT_WISE)
        val tenantReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.TENANT_WISE }.reportData
        assertEquals(2, tenantReport.rows.size)
        assertTrue(tenantReport.footerSummary.any { it.first == "Total Due" && it.second.contains("10,000") })
        assertTrue(tenantReport.footerSummary.any { it.first == "Total Advance" && it.second.contains("2,500") })

        // Advance Report includes archived tenant's 2,500 BDT advance liability
        vm.selectReport(ReportType.ADVANCE)
        val advReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.ADVANCE }.reportData
        assertEquals(1, advReport.rows.size)
        assertTrue(advReport.footerSummary.any { it.first == "Total Advance Liability" && it.second.contains("2,500") })

        // Security Deposit Report: ended tenancy has 0 shortfall, active tenancy has 10,000 shortfall
        vm.selectReport(ReportType.SECURITY_DEPOSIT)
        val depReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.SECURITY_DEPOSIT }.reportData
        assertEquals(2, depReport.rows.size)
        assertTrue(depReport.rows[0][3].contains("10,000"))
        assertEquals("৳ 0", depReport.rows[1][3])
        assertTrue(depReport.footerSummary.any { it.first == "Total Active Shortfall" && it.second.contains("10,000") })

        // Outstanding sorted oldest first (2026-11-05 before 2026-12-05)
        vm.selectReport(ReportType.OUTSTANDING)
        val outReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.OUTSTANDING }.reportData
        assertEquals(2, outReport.rows.size)
        assertEquals("Former Tenant", outReport.rows[0][0])
        assertTrue(outReport.footerSummary.any { it.first == "Total Outstanding Receivables" && it.second.contains("10,000") })

        // General Ledger totals balance
        vm.selectReport(ReportType.GENERAL_LEDGER)
        val glReport = vm.uiState.first { !it.isLoading && it.selectedReport == ReportType.GENERAL_LEDGER }.reportData
        val glDr = glReport.footerSummary.first { it.first == "Total Debits" }.second
        val glCr = glReport.footerSummary.first { it.first == "Total Credits" }.second
        assertEquals(glDr, glCr)
    }

    private class FakePortfolioRepo(
        private val properties: List<Property>,
        private val units: List<UnitItem>
    ) : PortfolioRepository {
        override fun observeOwnerProfile(): Flow<OwnerProfile?> = flowOf(null)
        override suspend fun saveOwnerProfile(name: String, phone: String, email: String, businessName: String, address: String) = Unit
        override fun observeActiveProperties(): Flow<List<Property>> = flowOf(properties.filter { !it.isArchived })
        override fun observeAllProperties(): Flow<List<Property>> = flowOf(properties)
        override fun observeProperty(propertyId: String): Flow<Property?> = flowOf(properties.firstOrNull { it.id == propertyId })
        override suspend fun saveProperty(id: String?, name: String, address: String, propertyType: String, description: String, imageUri: String?) = properties.first()
        override suspend fun archiveProperty(propertyId: String, archived: Boolean) = Unit
        override fun observeUnitsForProperty(propertyId: String): Flow<List<UnitItem>> = flowOf(units.filter { it.propertyId == propertyId })
        override fun observeAllUnits(): Flow<List<UnitItem>> = flowOf(units)
        override suspend fun saveUnit(id: String?, propertyId: String, unitNumber: String, floorNumber: String, areaSqFt: Int, bedrooms: Int, bathrooms: Int, defaultRentPoisha: Long, status: UnitStatus, notes: String) = units.first()
        override suspend fun updateUnitStatus(unitId: String, status: UnitStatus) = Unit
        override fun observePropertySummaries(billingMonth: String): Flow<List<PropertyFinancialSummary>> = flowOf(emptyList())
    }

    private class FakeTenantRepo(
        private val tenants: List<Tenant>,
        private val tenancies: List<Tenancy>
    ) : TenantRepository {
        override fun observeActiveTenants(): Flow<List<Tenant>> = flowOf(tenants.filter { !it.isArchived })
        override fun observeAllTenants(): Flow<List<Tenant>> = flowOf(tenants)
        override fun observeTenant(tenantId: String): Flow<Tenant?> = flowOf(tenants.firstOrNull { it.id == tenantId })
        override suspend fun saveTenant(id: String?, fullName: String, mobileNumber: String, address: String, photoUri: String?, identityType: String?, identityNumberMasked: String?, emergencyContactName: String?, emergencyContactPhone: String?, notes: String) = tenants.first()
        override suspend fun archiveTenant(tenantId: String, archived: Boolean) = Unit
        override fun observeAllTenancies(): Flow<List<Tenancy>> = flowOf(tenancies)
        override fun observeActiveTenancies(): Flow<List<Tenancy>> = flowOf(tenancies.filter { it.status == TenancyStatus.ACTIVE })
        override fun observeTenanciesForUnit(unitId: String): Flow<List<Tenancy>> = flowOf(emptyList())
        override fun observeTenanciesForTenant(tenantId: String): Flow<List<Tenancy>> = flowOf(emptyList())
        override fun observeRentTerms(tenancyId: String): Flow<List<RentTerm>> = flowOf(emptyList())
        override suspend fun createTenancy(unitId: String, tenantId: String, startDateIso: String, endDateIso: String?, monthlyRentPoisha: Long, securityDepositRequiredPoisha: Long, dueDay: Int, agreementNumber: String?, agreementNotes: String) = tenancies.first()
        override suspend fun updateRentTerm(tenancyId: String, newMonthlyRentPoisha: Long, effectiveFromIso: String, reason: String) = throw UnsupportedOperationException()
        override suspend fun endOrTerminateTenancy(tenancyId: String, endDateIso: String, terminate: Boolean, reason: String?) = Unit
        override fun observeTenantFinancialSummary(tenantId: String): Flow<TenantFinancialSummary?> = flowOf(null)
        override fun observeAllTenantSummaries(): Flow<List<TenantFinancialSummary>> = flowOf(emptyList())
    }

    private class FakeBillingRepo(private val charges: List<Charge>) : BillingRepository {
        override fun observeUtilityTypes(): Flow<List<UtilityType>> = flowOf(emptyList())
        override suspend fun addUtilityType(name: String, category: ChargeType, billingMode: UtilityBillingMode, defaultRatePoishaPerUnit: Long, unitLabel: String) = throw UnsupportedOperationException()
        override fun observeAllActiveMeters(): Flow<List<UtilityMeter>> = flowOf(emptyList())
        override fun observeMetersForUnit(unitId: String): Flow<List<UtilityMeter>> = flowOf(emptyList())
        override suspend fun saveUtilityMeter(unitId: String, utilityTypeId: String, meterNumber: String, ratePoishaPerUnit: Long) = throw UnsupportedOperationException()
        override fun observeReadingsForMonth(billingMonth: String): Flow<List<UtilityReading>> = flowOf(emptyList())
        override suspend fun recordMeterReadingAndBill(meterId: String, billingMonth: String, currentReading: Long, readingDateIso: String) = throw UnsupportedOperationException()
        override fun observeAllCharges(): Flow<List<Charge>> = flowOf(charges)
        override fun observeChargesForMonth(billingMonth: String): Flow<List<Charge>> = flowOf(charges.filter { it.billingMonth == billingMonth })
        override fun observeChargesForTenant(tenantId: String): Flow<List<Charge>> = flowOf(charges.filter { it.tenantId == tenantId })
        override suspend fun getOpenChargesForTenant(tenantId: String): List<Charge> = charges
        override suspend fun getChargeById(chargeId: String): Charge? = charges.firstOrNull { it.id == chargeId }
        override suspend fun generateMonthlyRentCharges(billingMonth: String) = 0
        override suspend fun createManualCharge(tenancyId: String, billingMonth: String, chargeType: ChargeType, utilityTypeId: String?, description: String, amountPoisha: Long, dueDateIso: String) = charges.first()
        override suspend fun applyDiscountOrWaiver(chargeId: String, amountPoisha: Long, isWaiver: Boolean, reason: String) = ""
    }

    private class FakePaymentRepo(private val payments: List<Payment>) : PaymentRepository {
        override fun observePaymentMethods(): Flow<List<PaymentMethod>> = flowOf(emptyList())
        override fun observeAllPayments(): Flow<List<Payment>> = flowOf(payments)
        override fun observePaymentsForTenant(tenantId: String): Flow<List<Payment>> = flowOf(payments.filter { it.tenantId == tenantId })
        override fun observeTenantAdvanceBalance(tenantId: String): Flow<Long> = flowOf(0L)
        override suspend fun receivePayment(tenantId: String, tenancyId: String?, totalAmountPoisha: Long, paymentMethodCode: String, referenceNumber: String, transactionDateIso: String, notes: String, explicitAllocations: Map<String, Long>?, idempotencyKey: String) = payments.first()
        override suspend fun applyTenantAdvanceToCharge(tenantId: String, chargeId: String, amountPoisha: Long, transactionDateIso: String) = ""
        override suspend fun reversePayment(paymentId: String, reason: String) = ""
    }

    private class FakeDepositRepo(private val deposits: List<DepositAccount>) : DepositRepository {
        override fun observeAllDeposits(): Flow<List<DepositAccount>> = flowOf(deposits)
        override fun observeAllDepositTransactions(): Flow<List<DepositTransaction>> = flowOf(emptyList())
        override suspend fun receiveDeposit(tenancyId: String, amountPoisha: Long, paymentMethodCode: String, transactionDateIso: String, description: String) = throw UnsupportedOperationException()
        override suspend fun applyDepositToCharge(tenancyId: String, chargeId: String, amountPoisha: Long, transactionDateIso: String, description: String) = throw UnsupportedOperationException()
        override suspend fun deductDeposit(tenancyId: String, amountPoisha: Long, transactionDateIso: String, description: String) = throw UnsupportedOperationException()
        override suspend fun refundDeposit(tenancyId: String, amountPoisha: Long, paymentMethodCode: String, transactionDateIso: String, isFullRefund: Boolean, description: String) = throw UnsupportedOperationException()
    }

    private class FakeExpenseRepo(
        private val expenses: List<Expense>,
        private val categories: List<ExpenseCategory>
    ) : ExpenseRepository {
        override fun observeCategories(): Flow<List<ExpenseCategory>> = flowOf(categories)
        override fun observeAllExpenses(): Flow<List<Expense>> = flowOf(expenses)
        override suspend fun saveDraftExpense(id: String?, propertyId: String?, unitId: String?, categoryId: String, title: String, amountPoisha: Long, paymentMethodCode: String, expenseDateIso: String, receiptAttachmentId: String?, notes: String) = expenses.first()
        override suspend fun postExpense(expenseId: String) = expenses.first()
        override suspend fun reverseExpense(expenseId: String, reason: String) = ""
    }

    private class FakeAccountingRepo(
        private val accounts: List<Account>,
        private val entries: List<JournalEntryWithLines>,
        private val tb: TrialBalanceReport
    ) : AccountingRepository {
        override fun observeAccounts(): Flow<List<Account>> = flowOf(accounts)
        override fun observeJournalEntriesWithLines(): Flow<List<JournalEntryWithLines>> = flowOf(entries)
        override fun observeTrialBalance(): Flow<TrialBalanceReport> = flowOf(tb)
        override fun observeDashboardSummary(selectedPropertyId: String?, billingMonth: String, annualMode: Boolean): Flow<DashboardSummary> =
            flowOf(DashboardSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, emptyList(), emptyList()))
    }
}
