package com.example.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["code"], unique = true)]
)
data class AccountEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val accountType: String, // ASSET, LIABILITY, INCOME, EXPENSE
    val normalBalance: String, // DEBIT, CREDIT
    val isSystemAccount: Boolean,
    val isActive: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["entryNumber"], unique = true),
        Index(value = ["transactionDateIso"]),
        Index(value = ["sourceType", "sourceId"])
    ]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "journal_lines",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["journalEntryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["journalEntryId"]),
        Index(value = ["accountId"]),
        Index(value = ["propertyId"]),
        Index(value = ["tenantId"])
    ]
)
data class JournalLineEntity(
    @PrimaryKey val id: String,
    val journalEntryId: String,
    val accountId: String,
    val propertyId: String?,
    val unitId: String?,
    val tenantId: String?,
    val debitPoisha: Long,
    val creditPoisha: Long,
    val memo: String
)

@Entity(
    tableName = "expense_categories",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseAccountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["expenseAccountId"])
    ]
)
data class ExpenseCategoryEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val expenseAccountId: String,
    val isSystem: Boolean
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["categoryId"]),
        Index(value = ["status"]),
        Index(value = ["expenseDateIso"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val propertyId: String?,
    val unitId: String?,
    val categoryId: String,
    val title: String,
    val amountPoisha: Long,
    val paymentMethodCode: String,
    val expenseDateIso: String,
    val receiptAttachmentId: String?,
    val notes: String,
    val status: String, // DRAFT, POSTED, REVERSED
    val journalEntryId: String?,
    val reversalJournalEntryId: String?,
    val createdAt: Long,
    val updatedAt: Long
)
