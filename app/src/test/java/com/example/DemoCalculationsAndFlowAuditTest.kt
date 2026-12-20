package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.core.export.ExportFormat
import com.example.di.RentLedgerContainer
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.AccountType
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.UnitStatus
import com.example.domain.model.ValidationException
import com.example.feature.reports.ReportType
import com.example.feature.reports.ReportsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DemoCalculationsAndFlowAuditTest {

    private lateinit var context: Context
    private lateinit var container: RentLedgerContainer
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        container = RentLedgerContainer(context)
        runBlocking {
            container.settingsDataStore.setDemoSeeded(false)
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            container.settingsDataStore.setDemoSeeded(false)
        }
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        Dispatchers.resetMain()
    }

    @Test
    fun `demo data mathematical reconciliation across ledger, subledgers, dashboard, and all 15 reports`() = runBlocking {
        val baseMonth = "2026-12"
        val seeded = container.demoDataSeeder.seedIfFirstLaunch(baseMonth)
        assertTrue(seeded)

        // Idempotent second call must not duplicate rows
        assertFalse(container.demoDataSeeder.seedIfFirstLaunch(baseMonth))

        val tb = container.accountingRepository.observeTrialBalance().first()
        assertTrue("Trial balance must balance Dr == Cr", tb.isBalanced)
        assertTrue(tb.totalDebitPoisha > 0L)
        assertEquals(tb.totalDebitPoisha, tb.totalCreditPoisha)

        // Accounting equation: Assets - Liabilities == Income - Expenses
        val assets = tb.rows.filter { it.account.accountType == AccountType.ASSET }.sumOf { it.netBalancePoisha }
        val liabilities = tb.rows.filter { it.account.accountType == AccountType.LIABILITY }.sumOf { it.netBalancePoisha }
        val income = tb.rows.filter { it.account.accountType == AccountType.INCOME }.sumOf { it.netBalancePoisha }
        val expenses = tb.rows.filter { it.account.accountType == AccountType.EXPENSE }.sumOf { it.netBalancePoisha }
        assertEquals(50_510_020L, assets)
        assertEquals(21_592_000L, liabilities)
        assertEquals(31_528_020L, income)
        assertEquals(2_610_000L, expenses)
        assertEquals(assets - liabilities, income - expenses)
        assertEquals(28_918_020L, assets - liabilities)

        // GL Receivables (1100) == sum of open charges
        val arRow = tb.rows.first { it.account.code == AccountingEngine.AccountCodes.TENANT_RECEIVABLES }
        val allCharges = container.billingRepository.observeAllCharges().first()
        val openReceivables = allCharges.filter { it.status != ChargeStatus.REVERSED }.sumOf { it.outstandingPoisha }
        assertEquals(5_298_270L, openReceivables)
        assertEquals(openReceivables, arRow.netBalancePoisha)

        // GL Deposit Liability (2100) == sum of DepositAccount.heldBalancePoisha
        val depRow = tb.rows.first { it.account.code == AccountingEngine.AccountCodes.SECURITY_DEPOSIT_LIABILITY }
        val heldDeposits = container.depositRepository.observeAllDeposits().first().sumOf { it.heldBalancePoisha }
        assertEquals(20_900_000L, heldDeposits)
        assertEquals(heldDeposits, depRow.netBalancePoisha)

        // GL Advance Liability (2200) == sum of tenant advances
        val advRow = tb.rows.first { it.account.code == AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY }
        val tenantAdvances = container.tenantRepository.observeAllTenantSummaries().first().sumOf { it.advanceBalancePoisha }
        assertEquals(692_000L, tenantAdvances)
        assertEquals(tenantAdvances, advRow.netBalancePoisha)

        // GL Cash/Bank/MFS == Cash In - Cash Out
        val cashCodes = setOf("1010", "1020", "1030", "1031", "1032", "1033")
        val cashBalance = tb.rows.filter { it.account.code in cashCodes }.sumOf { it.netBalancePoisha }
        assertEquals(45_211_750L, cashBalance)

        // Dashboard Summary for baseMonth (also validates tenantAdvanceLiabilityPoisha bug fix)
        val summary = container.accountingRepository.observeDashboardSummary(null, baseMonth, false).first()
        assertEquals(3, summary.totalProperties)
        assertEquals(7, summary.totalUnits)
        assertEquals(5, summary.occupiedUnits)
        assertEquals(1, summary.vacantUnits)
        assertEquals(1, summary.maintenanceUnits)
        assertEquals(11_150_000L, summary.currentMonthRentBilledPoisha)
        assertEquals(7_400_000L, summary.totalRentCollectionPoisha)
        assertEquals(7_400_000L, summary.totalCashCollectedPoisha)
        assertEquals(5_298_270L, summary.outstandingReceivablesPoisha)
        assertEquals(20_900_000L, summary.securityDepositLiabilityPoisha)
        assertEquals(692_000L, summary.tenantAdvanceLiabilityPoisha)
        assertEquals(2_270_000L, summary.totalExpensesPoisha)
        assertEquals(5_130_000L, summary.netOperatingIncomePoisha)

        // Verify all 15 Reports build cleanly (especially Cash Book fixed from 1001..1003 to 1010..1033)
        val reportsVm = ReportsViewModel(
            portfolioRepository = container.portfolioRepository,
            tenantRepository = container.tenantRepository,
            billingRepository = container.billingRepository,
            paymentRepository = container.paymentRepository,
            depositRepository = container.depositRepository,
            expenseRepository = container.expenseRepository,
            accountingRepository = container.accountingRepository,
            exportEngine = container.exportEngine
        )
        var guard = 0
        while (reportsVm.uiState.first { !it.isLoading }.selectedMonth != baseMonth && guard < 24) {
            if (reportsVm.uiState.value.selectedMonth > baseMonth) reportsVm.previousMonth() else reportsVm.nextMonth()
            guard++
        }

        for (reportType in ReportType.entries) {
            reportsVm.selectReport(reportType)
            val state = reportsVm.uiState.first { !it.isLoading && it.selectedReport == reportType }
            assertTrue("${reportType.name} should have rows", state.reportData.rows.isNotEmpty())
        }

        reportsVm.selectReport(ReportType.CASH_BOOK)
        val cashBookState = reportsVm.uiState.first { !it.isLoading && it.selectedReport == ReportType.CASH_BOOK }
        assertTrue(cashBookState.reportData.footerSummary.any { it.first == "Net Cash Balance" && it.second.contains("4,52,117.50") })

        // Verify PDF/CSV/XLSX export works on Cash Book report
        val pdfFile = container.exportEngine.export(cashBookState.reportData, ExportFormat.PDF, "audit_cash_book")
        val csvFile = container.exportEngine.export(cashBookState.reportData, ExportFormat.CSV, "audit_cash_book")
        val xlsxFile = container.exportEngine.export(cashBookState.reportData, ExportFormat.XLSX, "audit_cash_book")
        assertTrue(pdfFile.exists() && pdfFile.length() > 100L)
        assertTrue(csvFile.readText().contains("Net Cash Balance"))
        assertTrue(xlsxFile.exists() && xlsxFile.length() > 100L)
    }

    @Test
    fun `every transaction flow executes smoothly and preserves double-entry balance`() = runBlocking {
        val baseMonth = "2026-12"
        val nextMonth = DateUtil.previousBillingMonth(baseMonth, -1) // 2027-01
        container.demoDataSeeder.resetToDemoData(baseMonth)

        suspend fun assertBalanced(step: String) {
            val tb = container.accountingRepository.observeTrialBalance().first()
            assertTrue("Trial balance unbalanced after [$step]", tb.isBalanced)
            assertEquals("Debit != Credit after [$step]", tb.totalDebitPoisha, tb.totalCreditPoisha)
        }
        assertBalanced("Initial demo seed")

        // 1. Assign unassigned tenant Mehedi Hasan to vacant unit 3A
        val mehedi = container.tenantRepository.observeAllTenants().first().first { it.fullName == "Mehedi Hasan" }
        val unit3A = container.portfolioRepository.observeAllUnits().first().first { it.unitNumber == "3A" }
        val tenancy3A = container.tenantRepository.createTenancy(
            unitId = unit3A.id,
            tenantId = mehedi.id,
            startDateIso = "$nextMonth-01",
            endDateIso = null,
            monthlyRentPoisha = 25_000_00L,
            securityDepositRequiredPoisha = 50_000_00L,
            dueDay = 5,
            agreementNumber = "AGR-SV-3A",
            agreementNotes = "New lease"
        )
        assertEquals(UnitStatus.OCCUPIED, container.portfolioRepository.observeAllUnits().first().first { it.id == unit3A.id }.status)

        // 2. Security Deposit receive + refund
        container.depositRepository.receiveDeposit(tenancy3A.id, 50_000_00L, "BANK", "$nextMonth-01", "Full deposit 3A")
        assertBalanced("Receive deposit 3A")
        val kamrulTenancy = container.tenantRepository.observeActiveTenancies().first().first { ten ->
            container.portfolioRepository.observeAllUnits().first().first { it.id == ten.unitId }.unitNumber == "4A"
        }
        container.depositRepository.refundDeposit(kamrulTenancy.id, 10_000_00L, "BANK", "$nextMonth-02", false, "Partial goodwill deposit refund")
        assertBalanced("Refund partial deposit 4A")

        // 3. Monthly Rent Generation (2027-01): 6 charges with revised 24,000 for 2A & 25,000 for 3A
        val generated = container.billingRepository.generateMonthlyRentCharges(nextMonth)
        assertEquals(6, generated)
        assertBalanced("Generate 2027-01 rent")

        val nextCharges = container.billingRepository.observeChargesForMonth(nextMonth).first()
        assertEquals(24_000_00L, nextCharges.first { it.unitId == container.portfolioRepository.observeAllUnits().first().first { u -> u.unitNumber == "2A" }.id }.netAmountPoisha)
        assertEquals(25_000_00L, nextCharges.first { it.unitId == unit3A.id }.netAmountPoisha)

        // 4. Metered Utility reading & Manual Charge & Waiver
        val meter2A = container.billingRepository.observeAllActiveMeters().first().first { it.meterNumber == "DESCO-2A-101" }
        val reading = container.billingRepository.recordMeterReadingAndBill(meter2A.id, nextMonth, 930L, "$nextMonth-28")
        assertEquals(200L, reading.consumption)
        assertEquals(205_800L, reading.computedAmountPoisha)
        assertBalanced("Record meter reading 2027-01")

        val manual = container.billingRepository.createManualCharge(
            tenancyId = tenancy3A.id,
            billingMonth = nextMonth,
            chargeType = ChargeType.WATER,
            utilityTypeId = "ut_water",
            description = "WASA Water Bill",
            amountPoisha = 900_00L,
            dueDateIso = "$nextMonth-10"
        )
        container.billingRepository.applyDiscountOrWaiver(manual.id, 200_00L, true, "Initial month adjustment")
        assertEquals(700_00L, container.billingRepository.observeAllCharges().first().first { it.id == manual.id }.netAmountPoisha)
        assertBalanced("Manual charge + waiver")

        // 5. Apply deposit to due on Mehedi's WASA bill (700)
        container.depositRepository.applyDepositToCharge(tenancy3A.id, manual.id, 700_00L, "$nextMonth-06", "Apply deposit to water bill")
        assertEquals(ChargeStatus.PAID, container.billingRepository.observeAllCharges().first().first { it.id == manual.id }.status)
        assertBalanced("Apply deposit to charge")

        // 6. FIFO Multi-Charge Payment for Sabbir (clears 6,000 + 15,000 = 21,000) & reversal
        val sabbir = container.tenantRepository.observeAllTenants().first().first { it.fullName == "Sabbir Hossain" }
        val fifoPayment = container.paymentRepository.receivePayment(
            tenantId = sabbir.id,
            tenancyId = null,
            totalAmountPoisha = 21_000_00L,
            paymentMethodCode = "BKASH",
            referenceNumber = "BKH-FIFO-1",
            transactionDateIso = "$baseMonth-20",
            notes = "Clear all arrears",
            idempotencyKey = "audit-fifo-sabbir"
        )
        assertEquals(21_000_00L, fifoPayment.allocatedAmountPoisha)
        assertEquals(0L, fifoPayment.advanceAmountPoisha)
        assertBalanced("FIFO payment Sabbir")

        container.paymentRepository.reversePayment(fifoPayment.id, "Bounced check / reversal test")
        val sabbirOpenAfterRev = container.billingRepository.getOpenChargesForTenant(sabbir.id)
            .filter { it.billingMonth <= baseMonth }
            .sumOf { it.outstandingPoisha }
        assertEquals(21_000_00L, sabbirOpenAfterRev)
        assertBalanced("Reverse Sabbir payment")

        // 7. Apply Farhana's 6,920 advance to her 2027-01 rent, then verify reversal guard blocks reversing the source payment
        val farhana = container.tenantRepository.observeAllTenants().first().first { it.fullName == "Farhana Yasmin" }
        val farhanaNextRent = container.billingRepository.getOpenChargesForTenant(farhana.id).first { it.billingMonth == nextMonth }
        container.paymentRepository.applyTenantAdvanceToCharge(farhana.id, farhanaNextRent.id, 692_000L, "$nextMonth-02")
        assertEquals(0L, container.paymentRepository.observeTenantAdvanceBalance(farhana.id).first())
        assertBalanced("Apply Farhana advance")

        val farhanaAdvPayment = container.paymentRepository.observePaymentsForTenant(farhana.id).first().first { it.advanceAmountPoisha > 0L }
        var advanceGuardTriggered = false
        try {
            container.paymentRepository.reversePayment(farhanaAdvPayment.id, "Should fail because advance already applied")
        } catch (_: ValidationException) {
            advanceGuardTriggered = true
        }
        assertTrue("Reversing payment whose advance credit was already consumed must be blocked", advanceGuardTriggered)

        // 8. Draft Expense -> Edit -> Post -> Reverse
        val draftTank = container.expenseRepository.observeAllExpenses().first().first { it.status == ExpenseStatus.DRAFT }
        val edited = container.expenseRepository.saveDraftExpense(
            id = draftTank.id,
            propertyId = draftTank.propertyId,
            unitId = null,
            categoryId = draftTank.categoryId,
            title = "Overhead Tank Deep Sanitization",
            amountPoisha = 3_500_00L,
            paymentMethodCode = "CASH",
            expenseDateIso = "$baseMonth-15",
            receiptAttachmentId = null,
            notes = "Final negotiated vendor bill"
        )
        val posted = container.expenseRepository.postExpense(edited.id)
        assertEquals(ExpenseStatus.POSTED, posted.status)
        assertBalanced("Post edited draft expense")

        container.expenseRepository.reverseExpense(posted.id, "Duplicate bill entry")
        assertEquals(ExpenseStatus.REVERSED, container.expenseRepository.observeAllExpenses().first().first { it.id == posted.id }.status)
        assertBalanced("Reverse posted expense")

        // 9. Terminate 3A tenancy and confirm unit returns to VACANT
        container.tenantRepository.endOrTerminateTenancy(tenancy3A.id, "$nextMonth-15", terminate = true, reason = "Tenant relocated")
        assertEquals(UnitStatus.VACANT, container.portfolioRepository.observeAllUnits().first().first { it.id == unit3A.id }.status)
        assertBalanced("Terminate tenancy 3A")

        // 10. .rledger encrypted backup & restore on demo data
        val out = ByteArrayOutputStream()
        container.backupManager.createEncryptedBackup(out, "DemoAuditPass99", "audit.rledger")
        val backupBytes = out.toByteArray()
        container.demoDataSeeder.clearAllBusinessData()
        assertEquals(0, container.portfolioRepository.observeAllProperties().first().size)
        container.backupManager.restoreEncryptedBackup(ByteArrayInputStream(backupBytes), "DemoAuditPass99", "audit.rledger")
        assertEquals(3, container.portfolioRepository.observeAllProperties().first().size)
        assertBalanced("Encrypted backup restore")

        // 11. Reset to Demo Data & Clear All Business Data
        container.demoDataSeeder.resetToDemoData(baseMonth)
        assertEquals(3, container.portfolioRepository.observeAllProperties().first().size)
        assertBalanced("Reset to demo data")
        container.demoDataSeeder.clearAllBusinessData()
        assertEquals(0, container.portfolioRepository.observeAllProperties().first().size)
        assertEquals(0, container.accountingRepository.observeJournalEntriesWithLines().first().size)
        assertNotNull(container.accountingRepository.observeAccounts().first().firstOrNull { it.code == "1010" })
    }
}
