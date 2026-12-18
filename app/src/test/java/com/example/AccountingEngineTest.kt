package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.RentLedgerDatabase
import com.example.data.repository.AccountingRepositoryImpl
import com.example.data.repository.BillingRepositoryImpl
import com.example.data.repository.DepositRepositoryImpl
import com.example.data.repository.ExpenseRepositoryImpl
import com.example.data.repository.JournalPersistenceHelper
import com.example.data.repository.PaymentRepositoryImpl
import com.example.data.repository.PortfolioRepositoryImpl
import com.example.data.repository.TenantRepositoryImpl
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.JournalLine
import com.example.domain.model.UnbalancedJournalException
import com.example.domain.model.UnitStatus
import com.example.domain.model.ValidationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountingEngineTest {

    private lateinit var db: RentLedgerDatabase
    private lateinit var portfolioRepo: PortfolioRepositoryImpl
    private lateinit var tenantRepo: TenantRepositoryImpl
    private lateinit var billingRepo: BillingRepositoryImpl
    private lateinit var paymentRepo: PaymentRepositoryImpl
    private lateinit var depositRepo: DepositRepositoryImpl
    private lateinit var expenseRepo: ExpenseRepositoryImpl
    private lateinit var accountingRepo: AccountingRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, RentLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    RentLedgerDatabase.applyDatabaseConstraintsAndSeed(db)
                }
            })
            .build()
        val helper = JournalPersistenceHelper(db)
        portfolioRepo = PortfolioRepositoryImpl(db, helper)
        tenantRepo = TenantRepositoryImpl(db, helper)
        billingRepo = BillingRepositoryImpl(db, helper)
        paymentRepo = PaymentRepositoryImpl(db, helper)
        depositRepo = DepositRepositoryImpl(db, helper)
        expenseRepo = ExpenseRepositoryImpl(db, helper)
        accountingRepo = AccountingRepositoryImpl(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test(expected = UnbalancedJournalException::class)
    fun `unbalanced journal entry is rejected`() {
        AccountingEngine.buildAndValidateEntry(
            entryNumber = "JE-ERR",
            transactionDateIso = "2026-03-01",
            referenceNumber = "ERR",
            sourceType = "TEST",
            sourceId = "1",
            description = "Unbalanced",
            createdAt = 1L,
            lines = listOf(
                JournalLine("1", "", "acc_1010", null, null, null, debitPoisha = 100_00L, creditPoisha = 0L, memo = "Dr"),
                JournalLine("2", "", "acc_4010", null, null, null, debitPoisha = 0L, creditPoisha = 90_00L, memo = "Cr")
            )
        )
    }

    @Test(expected = ValidationException::class)
    fun `single line journal entry is rejected`() {
        AccountingEngine.buildAndValidateEntry(
            entryNumber = "JE-1L",
            transactionDateIso = "2026-03-01",
            referenceNumber = "ERR",
            sourceType = "TEST",
            sourceId = "1",
            description = "Single line",
            createdAt = 1L,
            lines = listOf(
                JournalLine("1", "", "acc_1010", null, null, null, debitPoisha = 100_00L, creditPoisha = 0L, memo = "Dr")
            )
        )
    }

    @Test
    fun `monthly rent generation, duplicate prevention, partial and advance payments, and advance adjustment`() = runTest {
        val prop = portfolioRepo.saveProperty(name = "Shapla Villa", address = "Dhanmondi", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "3A", floorNumber = "3", areaSqFt = 1200, bedrooms = 3, bathrooms = 2, defaultRentPoisha = 20000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Karim Mia", mobileNumber = "01711000000", address = "Dhaka", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 20000_00L, 40000_00L, 5, "AG-01", "")

        // 1. Monthly rent generation & 2. Duplicate prevention
        val created1 = billingRepo.generateMonthlyRentCharges("2026-03")
        val created2 = billingRepo.generateMonthlyRentCharges("2026-03")
        assertEquals(1, created1)
        assertEquals(0, created2)

        val marchCharges = billingRepo.observeChargesForMonth("2026-03").first()
        assertEquals(1, marchCharges.size)
        val rentCharge = marchCharges.first()
        assertEquals(20000_00L, rentCharge.netAmountPoisha)
        assertEquals(ChargeStatus.UNPAID, rentCharge.status)

        // 3. Partial payment
        val p1 = paymentRepo.receivePayment(
            tenantId = tenant.id,
            tenancyId = null,
            totalAmountPoisha = 12000_00L,
            paymentMethodCode = "CASH",
            referenceNumber = "CASH-1",
            transactionDateIso = "2026-03-04",
            notes = "Part 1",
            idempotencyKey = "idem-1"
        )
        assertEquals(12000_00L, p1.allocatedAmountPoisha)
        assertEquals(0L, p1.advanceAmountPoisha)

        val afterPart1 = billingRepo.observeChargesForMonth("2026-03").first().first()
        assertEquals(ChargeStatus.PARTIAL, afterPart1.status)
        assertEquals(8000_00L, afterPart1.outstandingPoisha)

        // 4. Overpayment creating Tenant Advance Liability
        val p2 = paymentRepo.receivePayment(
            tenantId = tenant.id,
            tenancyId = null,
            totalAmountPoisha = 15000_00L,
            paymentMethodCode = "BKASH",
            referenceNumber = "TRX-99",
            transactionDateIso = "2026-03-06",
            notes = "Settled + Advance",
            idempotencyKey = "idem-2"
        )
        assertEquals(8000_00L, p2.allocatedAmountPoisha)
        assertEquals(7000_00L, p2.advanceAmountPoisha)
        assertEquals(7000_00L, paymentRepo.observeTenantAdvanceBalance(tenant.id).first())

        // 5. Generate April rent and apply tenant advance
        assertEquals(1, billingRepo.generateMonthlyRentCharges("2026-04"))
        val aprilCharge = billingRepo.observeChargesForMonth("2026-04").first().first()
        paymentRepo.applyTenantAdvanceToCharge(tenant.id, aprilCharge.id, 7000_00L, "2026-04-02")

        assertEquals(0L, paymentRepo.observeTenantAdvanceBalance(tenant.id).first())
        val updatedApril = billingRepo.observeChargesForMonth("2026-04").first().first()
        assertEquals(ChargeStatus.PARTIAL, updatedApril.status)
        assertEquals(13000_00L, updatedApril.outstandingPoisha)

        // 6. Trial balance check
        val tb = accountingRepo.observeTrialBalance().first()
        assertTrue("Trial balance must always be balanced", tb.isBalanced)
        assertTrue(tb.totalDebitPoisha > 0L)
    }

    @Test
    fun `utility billing, multiple charge allocation, and discount waiver`() = runTest {
        val prop = portfolioRepo.saveProperty(name = "Green Heights", address = "Banani", propertyType = "Apartment", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "5B", floorNumber = "5", areaSqFt = 1400, bedrooms = 3, bathrooms = 2, defaultRentPoisha = 25000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Nadia Rahman", mobileNumber = "01811000000", address = "Dhaka", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        val tenancy = tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 25000_00L, 50000_00L, 5, null, "")

        // Metered electricity billing: 100 units * 10.00 BDT = 1000 BDT
        val meter = billingRepo.saveUtilityMeter(unit.id, "ut_elec", "M-101", 10_00L)
        val reading = billingRepo.recordMeterReadingAndBill(meter.id, "2026-03", 100L, "2026-03-28")
        assertEquals(100L, reading.consumption)
        assertEquals(1000_00L, reading.computedAmountPoisha)

        // Manual gas charge + discount
        val gas = billingRepo.createManualCharge(tenancy.id, "2026-03", ChargeType.GAS, "ut_gas", "March Gas", 1080_00L, "2026-03-30")
        billingRepo.applyDiscountOrWaiver(gas.id, 80_00L, isWaiver = false, reason = "Rounding discount")

        // Multi-charge payment covering both utility bills (1000 + 1000 = 2000 BDT)
        val pay = paymentRepo.receivePayment(
            tenantId = tenant.id,
            tenancyId = tenancy.id,
            totalAmountPoisha = 2000_00L,
            paymentMethodCode = "BANK",
            referenceNumber = "NEFT-1",
            transactionDateIso = "2026-03-31",
            notes = "Utilities",
            idempotencyKey = "util-pay-1"
        )
        assertEquals(2000_00L, pay.allocatedAmountPoisha)
        assertEquals(0L, pay.advanceAmountPoisha)

        val summary = tenantRepo.observeTenantFinancialSummary(tenant.id).first()!!
        assertEquals(0L, summary.outstandingPoisha)

        val tb = accountingRepo.observeTrialBalance().first()
        assertTrue(tb.isBalanced)
    }

    @Test
    fun `security deposit receipt, deduction, charge settlement, and refund are liability not income`() = runTest {
        val prop = portfolioRepo.saveProperty(name = "Lake View", address = "Gulshan", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "2A", floorNumber = "2", areaSqFt = 1100, bedrooms = 2, bathrooms = 2, defaultRentPoisha = 18000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Tariq Hasan", mobileNumber = "01911000000", address = "Dhaka", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        val tenancy = tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 18000_00L, 36000_00L, 5, null, "")

        // Receive 36,000 BDT security deposit
        depositRepo.receiveDeposit(tenancy.id, 36000_00L, "BANK", "2026-01-01", "Initial security deposit")

        // Verify Security Deposit is NOT counted as income
        val dash = accountingRepo.observeDashboardSummary(null, "2026-01", false).first()
        assertEquals(36000_00L, dash.securityDepositLiabilityPoisha)
        assertEquals(0L, dash.totalRentCollectionPoisha)
        assertEquals(0L, dash.netOperatingIncomePoisha)

        // Generate 10,000 manual damage/repair charge & apply deposit
        billingRepo.generateMonthlyRentCharges("2026-02")
        val febRent = billingRepo.observeChargesForMonth("2026-02").first().first()
        depositRepo.applyDepositToCharge(tenancy.id, febRent.id, 18000_00L, "2026-02-28", "Adjusted Feb rent from deposit")

        // Deduct 3,000 BDT for painting
        depositRepo.deductDeposit(tenancy.id, 3000_00L, "2026-02-28", "Wall repainting deduction")

        // Refund remaining 15,000 BDT
        depositRepo.refundDeposit(tenancy.id, 15000_00L, "CASH", "2026-02-28", isFullRefund = true, description = "Final refund")

        val deposits = depositRepo.observeAllDeposits().first()
        assertEquals(0L, deposits.first().heldBalancePoisha)
        assertTrue(accountingRepo.observeTrialBalance().first().isBalanced)
    }

    @Test
    fun `expense posting, payment reversal, expense reversal, historical rent change, and tenancy termination`() = runTest {
        val prop = portfolioRepo.saveProperty(name = "Padma Tower", address = "Uttara", propertyType = "Apartment", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "7C", floorNumber = "7", areaSqFt = 1500, bedrooms = 3, bathrooms = 2, defaultRentPoisha = 22000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Farhana Islam", mobileNumber = "01611000000", address = "Dhaka", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        val tenancy = tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 22000_00L, 44000_00L, 5, null, "")

        // Post January rent under 22,000
        billingRepo.generateMonthlyRentCharges("2026-01")

        // Historical rent change: revise to 25,000 effective 2026-02-01
        tenantRepo.updateRentTerm(tenancy.id, 25000_00L, "2026-02-01", "Annual increment")
        billingRepo.generateMonthlyRentCharges("2026-02")

        val janCharge = billingRepo.observeChargesForMonth("2026-01").first().first()
        val febCharge = billingRepo.observeChargesForMonth("2026-02").first().first()
        // Historical January charge MUST remain 22,000 while February is 25,000
        assertEquals(22000_00L, janCharge.netAmountPoisha)
        assertEquals(25000_00L, febCharge.netAmountPoisha)

        // Pay & reverse payment
        val payment = paymentRepo.receivePayment(tenant.id, tenancy.id, 22000_00L, "CASH", "R1", "2026-01-05", "", idempotencyKey = "rev-pay")
        paymentRepo.reversePayment(payment.id, "Cheque bounced")
        val afterRevJan = billingRepo.observeChargesForMonth("2026-01").first().first()
        assertEquals(22000_00L, afterRevJan.outstandingPoisha)
        assertEquals(ChargeStatus.UNPAID, afterRevJan.status)

        // Draft -> Post -> Reverse expense
        val exp = expenseRepo.saveDraftExpense(null, prop.id, unit.id, "ec_repair", "Plumbing fix", 3500_00L, "CASH", "2026-02-10", null, "Pipe replacement")
        assertEquals(ExpenseStatus.DRAFT, exp.status)
        val postedExp = expenseRepo.postExpense(exp.id)
        assertEquals(ExpenseStatus.POSTED, postedExp.status)
        expenseRepo.reverseExpense(postedExp.id, "Duplicate bill")
        val expenses = expenseRepo.observeAllExpenses().first()
        assertEquals(ExpenseStatus.REVERSED, expenses.first().status)

        // Terminate tenancy -> unit becomes VACANT, historical charges stay intact
        tenantRepo.endOrTerminateTenancy(tenancy.id, "2026-02-28", terminate = true, reason = "Tenant relocated")
        val refreshedUnit = portfolioRepo.observeAllUnits().first().first { it.id == unit.id }
        assertEquals(UnitStatus.VACANT, refreshedUnit.status)
        assertFalse(billingRepo.observeChargesForTenant(tenant.id).first().isEmpty())

        assertTrue(accountingRepo.observeTrialBalance().first().isBalanced)
    }
}
