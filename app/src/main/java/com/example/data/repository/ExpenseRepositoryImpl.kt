package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.ExpenseEntity
import com.example.data.mapper.toDomain
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.ImmutableTransactionException
import com.example.domain.model.ValidationException
import com.example.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ExpenseRepositoryImpl(
    private val db: RentLedgerDatabase,
    private val helper: JournalPersistenceHelper
) : ExpenseRepository {

    private val dao = db.accountingDao()

    override fun observeCategories(): Flow<List<ExpenseCategory>> =
        dao.observeExpenseCategories().map { list -> list.map { it.toDomain() } }

    override fun observeAllExpenses(): Flow<List<Expense>> =
        dao.observeAllExpenses().map { list -> list.map { it.toDomain() } }

    override suspend fun saveDraftExpense(
        id: String?,
        propertyId: String?,
        unitId: String?,
        categoryId: String,
        title: String,
        amountPoisha: Long,
        paymentMethodCode: String,
        expenseDateIso: String,
        receiptAttachmentId: String?,
        notes: String
    ): Expense {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) throw ValidationException("Expense title is required")
        if (amountPoisha <= 0L) throw ValidationException("Expense amount must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val existing = id?.let { dao.getExpenseById(it) }
            if (existing != null && existing.status != ExpenseStatus.DRAFT.name) {
                throw ImmutableTransactionException("Expense", existing.id)
            }
            val entity = ExpenseEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                propertyId = propertyId?.ifBlank { null },
                unitId = unitId?.ifBlank { null },
                categoryId = categoryId,
                title = cleanTitle,
                amountPoisha = amountPoisha,
                paymentMethodCode = paymentMethodCode.uppercase(),
                expenseDateIso = expenseDateIso,
                receiptAttachmentId = receiptAttachmentId ?: existing?.receiptAttachmentId,
                notes = notes.trim(),
                status = ExpenseStatus.DRAFT.name,
                journalEntryId = null,
                reversalJournalEntryId = null,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            if (existing == null) dao.insertExpense(entity) else dao.updateExpense(entity)
            helper.logAudit(
                if (existing == null) "DRAFT_CREATE" else "DRAFT_UPDATE",
                "EXPENSE",
                entity.id,
                cleanTitle
            )
            entity.toDomain()
        }
    }

    override suspend fun postExpense(expenseId: String): Expense {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val expense = dao.getExpenseById(expenseId)
                ?: throw ValidationException("Expense not found")
            if (expense.status != ExpenseStatus.DRAFT.name) {
                throw ImmutableTransactionException("Expense", expenseId)
            }
            val category = dao.getExpenseCategoryById(expense.categoryId)
                ?: throw ValidationException("Expense category not found")
            val cashAcc = helper.requireAccountByCode(
                AccountingEngine.paymentMethodToAccountCode(expense.paymentMethodCode)
            )
            val journal = AccountingEngine.createExpenseEntry(
                entryNumber = helper.nextEntryNumber(expense.expenseDateIso),
                transactionDateIso = expense.expenseDateIso,
                expenseId = expense.id,
                expenseAccountId = category.expenseAccountId,
                cashOrBankAccountId = cashAcc.id,
                amountPoisha = expense.amountPoisha,
                propertyId = expense.propertyId,
                unitId = expense.unitId,
                description = "${category.name}: ${expense.title}",
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val posted = expense.copy(
                status = ExpenseStatus.POSTED.name,
                journalEntryId = journal.entry.id,
                updatedAt = now
            )
            dao.updateExpense(posted)
            helper.logAudit("EXPENSE_POST", "EXPENSE", expenseId, expense.title)
            posted.toDomain()
        }
    }

    override suspend fun reverseExpense(expenseId: String, reason: String): String {
        val now = System.currentTimeMillis()
        val txDateIso = DateUtil.todayIso(now)
        return db.withTransaction {
            val expense = dao.getExpenseById(expenseId)
                ?: throw ValidationException("Expense not found")
            if (expense.status != ExpenseStatus.POSTED.name || expense.journalEntryId == null) {
                throw ValidationException("Only posted expenses can be reversed")
            }
            val reversal = helper.reverseJournalEntry(
                originalEntryId = expense.journalEntryId,
                transactionDateIso = txDateIso,
                reason = reason.trim().ifBlank { "Expense correction" },
                now = now
            )
            dao.updateExpense(
                expense.copy(
                    status = ExpenseStatus.REVERSED.name,
                    reversalJournalEntryId = reversal.entry.id,
                    updatedAt = now
                )
            )
            helper.logAudit("EXPENSE_REVERSE", "EXPENSE", expenseId, reason)
            reversal.entry.id
        }
    }
}
