package com.example.domain.model

enum class UnitStatus { VACANT, OCCUPIED, MAINTENANCE, ARCHIVED }
enum class TenancyStatus { ACTIVE, FUTURE, ENDED, TERMINATED }
enum class ChargeType { RENT, ELECTRICITY, GAS, WATER, INTERNET, SERVICE_CHARGE, CLEANING, OTHER }
enum class ChargeStatus { UNPAID, PARTIAL, PAID, WAIVED, REVERSED }
enum class UtilityBillingMode { FIXED, METERED }
enum class AdjustmentType { DISCOUNT, WAIVER, SURCHARGE, REVERSAL }
enum class DepositTxType { RECEIVE, ADDITIONAL, APPLY_TO_DUE, DEDUCT, PARTIAL_REFUND, FULL_REFUND, REVERSAL }
enum class AccountType { ASSET, LIABILITY, INCOME, EXPENSE }
enum class NormalBalance { DEBIT, CREDIT }
enum class ExpenseStatus { DRAFT, POSTED, REVERSED }
enum class ReminderType { MONTHLY_RENT, DUE, PAYMENT, AGREEMENT_EXPIRY, UTILITY_BILL }

data class OwnerProfile(
    val id: String,
    val name: String,
    val phone: String,
    val email: String,
    val businessName: String,
    val address: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class Property(
    val id: String,
    val name: String,
    val address: String,
    val propertyType: String,
    val description: String,
    val imageUri: String?,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class UnitItem(
    val id: String,
    val propertyId: String,
    val unitNumber: String,
    val floorNumber: String,
    val areaSqFt: Int,
    val bedrooms: Int,
    val bathrooms: Int,
    val defaultRentPoisha: Long,
    val status: UnitStatus,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class Tenant(
    val id: String,
    val fullName: String,
    val mobileNumber: String,
    val address: String,
    val photoUri: String?,
    val identityType: String?,
    val identityNumberMasked: String?,
    val emergencyContactName: String?,
    val emergencyContactPhone: String?,
    val notes: String,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class Tenancy(
    val id: String,
    val unitId: String,
    val tenantId: String,
    val startDateIso: String,
    val endDateIso: String?,
    val securityDepositRequiredPoisha: Long,
    val dueDay: Int,
    val billingCycle: String,
    val agreementNumber: String?,
    val agreementNotes: String,
    val status: TenancyStatus,
    val terminatedAt: Long?,
    val terminationReason: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class RentTerm(
    val id: String,
    val tenancyId: String,
    val monthlyRentPoisha: Long,
    val effectiveFromIso: String,
    val effectiveToIso: String?,
    val reason: String,
    val createdAt: Long
)

data class UtilityType(
    val id: String,
    val name: String,
    val category: ChargeType,
    val billingMode: UtilityBillingMode,
    val defaultRatePoishaPerUnit: Long,
    val unitLabel: String,
    val isActive: Boolean
)

data class UtilityMeter(
    val id: String,
    val unitId: String,
    val utilityTypeId: String,
    val meterNumber: String,
    val ratePoishaPerUnit: Long,
    val isActive: Boolean
)

data class UtilityReading(
    val id: String,
    val meterId: String,
    val billingMonth: String,
    val previousReading: Long,
    val currentReading: Long,
    val consumption: Long,
    val ratePoishaPerUnit: Long,
    val computedAmountPoisha: Long,
    val readingDateIso: String,
    val chargeId: String?
)

data class Charge(
    val id: String,
    val tenancyId: String,
    val propertyId: String,
    val unitId: String,
    val tenantId: String,
    val billingMonth: String,
    val chargeKey: String,
    val chargeType: ChargeType,
    val utilityTypeId: String?,
    val description: String,
    val grossAmountPoisha: Long,
    val adjustmentPoisha: Long,
    val netAmountPoisha: Long,
    val paidAmountPoisha: Long,
    val dueDateIso: String,
    val status: ChargeStatus,
    val journalEntryId: String,
    val createdAt: Long
) {
    val outstandingPoisha: Long
        get() = (netAmountPoisha - paidAmountPoisha).coerceAtLeast(0L)
}

data class PaymentMethod(
    val id: String,
    val code: String,
    val displayName: String,
    val accountId: String,
    val isActive: Boolean
)

data class Payment(
    val id: String,
    val tenantId: String,
    val tenancyId: String?,
    val paymentMethodCode: String,
    val referenceNumber: String,
    val idempotencyKey: String,
    val transactionDateIso: String,
    val totalAmountPoisha: Long,
    val allocatedAmountPoisha: Long,
    val advanceAmountPoisha: Long,
    val receiptNumber: String,
    val notes: String,
    val status: String,
    val journalEntryId: String,
    val reversalJournalEntryId: String?,
    val createdAt: Long
)

data class PaymentAllocation(
    val id: String,
    val paymentId: String,
    val chargeId: String,
    val allocatedAmountPoisha: Long,
    val isReversed: Boolean
)

data class DepositAccount(
    val id: String,
    val tenancyId: String,
    val tenantId: String,
    val requiredAmountPoisha: Long,
    val heldBalancePoisha: Long,
    val updatedAt: Long
)

data class DepositTransaction(
    val id: String,
    val depositId: String,
    val transactionType: DepositTxType,
    val amountPoisha: Long,
    val paymentMethodCode: String,
    val chargeId: String?,
    val description: String,
    val transactionDateIso: String,
    val journalEntryId: String,
    val createdAt: Long
)

data class Account(
    val id: String,
    val code: String,
    val name: String,
    val accountType: AccountType,
    val normalBalance: NormalBalance,
    val isSystemAccount: Boolean,
    val isActive: Boolean
)

data class JournalEntry(
    val id: String,
    val entryNumber: String,
    val transactionDateIso: String,
    val referenceNumber: String,
    val sourceType: String,
    val sourceId: String,
    val description: String,
    val reversalOfEntryId: String?,
    val isReversed: Boolean,
    val createdAt: Long
)

data class JournalLine(
    val id: String,
    val journalEntryId: String,
    val accountId: String,
    val propertyId: String?,
    val unitId: String?,
    val tenantId: String?,
    val debitPoisha: Long,
    val creditPoisha: Long,
    val memo: String
)

data class JournalEntryWithLines(
    val entry: JournalEntry,
    val lines: List<JournalLine>
)

data class ExpenseCategory(
    val id: String,
    val code: String,
    val name: String,
    val expenseAccountId: String
)

data class Expense(
    val id: String,
    val propertyId: String?,
    val unitId: String?,
    val categoryId: String,
    val title: String,
    val amountPoisha: Long,
    val paymentMethodCode: String,
    val expenseDateIso: String,
    val receiptAttachmentId: String?,
    val notes: String,
    val status: ExpenseStatus,
    val journalEntryId: String?,
    val reversalJournalEntryId: String?,
    val createdAt: Long
)

data class Reminder(
    val id: String,
    val reminderType: ReminderType,
    val title: String,
    val message: String,
    val targetDateIso: String,
    val tenancyId: String?,
    val propertyId: String?,
    val isCompleted: Boolean,
    val isDismissed: Boolean,
    val createdAt: Long
)

data class AuditLog(
    val id: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val detailsJson: String,
    val createdAt: Long
)

data class BackupHistoryItem(
    val id: String,
    val fileName: String,
    val formatVersion: Int,
    val schemaVersion: Int,
    val checksumSha256: String,
    val sizeBytes: Long,
    val operationType: String,
    val status: String,
    val createdAt: Long
)
