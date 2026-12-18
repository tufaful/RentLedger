package com.example.data.mapper

import com.example.core.database.entity.AccountEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.core.database.entity.BackupHistoryEntity
import com.example.core.database.entity.ChargeEntity
import com.example.core.database.entity.DepositEntity
import com.example.core.database.entity.DepositTransactionEntity
import com.example.core.database.entity.ExpenseCategoryEntity
import com.example.core.database.entity.ExpenseEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.PaymentAllocationEntity
import com.example.core.database.entity.PaymentEntity
import com.example.core.database.entity.PaymentMethodEntity
import com.example.core.database.entity.PropertyEntity
import com.example.core.database.entity.ReminderEntity
import com.example.core.database.entity.RentTermEntity
import com.example.core.database.entity.TenancyEntity
import com.example.core.database.entity.TenantEntity
import com.example.core.database.entity.UnitEntity
import com.example.core.database.entity.UtilityMeterEntity
import com.example.core.database.entity.UtilityReadingEntity
import com.example.core.database.entity.UtilityTypeEntity
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.AuditLog
import com.example.domain.model.BackupHistoryItem
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.DepositAccount
import com.example.domain.model.DepositTransaction
import com.example.domain.model.DepositTxType
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.JournalEntry
import com.example.domain.model.JournalLine
import com.example.domain.model.NormalBalance
import com.example.domain.model.OwnerProfile
import com.example.domain.model.Payment
import com.example.domain.model.PaymentAllocation
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Property
import com.example.domain.model.Reminder
import com.example.domain.model.ReminderType
import com.example.domain.model.RentTerm
import com.example.domain.model.Tenancy
import com.example.domain.model.TenancyStatus
import com.example.domain.model.Tenant
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus
import com.example.domain.model.UtilityBillingMode
import com.example.domain.model.UtilityMeter
import com.example.domain.model.UtilityReading
import com.example.domain.model.UtilityType

fun OwnerProfileEntity.toDomain() = OwnerProfile(
    id, name, phone, email, businessName, address, createdAt, updatedAt
)

fun PropertyEntity.toDomain() = Property(
    id, name, address, propertyType, description, imageUri, isArchived, createdAt, updatedAt
)

fun UnitEntity.toDomain() = UnitItem(
    id, propertyId, unitNumber, floorNumber, areaSqFt, bedrooms, bathrooms,
    defaultRentPoisha, UnitStatus.valueOf(status), notes, createdAt, updatedAt
)

fun TenantEntity.toDomain() = Tenant(
    id, fullName, mobileNumber, address, photoUri, identityType,
    identityNumberMasked, emergencyContactName, emergencyContactPhone,
    notes, isArchived, createdAt, updatedAt
)

fun TenancyEntity.toDomain() = Tenancy(
    id, unitId, tenantId, startDateIso, endDateIso, securityDepositRequiredPoisha,
    dueDay, billingCycle, agreementNumber, agreementNotes,
    TenancyStatus.valueOf(status), terminatedAt, terminationReason, createdAt, updatedAt
)

fun RentTermEntity.toDomain() = RentTerm(
    id, tenancyId, monthlyRentPoisha, effectiveFromIso, effectiveToIso, reason, createdAt
)

fun UtilityTypeEntity.toDomain() = UtilityType(
    id, name, ChargeType.valueOf(category), UtilityBillingMode.valueOf(billingMode),
    defaultRatePoishaPerUnit, unitLabel, isActive
)

fun UtilityMeterEntity.toDomain() = UtilityMeter(
    id, unitId, utilityTypeId, meterNumber, ratePoishaPerUnit, isActive
)

fun UtilityReadingEntity.toDomain() = UtilityReading(
    id, meterId, billingMonth, previousReading, currentReading, consumption,
    ratePoishaPerUnit, computedAmountPoisha, readingDateIso, chargeId
)

fun ChargeEntity.toDomain() = Charge(
    id, tenancyId, propertyId, unitId, tenantId, billingMonth, chargeKey,
    ChargeType.valueOf(chargeType), utilityTypeId, description, grossAmountPoisha,
    adjustmentPoisha, netAmountPoisha, paidAmountPoisha, dueDateIso,
    ChargeStatus.valueOf(status), journalEntryId, createdAt
)

fun PaymentMethodEntity.toDomain() = PaymentMethod(id, code, displayName, accountId, isActive)

fun PaymentEntity.toDomain() = Payment(
    id, tenantId, tenancyId, paymentMethodCode, referenceNumber, idempotencyKey,
    transactionDateIso, totalAmountPoisha, allocatedAmountPoisha, advanceAmountPoisha,
    receiptNumber, notes, status, journalEntryId, reversalJournalEntryId, createdAt
)

fun PaymentAllocationEntity.toDomain() = PaymentAllocation(
    id, paymentId, chargeId, allocatedAmountPoisha, isReversed
)

fun DepositEntity.toDomain() = DepositAccount(
    id, tenancyId, tenantId, requiredAmountPoisha, heldBalancePoisha, updatedAt
)

fun DepositTransactionEntity.toDomain() = DepositTransaction(
    id, depositId, DepositTxType.valueOf(transactionType), amountPoisha,
    paymentMethodCode, chargeId, description, transactionDateIso, journalEntryId, createdAt
)

fun AccountEntity.toDomain() = Account(
    id, code, name, AccountType.valueOf(accountType), NormalBalance.valueOf(normalBalance),
    isSystemAccount, isActive
)

fun JournalEntryEntity.toDomain() = JournalEntry(
    id, entryNumber, transactionDateIso, referenceNumber, sourceType, sourceId,
    description, reversalOfEntryId, isReversed, createdAt
)

fun JournalLineEntity.toDomain() = JournalLine(
    id, journalEntryId, accountId, propertyId, unitId, tenantId,
    debitPoisha, creditPoisha, memo
)

fun JournalEntry.toEntity() = JournalEntryEntity(
    id, entryNumber, transactionDateIso, referenceNumber, sourceType, sourceId,
    description, reversalOfEntryId, isReversed, createdAt
)

fun JournalLine.toEntity() = JournalLineEntity(
    id, journalEntryId, accountId, propertyId, unitId, tenantId,
    debitPoisha, creditPoisha, memo
)

fun ExpenseCategoryEntity.toDomain() = ExpenseCategory(id, code, name, expenseAccountId)

fun ExpenseEntity.toDomain() = Expense(
    id, propertyId, unitId, categoryId, title, amountPoisha, paymentMethodCode,
    expenseDateIso, receiptAttachmentId, notes, ExpenseStatus.valueOf(status),
    journalEntryId, reversalJournalEntryId, createdAt
)

fun ReminderEntity.toDomain() = Reminder(
    id, ReminderType.valueOf(reminderType), title, message, targetDateIso,
    tenancyId, propertyId, isCompleted, isDismissed, createdAt
)

fun AuditLogEntity.toDomain() = AuditLog(id, action, entityType, entityId, detailsJson, createdAt)

fun BackupHistoryEntity.toDomain() = BackupHistoryItem(
    id, fileName, formatVersion, schemaVersion, checksumSha256, sizeBytes,
    operationType, status, createdAt
)
