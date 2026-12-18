package com.example.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "payment_methods",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["accountId"])
    ]
)
data class PaymentMethodEntity(
    @PrimaryKey val id: String,
    val code: String, // CASH, BANK, BKASH, NAGAD, ROCKET, OTHER_MFS
    val displayName: String,
    val accountId: String,
    val isActive: Boolean
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenantId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenantId"]),
        Index(value = ["tenancyId"]),
        Index(value = ["transactionDateIso"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["receiptNumber"], unique = true)
    ]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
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
    val status: String, // POSTED, REVERSED
    val journalEntryId: String,
    val reversalJournalEntryId: String?,
    val createdAt: Long
)

@Entity(
    tableName = "deposits",
    foreignKeys = [
        ForeignKey(
            entity = TenancyEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenancyId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenantId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenancyId"], unique = true),
        Index(value = ["tenantId"])
    ]
)
data class DepositEntity(
    @PrimaryKey val id: String,
    val tenancyId: String,
    val tenantId: String,
    val requiredAmountPoisha: Long,
    val heldBalancePoisha: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "deposit_transactions",
    foreignKeys = [
        ForeignKey(
            entity = DepositEntity::class,
            parentColumns = ["id"],
            childColumns = ["depositId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["depositId"]),
        Index(value = ["transactionDateIso"])
    ]
)
data class DepositTransactionEntity(
    @PrimaryKey val id: String,
    val depositId: String,
    val transactionType: String, // RECEIVE, ADDITIONAL, APPLY_TO_DUE, DEDUCT, PARTIAL_REFUND, FULL_REFUND, REVERSAL
    val amountPoisha: Long,
    val paymentMethodCode: String,
    val chargeId: String?,
    val description: String,
    val transactionDateIso: String,
    val journalEntryId: String,
    val createdAt: Long
)
