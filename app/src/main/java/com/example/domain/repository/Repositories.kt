package com.example.domain.repository

import com.example.domain.model.Account
import com.example.domain.model.AuditLog
import com.example.domain.model.BackupHistoryItem
import com.example.domain.model.Charge
import com.example.domain.model.ChargeType
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DepositAccount
import com.example.domain.model.DepositTransaction
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.OwnerProfile
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Property
import com.example.domain.model.PropertyFinancialSummary
import com.example.domain.model.Reminder
import com.example.domain.model.RentTerm
import com.example.domain.model.Tenancy
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.TrialBalanceReport
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus
import com.example.domain.model.UtilityBillingMode
import com.example.domain.model.UtilityMeter
import com.example.domain.model.UtilityReading
import com.example.domain.model.UtilityType
import kotlinx.coroutines.flow.Flow

interface PortfolioRepository {
    fun observeOwnerProfile(): Flow<OwnerProfile?>
    suspend fun saveOwnerProfile(name: String, phone: String, email: String, businessName: String, address: String)
    fun observeActiveProperties(): Flow<List<Property>>
    fun observeAllProperties(): Flow<List<Property>>
    fun observeProperty(propertyId: String): Flow<Property?>
    suspend fun saveProperty(
        id: String? = null,
        name: String,
        address: String,
        propertyType: String,
        description: String,
        imageUri: String?
    ): Property
    suspend fun archiveProperty(propertyId: String, archived: Boolean)
    fun observeUnitsForProperty(propertyId: String): Flow<List<UnitItem>>
    fun observeAllUnits(): Flow<List<UnitItem>>
    suspend fun saveUnit(
        id: String? = null,
        propertyId: String,
        unitNumber: String,
        floorNumber: String,
        areaSqFt: Int,
        bedrooms: Int,
        bathrooms: Int,
        defaultRentPoisha: Long,
        status: UnitStatus,
        notes: String
    ): UnitItem
    suspend fun updateUnitStatus(unitId: String, status: UnitStatus)
    suspend fun archiveUnit(unitId: String) {}
    fun observePropertySummaries(billingMonth: String): Flow<List<PropertyFinancialSummary>>
}

interface TenantRepository {
    fun observeActiveTenants(): Flow<List<Tenant>>
    fun observeAllTenants(): Flow<List<Tenant>>
    fun observeTenant(tenantId: String): Flow<Tenant?>
    suspend fun saveTenant(
        id: String? = null,
        fullName: String,
        mobileNumber: String,
        address: String,
        photoUri: String?,
        identityType: String?,
        identityNumberMasked: String?,
        emergencyContactName: String?,
        emergencyContactPhone: String?,
        notes: String
    ): Tenant
    suspend fun archiveTenant(tenantId: String, archived: Boolean)
    fun observeAllTenancies(): Flow<List<Tenancy>>
    fun observeActiveTenancies(): Flow<List<Tenancy>>
    fun observeTenanciesForUnit(unitId: String): Flow<List<Tenancy>>
    fun observeTenanciesForTenant(tenantId: String): Flow<List<Tenancy>>
    fun observeRentTerms(tenancyId: String): Flow<List<RentTerm>>
    suspend fun createTenancy(
        unitId: String,
        tenantId: String,
        startDateIso: String,
        endDateIso: String?,
        monthlyRentPoisha: Long,
        securityDepositRequiredPoisha: Long,
        dueDay: Int,
        agreementNumber: String?,
        agreementNotes: String
    ): Tenancy
    suspend fun updateTenancyDetails(
        tenancyId: String,
        endDateIso: String?,
        dueDay: Int,
        agreementNumber: String?,
        agreementNotes: String
    ) {}
    suspend fun updateRentTerm(
        tenancyId: String,
        newMonthlyRentPoisha: Long,
        effectiveFromIso: String,
        reason: String
    ): RentTerm
    suspend fun endOrTerminateTenancy(
        tenancyId: String,
        endDateIso: String,
        terminate: Boolean,
        reason: String?
    )
    fun observeTenantFinancialSummary(tenantId: String): Flow<TenantFinancialSummary?>
    fun observeAllTenantSummaries(): Flow<List<TenantFinancialSummary>>
}

interface BillingRepository {
    fun observeUtilityTypes(): Flow<List<UtilityType>>
    suspend fun addUtilityType(
        name: String,
        category: ChargeType,
        billingMode: UtilityBillingMode,
        defaultRatePoishaPerUnit: Long,
        unitLabel: String
    ): UtilityType
    fun observeAllActiveMeters(): Flow<List<UtilityMeter>>
    fun observeMetersForUnit(unitId: String): Flow<List<UtilityMeter>>
    suspend fun saveUtilityMeter(
        unitId: String,
        utilityTypeId: String,
        meterNumber: String,
        ratePoishaPerUnit: Long
    ): UtilityMeter
    suspend fun saveUtilityMeterWithOpeningReading(
        unitId: String,
        utilityTypeId: String,
        meterNumber: String,
        ratePoishaPerUnit: Long,
        openingReading: Long?,
        baselineMonth: String
    ): UtilityMeter = saveUtilityMeter(unitId, utilityTypeId, meterNumber, ratePoishaPerUnit)
    fun observeReadingsForMonth(billingMonth: String): Flow<List<UtilityReading>>
    suspend fun recordMeterReadingAndBill(
        meterId: String,
        billingMonth: String,
        currentReading: Long,
        readingDateIso: String
    ): UtilityReading
    fun observeAllCharges(): Flow<List<Charge>>
    fun observeChargesForMonth(billingMonth: String): Flow<List<Charge>>
    fun observeChargesForTenant(tenantId: String): Flow<List<Charge>>
    suspend fun getOpenChargesForTenant(tenantId: String): List<Charge>
    suspend fun getChargeById(chargeId: String): Charge?
    suspend fun generateMonthlyRentCharges(billingMonth: String): Int
    suspend fun createManualCharge(
        tenancyId: String,
        billingMonth: String,
        chargeType: ChargeType,
        utilityTypeId: String?,
        description: String,
        amountPoisha: Long,
        dueDateIso: String
    ): Charge
    suspend fun applyDiscountOrWaiver(
        chargeId: String,
        amountPoisha: Long,
        isWaiver: Boolean,
        reason: String
    ): String
    suspend fun reverseCharge(chargeId: String, reason: String): String = ""
}

interface PaymentRepository {
    fun observePaymentMethods(): Flow<List<PaymentMethod>>
    fun observeAllPayments(): Flow<List<Payment>>
    fun observePaymentsForTenant(tenantId: String): Flow<List<Payment>>
    fun observeTenantAdvanceBalance(tenantId: String): Flow<Long>
    suspend fun receivePayment(
        tenantId: String,
        tenancyId: String?,
        totalAmountPoisha: Long,
        paymentMethodCode: String,
        referenceNumber: String,
        transactionDateIso: String,
        notes: String,
        explicitAllocations: Map<String, Long>? = null,
        idempotencyKey: String
    ): Payment
    suspend fun applyTenantAdvanceToCharge(
        tenantId: String,
        chargeId: String,
        amountPoisha: Long,
        transactionDateIso: String
    ): String
    suspend fun reversePayment(paymentId: String, reason: String): String
    suspend fun reverseAdvanceApplication(journalEntryId: String, reason: String): String = ""
}

interface DepositRepository {
    fun observeAllDeposits(): Flow<List<DepositAccount>>
    fun observeAllDepositTransactions(): Flow<List<DepositTransaction>>
    suspend fun receiveDeposit(
        tenancyId: String,
        amountPoisha: Long,
        paymentMethodCode: String,
        transactionDateIso: String,
        description: String
    ): DepositTransaction
    suspend fun applyDepositToCharge(
        tenancyId: String,
        chargeId: String,
        amountPoisha: Long,
        transactionDateIso: String,
        description: String
    ): DepositTransaction
    suspend fun deductDeposit(
        tenancyId: String,
        amountPoisha: Long,
        transactionDateIso: String,
        description: String
    ): DepositTransaction
    suspend fun refundDeposit(
        tenancyId: String,
        amountPoisha: Long,
        paymentMethodCode: String,
        transactionDateIso: String,
        isFullRefund: Boolean,
        description: String
    ): DepositTransaction
}

interface ExpenseRepository {
    fun observeCategories(): Flow<List<ExpenseCategory>>
    fun observeAllExpenses(): Flow<List<Expense>>
    suspend fun saveDraftExpense(
        id: String? = null,
        propertyId: String?,
        unitId: String?,
        categoryId: String,
        title: String,
        amountPoisha: Long,
        paymentMethodCode: String,
        expenseDateIso: String,
        receiptAttachmentId: String?,
        notes: String
    ): Expense
    suspend fun postExpense(expenseId: String): Expense
    suspend fun reverseExpense(expenseId: String, reason: String): String
}

interface AccountingRepository {
    fun observeAccounts(): Flow<List<Account>>
    fun observeJournalEntriesWithLines(): Flow<List<JournalEntryWithLines>>
    fun observeTrialBalance(): Flow<TrialBalanceReport>
    fun observeDashboardSummary(
        selectedPropertyId: String?,
        billingMonth: String,
        annualMode: Boolean
    ): Flow<DashboardSummary>
}

interface SystemRepository {
    fun observeReminders(): Flow<List<Reminder>>
    suspend fun refreshAutomatedReminders(todayIso: String)
    suspend fun refreshAutomatedReminders(
        todayIso: String,
        isBengali: Boolean,
        bengaliNumerals: Boolean
    ) = refreshAutomatedReminders(todayIso)
    suspend fun markReminderCompleted(id: String)
    suspend fun dismissReminder(id: String)
    fun observeAuditLogs(): Flow<List<AuditLog>>
    suspend fun pruneAuditLogs(nowMillis: Long = System.currentTimeMillis()) {}
    fun observeBackupHistory(): Flow<List<BackupHistoryItem>>
    suspend fun recordBackupHistory(item: BackupHistoryItem)
}
