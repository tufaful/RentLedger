package com.example.data.demo

import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.core.datastore.SettingsDataStore
import com.example.domain.model.ChargeType
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.UnitStatus
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.DepositRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.SystemRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Seeds a realistic, 100% double-entry reconciled Bangladesh residential landlord
 * demo portfolio through the production repositories so every ledger balance,
 * receipt, deposit liability, utility reading, and report is mathematically authentic.
 */
class DemoDataSeeder(
    private val databaseProvider: () -> RentLedgerDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val portfolioRepository: PortfolioRepository,
    private val tenantRepository: TenantRepository,
    private val billingRepository: BillingRepository,
    private val paymentRepository: PaymentRepository,
    private val depositRepository: DepositRepository,
    private val expenseRepository: ExpenseRepository,
    private val accountingRepository: AccountingRepository,
    private val systemRepository: SystemRepository
) {
    private val mutex = Mutex()

    suspend fun seedIfFirstLaunch(baseMonth: String = DateUtil.currentYearMonth()): Boolean = mutex.withLock {
        val settings = settingsDataStore.settingsFlow.first()
        if (settings.demoSeeded) return@withLock false

        val hasData = portfolioRepository.observeAllProperties().first().isNotEmpty() ||
            tenantRepository.observeAllTenants().first().isNotEmpty() ||
            accountingRepository.observeJournalEntriesWithLines().first().isNotEmpty()

        if (hasData) {
            settingsDataStore.setDemoSeeded(true)
            return@withLock false
        }

        populateDemoPortfolio(baseMonth)
        settingsDataStore.setDemoSeeded(true)
        true
    }

    suspend fun resetToDemoData(baseMonth: String = DateUtil.currentYearMonth()) = mutex.withLock {
        clearDatabaseTables()
        populateDemoPortfolio(baseMonth)
        settingsDataStore.setDemoSeeded(true)
    }

    suspend fun clearAllBusinessData() = mutex.withLock {
        clearDatabaseTables()
        settingsDataStore.setDemoSeeded(true)
    }

    private suspend fun clearDatabaseTables() = withContext(Dispatchers.IO) {
        val db = databaseProvider()
        db.runInTransaction {
            db.clearAllTables()
            RentLedgerDatabase.applyDatabaseConstraintsAndSeed(db.openHelper.writableDatabase)
        }
    }

    private suspend fun populateDemoPortfolio(baseMonth: String) {
        val prevMonth1 = DateUtil.previousBillingMonth(baseMonth, 1)
        val prevMonth2 = DateUtil.previousBillingMonth(baseMonth, 2)
        val todayIso = DateUtil.todayIso()
        val maxDayInBaseMonth = if (todayIso.startsWith(baseMonth)) {
            todayIso.takeLast(2).toIntOrNull()?.coerceIn(1, 28) ?: 14
        } else 28
        fun baseDayIso(day: Int): String = "%s-%02d".format(java.util.Locale.US, baseMonth, minOf(day, maxDayInBaseMonth))

        // 1. Owner Profile
        portfolioRepository.saveOwnerProfile(
            name = "Mahmudul Hasan",
            phone = "+880 1711-223344",
            email = "mahmudul@hasanestates.bd",
            businessName = "Hasan Residential Estates",
            address = "House 18, Road 7, Dhanmondi, Dhaka 1205"
        )

        // 2. Properties (3) & Units (7: 5 Occupied, 1 Vacant, 1 Maintenance)
        val shaplaVilla = portfolioRepository.saveProperty(
            name = "Shapla Villa",
            address = "House 14, Road 6, Dhanmondi, Dhaka",
            propertyType = "Residential",
            description = "5-story family residential building near Dhanmondi Lake",
            imageUri = null
        )
        val unit2A = portfolioRepository.saveUnit(
            propertyId = shaplaVilla.id,
            unitNumber = "2A",
            floorNumber = "2",
            areaSqFt = 1350,
            bedrooms = 3,
            bathrooms = 2,
            defaultRentPoisha = 24_000_00L,
            status = UnitStatus.VACANT,
            notes = "South-facing flat with dedicated parking"
        )
        val unit2B = portfolioRepository.saveUnit(
            propertyId = shaplaVilla.id,
            unitNumber = "2B",
            floorNumber = "2",
            areaSqFt = 1100,
            bedrooms = 2,
            bathrooms = 2,
            defaultRentPoisha = 18_500_00L,
            status = UnitStatus.VACANT,
            notes = "Corner apartment with balcony"
        )
        portfolioRepository.saveUnit(
            propertyId = shaplaVilla.id,
            unitNumber = "3A",
            floorNumber = "3",
            areaSqFt = 1350,
            bedrooms = 3,
            bathrooms = 2,
            defaultRentPoisha = 25_000_00L,
            status = UnitStatus.VACANT,
            notes = "Freshly painted, ready for move-in"
        )

        val bananiHeights = portfolioRepository.saveProperty(
            name = "Banani Heights",
            address = "Plot 42, Block F, Banani, Dhaka",
            propertyType = "Apartment",
            description = "Modern elevator-equipped apartment block with generator backup",
            imageUri = null
        )
        val unit4A = portfolioRepository.saveUnit(
            propertyId = bananiHeights.id,
            unitNumber = "4A",
            floorNumber = "4",
            areaSqFt = 1600,
            bedrooms = 3,
            bathrooms = 3,
            defaultRentPoisha = 32_000_00L,
            status = UnitStatus.VACANT,
            notes = "Executive residence with full generator load"
        )
        val unit4B = portfolioRepository.saveUnit(
            propertyId = bananiHeights.id,
            unitNumber = "4B",
            floorNumber = "4",
            areaSqFt = 1200,
            bedrooms = 2,
            bathrooms = 2,
            defaultRentPoisha = 22_000_00L,
            status = UnitStatus.VACANT,
            notes = "North-east unit"
        )
        portfolioRepository.saveUnit(
            propertyId = bananiHeights.id,
            unitNumber = "1B",
            floorNumber = "1",
            areaSqFt = 950,
            bedrooms = 2,
            bathrooms = 1,
            defaultRentPoisha = 15_000_00L,
            status = UnitStatus.MAINTENANCE,
            notes = "Electrical panel rewiring in progress"
        )

        val uttaraLakeview = portfolioRepository.saveProperty(
            name = "Uttara Lakeview",
            address = "Sector 11, Road 4, Uttara, Dhaka",
            propertyType = "Residential",
            description = "Quiet lakeside duplex residence",
            imageUri = null
        )
        val unitG1 = portfolioRepository.saveUnit(
            propertyId = uttaraLakeview.id,
            unitNumber = "G1",
            floorNumber = "Ground",
            areaSqFt = 1050,
            bedrooms = 2,
            bathrooms = 2,
            defaultRentPoisha = 16_000_00L,
            status = UnitStatus.VACANT,
            notes = "Ground floor garden access"
        )

        // 3. Tenants (6 total: 5 active, 1 unassigned ready to assign to Unit 3A)
        val tariqul = tenantRepository.saveTenant(
            fullName = "Tariqul Islam",
            mobileNumber = "01712-345678",
            address = "Kandirpar, Cumilla",
            photoUri = null,
            identityType = "NID",
            identityNumberMasked = "****4821",
            emergencyContactName = "Shafiqul Islam",
            emergencyContactPhone = "01712-009988",
            notes = "Senior bank executive"
        )
        val nusrat = tenantRepository.saveTenant(
            fullName = "Nusrat Jahan",
            mobileNumber = "01819-876543",
            address = "Agrabad, Chattogram",
            photoUri = null,
            identityType = "NID",
            identityNumberMasked = "****9104",
            emergencyContactName = "Tahmina Begum",
            emergencyContactPhone = "01811-220011",
            notes = "University lecturer"
        )
        val kamrul = tenantRepository.saveTenant(
            fullName = "Kamrul Hasan Chowdhury",
            mobileNumber = "01911-556677",
            address = "Zindabazar, Sylhet",
            photoUri = null,
            identityType = "Passport",
            identityNumberMasked = "****3302",
            emergencyContactName = "Faruk Chowdhury",
            emergencyContactPhone = "01911-112200",
            notes = "IT consultancy director"
        )
        val farhana = tenantRepository.saveTenant(
            fullName = "Farhana Yasmin",
            mobileNumber = "01675-443322",
            address = "Rajshahi Sadar",
            photoUri = null,
            identityType = "NID",
            identityNumberMasked = "****7740",
            emergencyContactName = "Nasir Uddin",
            emergencyContactPhone = "01675-990011",
            notes = "Prefers bKash or Bank transfer"
        )
        val sabbir = tenantRepository.saveTenant(
            fullName = "Sabbir Hossain",
            mobileNumber = "01552-998877",
            address = "Sonadanga, Khulna",
            photoUri = null,
            identityType = "NID",
            identityNumberMasked = "****6190",
            emergencyContactName = "Rashed Hossain",
            emergencyContactPhone = "01552-445566",
            notes = "Pharmacist"
        )
        tenantRepository.saveTenant(
            fullName = "Mehedi Hasan",
            mobileNumber = "01788-112233",
            address = "Bogura Sadar",
            photoUri = null,
            identityType = "NID",
            identityNumberMasked = "****1542",
            emergencyContactName = null,
            emergencyContactPhone = null,
            notes = "Prospective tenant interested in Shapla Villa 3A"
        )

        // 4. Tenancies & Rent Terms
        // Unit 2A starts at 22,000 in prevMonth2 and has an effective-dated revision to 24,000 in baseMonth
        val tenancy2A = tenantRepository.createTenancy(
            unitId = unit2A.id,
            tenantId = tariqul.id,
            startDateIso = "$prevMonth2-01",
            endDateIso = null,
            monthlyRentPoisha = 22_000_00L,
            securityDepositRequiredPoisha = 48_000_00L,
            dueDay = 5,
            agreementNumber = "AGR-SV-2A",
            agreementNotes = "2-year renewable family lease"
        )
        tenantRepository.updateRentTerm(
            tenancyId = tenancy2A.id,
            newMonthlyRentPoisha = 24_000_00L,
            effectiveFromIso = "$baseMonth-01",
            reason = "Scheduled annual rent revision"
        )

        val tenancy2B = tenantRepository.createTenancy(
            unitId = unit2B.id,
            tenantId = nusrat.id,
            startDateIso = "$prevMonth2-01",
            endDateIso = null,
            monthlyRentPoisha = 18_500_00L,
            securityDepositRequiredPoisha = 37_000_00L,
            dueDay = 5,
            agreementNumber = "AGR-SV-2B",
            agreementNotes = "Includes shared rooftop access"
        )

        val tenancy4A = tenantRepository.createTenancy(
            unitId = unit4A.id,
            tenantId = kamrul.id,
            startDateIso = "$prevMonth2-01",
            endDateIso = null,
            monthlyRentPoisha = 32_000_00L,
            securityDepositRequiredPoisha = 64_000_00L,
            dueDay = 7,
            agreementNumber = "AGR-BH-4A",
            agreementNotes = "Corporate executive lease"
        )

        val tenancy4B = tenantRepository.createTenancy(
            unitId = unit4B.id,
            tenantId = farhana.id,
            startDateIso = "$prevMonth1-01",
            endDateIso = null,
            monthlyRentPoisha = 22_000_00L,
            securityDepositRequiredPoisha = 44_000_00L,
            dueDay = 5,
            agreementNumber = "AGR-BH-4B",
            agreementNotes = "Standard residential agreement"
        )

        val tenancyG1 = tenantRepository.createTenancy(
            unitId = unitG1.id,
            tenantId = sabbir.id,
            startDateIso = "$prevMonth1-01",
            endDateIso = null,
            monthlyRentPoisha = 16_000_00L,
            securityDepositRequiredPoisha = 32_000_00L,
            dueDay = 10,
            agreementNumber = "AGR-UL-G1",
            agreementNotes = "12-month standard lease"
        )

        // 5. Security Deposits (all tracked as Liability)
        depositRepository.receiveDeposit(tenancy2A.id, 48_000_00L, "BANK", "$prevMonth2-01", "Initial deposit via City Bank")
        depositRepository.receiveDeposit(tenancy2B.id, 37_000_00L, "BANK", "$prevMonth2-01", "Initial deposit via BRAC Bank")
        depositRepository.receiveDeposit(tenancy4A.id, 64_000_00L, "BANK", "$prevMonth2-01", "Initial deposit via Eastern Bank")
        depositRepository.deductDeposit(tenancy4A.id, 4_000_00L, "$prevMonth1-20", "Balcony tempered glass panel replacement")
        depositRepository.receiveDeposit(tenancy4B.id, 44_000_00L, "BKASH", "$prevMonth1-01", "Security deposit via bKash")
        depositRepository.receiveDeposit(tenancyG1.id, 20_000_00L, "CASH", "$prevMonth1-01", "Partial initial security deposit")

        // 6. Utility Meters (Electricity @ ৳ 10.29/kWh = 1029 poisha/kWh)
        val meter2A = billingRepository.saveUtilityMeter(
            unitId = unit2A.id,
            utilityTypeId = "ut_elec",
            meterNumber = "DESCO-2A-101",
            ratePoishaPerUnit = 1029L
        )
        val meter4A = billingRepository.saveUtilityMeter(
            unitId = unit4A.id,
            utilityTypeId = "ut_elec",
            meterNumber = "DESCO-4A-204",
            ratePoishaPerUnit = 1029L
        )

        // 7. prevMonth2 Billing & Settlement
        billingRepository.generateMonthlyRentCharges(prevMonth2)
        billingRepository.recordMeterReadingAndBill(meter2A.id, prevMonth2, 200L, "$prevMonth2-28") // 200 * 10.29 = 2,058
        paymentRepository.receivePayment(
            tenantId = tariqul.id,
            tenancyId = tenancy2A.id,
            totalAmountPoisha = 24_058_00L, // 22,000 + 2,058
            paymentMethodCode = "BANK",
            referenceNumber = "CBL-10291",
            transactionDateIso = "$prevMonth2-05",
            notes = "Rent & electricity settled",
            idempotencyKey = "demo-p2-2a"
        )
        paymentRepository.receivePayment(
            tenantId = nusrat.id,
            tenancyId = tenancy2B.id,
            totalAmountPoisha = 18_500_00L,
            paymentMethodCode = "BKASH",
            referenceNumber = "BKH-88412",
            transactionDateIso = "$prevMonth2-04",
            notes = "bKash rent transfer",
            idempotencyKey = "demo-p2-2b"
        )
        paymentRepository.receivePayment(
            tenantId = kamrul.id,
            tenancyId = tenancy4A.id,
            totalAmountPoisha = 32_000_00L,
            paymentMethodCode = "BANK",
            referenceNumber = "EBL-44901",
            transactionDateIso = "$prevMonth2-07",
            notes = "Monthly rent transfer",
            idempotencyKey = "demo-p2-4a"
        )

        // 8. prevMonth1 Billing & Settlement (includes Partial + Overpayment Advance)
        billingRepository.generateMonthlyRentCharges(prevMonth1)
        billingRepository.recordMeterReadingAndBill(meter2A.id, prevMonth1, 450L, "$prevMonth1-28") // 250 * 10.29 = 2,572.50
        billingRepository.recordMeterReadingAndBill(meter4A.id, prevMonth1, 300L, "$prevMonth1-28") // 300 * 10.29 = 3,087.00

        paymentRepository.receivePayment(
            tenantId = tariqul.id,
            tenancyId = tenancy2A.id,
            totalAmountPoisha = 24_572_50L, // 22,000 + 2,572.50
            paymentMethodCode = "BANK",
            referenceNumber = "CBL-10982",
            transactionDateIso = "$prevMonth1-06",
            notes = "Rent + metered electricity",
            idempotencyKey = "demo-p1-2a"
        )
        // Nusrat pays 25,000 against 18,500 rent -> 6,500 held as Advance Liability
        paymentRepository.receivePayment(
            tenantId = nusrat.id,
            tenancyId = tenancy2B.id,
            totalAmountPoisha = 25_000_00L,
            paymentMethodCode = "BKASH",
            referenceNumber = "BKH-90123",
            transactionDateIso = "$prevMonth1-05",
            notes = "Paid extra 6,500 towards next month",
            idempotencyKey = "demo-p1-2b"
        )
        paymentRepository.receivePayment(
            tenantId = kamrul.id,
            tenancyId = tenancy4A.id,
            totalAmountPoisha = 35_087_00L, // 32,000 + 3,087
            paymentMethodCode = "BANK",
            referenceNumber = "EBL-55210",
            transactionDateIso = "$prevMonth1-08",
            notes = "Rent & electricity",
            idempotencyKey = "demo-p1-4a"
        )
        paymentRepository.receivePayment(
            tenantId = farhana.id,
            tenancyId = tenancy4B.id,
            totalAmountPoisha = 22_000_00L,
            paymentMethodCode = "NAGAD",
            referenceNumber = "NGD-33108",
            transactionDateIso = "$prevMonth1-05",
            notes = "Nagad rent payment",
            idempotencyKey = "demo-p1-4b"
        )
        // Sabbir makes a partial payment of 10,000 against 16,000 -> 6,000 remains overdue
        paymentRepository.receivePayment(
            tenantId = sabbir.id,
            tenancyId = tenancyG1.id,
            totalAmountPoisha = 10_000_00L,
            paymentMethodCode = "CASH",
            referenceNumber = "CSH-104",
            transactionDateIso = "$prevMonth1-12",
            notes = "Partial rent payment; balance next month",
            idempotencyKey = "demo-p1-g1"
        )

        // 9. Current Month Billing, Metered Electricity, Service Charges, Discount & Advance Application
        billingRepository.generateMonthlyRentCharges(baseMonth)
        billingRepository.recordMeterReadingAndBill(meter2A.id, baseMonth, 730L, baseDayIso(14)) // 280 * 10.29 = 2,881.20
        billingRepository.recordMeterReadingAndBill(meter4A.id, baseMonth, 650L, baseDayIso(14)) // 350 * 10.29 = 3,601.50

        billingRepository.createManualCharge(
            tenancyId = tenancy2B.id,
            billingMonth = baseMonth,
            chargeType = ChargeType.SERVICE_CHARGE,
            utilityTypeId = "ut_service",
            description = "Service & Lift Charge • ${DateUtil.formatMonthYear(baseMonth, true)}",
            amountPoisha = 1_500_00L,
            dueDateIso = DateUtil.dueDateForMonth(baseMonth, 5)
        )
        billingRepository.createManualCharge(
            tenancyId = tenancy4B.id,
            billingMonth = baseMonth,
            chargeType = ChargeType.GAS,
            utilityTypeId = "ut_gas",
            description = "Titas Gas Line Bill • ${DateUtil.formatMonthYear(baseMonth, true)}",
            amountPoisha = 1_080_00L,
            dueDateIso = DateUtil.dueDateForMonth(baseMonth, 5)
        )

        // Apply ৳ 1,000 goodwill discount to Sabbir's current month rent (16,000 -> 15,000 net)
        val sabbirCurrentRent = billingRepository.getOpenChargesForTenant(sabbir.id)
            .firstOrNull { it.billingMonth == baseMonth && it.chargeType == ChargeType.RENT }
        if (sabbirCurrentRent != null) {
            billingRepository.applyDiscountOrWaiver(
                chargeId = sabbirCurrentRent.id,
                amountPoisha = 1_000_00L,
                isWaiver = false,
                reason = "Water pump outage goodwill discount"
            )
        }

        // Apply Nusrat's 6,500 advance balance towards her current month rent (18,500 -> 12,000 due)
        val nusratCurrentRent = billingRepository.getOpenChargesForTenant(nusrat.id)
            .firstOrNull { it.billingMonth == baseMonth && it.chargeType == ChargeType.RENT }
        if (nusratCurrentRent != null) {
            paymentRepository.applyTenantAdvanceToCharge(
                tenantId = nusrat.id,
                chargeId = nusratCurrentRent.id,
                amountPoisha = 6_500_00L,
                transactionDateIso = baseDayIso(2)
            )
        }

        // Current Month Payments:
        // Tariqul pays revised rent 24,000 (leaves electricity 2,881.20 open)
        paymentRepository.receivePayment(
            tenantId = tariqul.id,
            tenancyId = tenancy2A.id,
            totalAmountPoisha = 24_000_00L,
            paymentMethodCode = "BANK",
            referenceNumber = "CBL-11540",
            transactionDateIso = baseDayIso(4),
            notes = "Revised monthly rent",
            idempotencyKey = "demo-c-2a"
        )
        // Kamrul pays partial 20,000 against 32,000 rent (leaves 12,000 rent + 3,601.50 elec due)
        paymentRepository.receivePayment(
            tenantId = kamrul.id,
            tenancyId = tenancy4A.id,
            totalAmountPoisha = 20_000_00L,
            paymentMethodCode = "BANK",
            referenceNumber = "EBL-60211",
            transactionDateIso = baseDayIso(7),
            notes = "Partial rent payment",
            idempotencyKey = "demo-c-4a"
        )
        // Farhana pays 30,000 against 22,000 rent + 1,080 gas = 23,080 -> 6,920 remains as active Advance Credit!
        paymentRepository.receivePayment(
            tenantId = farhana.id,
            tenancyId = tenancy4B.id,
            totalAmountPoisha = 30_000_00L,
            paymentMethodCode = "BANK",
            referenceNumber = "BRAC-77412",
            transactionDateIso = baseDayIso(3),
            notes = "Rent + gas + advance credit",
            idempotencyKey = "demo-c-4b"
        )

        // 10. Operating Expenses (3 Posted current month, 1 Posted prevMonth1, 1 Draft for testing Edit/Post)
        val expPrev = expenseRepository.saveDraftExpense(
            propertyId = bananiHeights.id,
            unitId = null,
            categoryId = "ec_elec",
            title = "Corridor LED & Inverter Battery",
            amountPoisha = 3_400_00L,
            paymentMethodCode = "CASH",
            expenseDateIso = "$prevMonth1-15",
            receiptAttachmentId = null,
            notes = "Banani Hardware Store"
        )
        expenseRepository.postExpense(expPrev.id)

        val exp1 = expenseRepository.saveDraftExpense(
            propertyId = shaplaVilla.id,
            unitId = null,
            categoryId = "ec_maint",
            title = "Elevator Annual Servicing",
            amountPoisha = 8_500_00L,
            paymentMethodCode = "BANK",
            expenseDateIso = baseDayIso(4),
            receiptAttachmentId = null,
            notes = "Sigma Lift Care BD"
        )
        expenseRepository.postExpense(exp1.id)

        val exp2 = expenseRepository.saveDraftExpense(
            propertyId = bananiHeights.id,
            unitId = null,
            categoryId = "ec_sec",
            title = "Security Guard Monthly Salary",
            amountPoisha = 12_000_00L,
            paymentMethodCode = "CASH",
            expenseDateIso = baseDayIso(5),
            receiptAttachmentId = null,
            notes = "Day & night shift guards"
        )
        expenseRepository.postExpense(exp2.id)

        val exp3 = expenseRepository.saveDraftExpense(
            propertyId = uttaraLakeview.id,
            unitId = null,
            categoryId = "ec_repair",
            title = "Submersible Water Pump Repair",
            amountPoisha = 2_200_00L,
            paymentMethodCode = "BKASH",
            expenseDateIso = baseDayIso(8),
            receiptAttachmentId = null,
            notes = "Replaced capacitor & seal"
        )
        expenseRepository.postExpense(exp3.id)

        // Draft expense ready for landlord review/post
        expenseRepository.saveDraftExpense(
            propertyId = shaplaVilla.id,
            unitId = null,
            categoryId = "ec_clean",
            title = "Overhead Water Tank Cleaning",
            amountPoisha = 3_000_00L,
            paymentMethodCode = "CASH",
            expenseDateIso = baseDayIso(12),
            receiptAttachmentId = null,
            notes = "Draft pending vendor invoice check"
        )

        // 11. Refresh automated reminders based on seeded overdue charges
        systemRepository.refreshAutomatedReminders(todayIso)
    }
}
