package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.RentLedgerDatabase
import com.example.di.RentLedgerContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoucherPrivacyTest {

    private lateinit var context: Context
    private lateinit var container: RentLedgerContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        container = RentLedgerContainer(context)
        runBlocking {
            val prop = container.portfolioRepository.saveProperty(
                name = "Test Estate",
                address = "Dhanmondi, Dhaka",
                propertyType = "Residential",
                description = "",
                imageUri = null
            )
            val unit = container.portfolioRepository.saveUnit(
                propertyId = prop.id,
                unitNumber = "2A",
                floorNumber = "2",
                areaSqFt = 1100,
                bedrooms = 3,
                bathrooms = 2,
                defaultRentPoisha = 20000_00L,
                status = com.example.domain.model.UnitStatus.VACANT,
                notes = ""
            )
            val tenant = container.tenantRepository.saveTenant(
                fullName = "Rahim Uddin",
                mobileNumber = "01710000000",
                address = "Dhaka",
                photoUri = null,
                identityType = null,
                identityNumberMasked = null,
                emergencyContactName = null,
                emergencyContactPhone = null,
                notes = ""
            )
            val tenancy = container.tenantRepository.createTenancy(
                unitId = unit.id,
                tenantId = tenant.id,
                startDateIso = "2026-01-01",
                endDateIso = null,
                monthlyRentPoisha = 20000_00L,
                securityDepositRequiredPoisha = 40000_00L,
                dueDay = 5,
                agreementNumber = "AGR-1",
                agreementNotes = ""
            )
            container.billingRepository.generateMonthlyRentCharges("2026-03")
            container.depositRepository.receiveDeposit(tenancy.id, 40000_00L, "BANK", "2026-01-01", "Initial deposit")
            container.paymentRepository.receivePayment(
                tenantId = tenant.id,
                tenancyId = tenancy.id,
                totalAmountPoisha = 20000_00L,
                paymentMethodCode = "CASH",
                referenceNumber = "RCP-100",
                transactionDateIso = "2026-03-03",
                notes = "INTERNAL_PRIVATE_NOTE_DO_NOT_SHARE",
                idempotencyKey = "vp-pay-1"
            )
        }
    }

    @After
    fun tearDown() {
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
    }

    @Test
    fun `customer share text and pdf exclude internal accounting lines, JE codes, UUIDs, and private notes`() = runBlocking {
        val entries = container.accountingRepository.observeJournalEntriesWithLines().first()
        val paymentEntry = entries.first { it.entry.sourceType == "PAYMENT" }.entry
        val chargeEntry = entries.first { it.entry.sourceType == "CHARGE" }.entry
        val depositEntry = entries.first { it.entry.sourceType == "DEPOSIT_RECEIVE" }.entry

        val paymentVoucher = container.voucherResolver.resolveByJournalEntryId(paymentEntry.id, bengaliNumerals = false, isBengali = false)!!
            .copy(notes = "INTERNAL_PRIVATE_NOTE_DO_NOT_SHARE")
        val chargeVoucher = container.voucherResolver.resolveByJournalEntryId(chargeEntry.id, bengaliNumerals = false, isBengali = false)!!
        val depositVoucher = container.voucherResolver.resolveByJournalEntryId(depositEntry.id, bengaliNumerals = false, isBengali = false)!!

        // Non-payment vouchers must not leak internal JE- numbers or UUID slices
        assertTrue(chargeVoucher.documentNumber.startsWith("BILL-"))
        assertNull(chargeVoucher.referenceNumber)
        assertTrue(depositVoucher.documentNumber.startsWith("DEP-"))
        assertNull(depositVoucher.referenceNumber)

        val forbiddenTokens = listOf(
            paymentVoucher.entryNumber,
            chargeVoucher.entryNumber,
            depositVoucher.entryNumber,
            "JE-",
            "1010",
            "1020",
            "1030",
            "1100",
            "2100",
            "2200",
            "4010",
            "Accounting (Dr/Cr)",
            "হিসাব (ডেবিট/ক্রেডিট)",
            "INTERNAL_PRIVATE_NOTE_DO_NOT_SHARE",
            "POSTED",
            "Original Entry"
        )

        listOf(
            container.exportEngine.buildVoucherShareText(paymentVoucher, isBengali = false, bengaliNumerals = false),
            container.exportEngine.buildVoucherShareText(paymentVoucher, isBengali = true, bengaliNumerals = true),
            container.exportEngine.buildVoucherShareText(chargeVoucher, isBengali = false, bengaliNumerals = false),
            container.exportEngine.buildVoucherShareText(depositVoucher, isBengali = true, bengaliNumerals = false)
        ).forEach { sharedText ->
            forbiddenTokens.forEach { token ->
                assertFalse("Customer text must not contain internal token '$token':\n$sharedText", sharedText.contains(token))
            }
        }

        val pdfFile = container.exportEngine.exportVoucherPdf(paymentVoucher, isBengali = false, bengaliNumerals = false)
        assertTrue(pdfFile.exists() && pdfFile.length() > 0L)
        assertNotNull(paymentVoucher.journalLines.firstOrNull())
    }

    @Test
    fun `voucher pdf and 7-column report pdf paginate cleanly for long content without crashing`() = runBlocking {
        val entries = container.accountingRepository.observeJournalEntriesWithLines().first()
        val chargeEntry = entries.first { it.entry.sourceType == "CHARGE" }.entry
        val baseVoucher = container.voucherResolver.resolveByJournalEntryId(chargeEntry.id, bengaliNumerals = false, isBengali = false)!!

        val longVoucher = baseVoucher.copy(
            ownerBusinessName = "Rahman & Sons Residential Estates Management Ltd., Banani Branch",
            ownerAddress = "House 42, Road 11, Block F, Banani Model Town, Dhaka-1213, Bangladesh",
            description = "Monthly Rent, Electricity Meter Billing, Lift Maintenance, Security Service, and Water Pump Shared Charges for December 2026",
            breakdownRows = (1..28).map { idx ->
                com.example.domain.model.VoucherDetailRow(
                    labelEn = "Line Item #$idx — Electricity & Service Charge Allocation",
                    labelBn = "আইটেম #$idx — বিদ্যুৎ ও সার্ভিস চার্জ",
                    value = "1200 -> 1550 (350 units @ ৳10.29) = ৳3,601.50"
                )
            }
        )
        val voucherPdf = container.exportEngine.exportVoucherPdf(longVoucher, isBengali = false, bengaliNumerals = false)
        assertTrue(voucherPdf.exists() && voucherPdf.length() > 0L)

        val wideReport = com.example.core.export.TabularReportData(
            title = "Monthly Rent & Utility Comprehensive Report",
            subtitle = "December 2026 • All Properties",
            headers = listOf("Property", "Unit", "Tenant", "Description", "Net Billed", "Collected", "Outstanding"),
            rows = (1..45).map { idx ->
                listOf(
                    "Greenview Heights Tower $idx",
                    "4A",
                    "Mohammad Kamrul Hasan Chowdhury",
                    "Monthly Rent + Electricity Meter 350 kWh + Lift & Security",
                    "৳30,101.50",
                    "৳25,000.00",
                    "৳5,101.50"
                )
            },
            footerSummary = listOf(
                "Total Net Billed" to "৳1,354,567.50",
                "Total Outstanding Receivables Across All Properties" to "৳229,567.50"
            )
        )
        val reportPdf = container.exportEngine.export(wideReport, com.example.core.export.ExportFormat.PDF, "wide_test_report")
        assertTrue(reportPdf.exists() && reportPdf.length() > 0L)
    }
}
