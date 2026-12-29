package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.core.database.entity.AccountEntity
import com.example.core.database.entity.ExpenseCategoryEntity
import com.example.core.database.entity.ExpenseEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingDao {

    @Query("SELECT * FROM accounts WHERE isActive = 1 ORDER BY code ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY code ASC")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE code = :code LIMIT 1")
    suspend fun getAccountByCode(code: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccounts(accounts: List<AccountEntity>)

    @Query("SELECT * FROM journal_entries ORDER BY transactionDateIso DESC, createdAt DESC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY transactionDateIso DESC, createdAt DESC LIMIT :limit")
    fun observeRecentJournalEntries(limit: Int): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE id = :entryId")
    suspend fun getJournalEntryById(entryId: String): JournalEntryEntity?

    @Query("SELECT * FROM journal_entries WHERE sourceType IN ('ADVANCE_ADJUSTMENT', 'ADVANCE_APPLY') AND isReversed = 0 ORDER BY transactionDateIso DESC, createdAt DESC")
    fun observeActiveAdvanceApplications(): Flow<List<JournalEntryEntity>>

    @Query(
        """
        SELECT je.* FROM journal_entries je
        INNER JOIN journal_lines jl ON jl.journalEntryId = je.id
        WHERE je.sourceType = :sourceType AND jl.tenantId = :tenantId
        ORDER BY je.createdAt DESC LIMIT 1
        """
    )
    suspend fun getLatestEntryForTenantAndSource(tenantId: String, sourceType: String): JournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJournalEntry(entry: JournalEntryEntity)

    @Query("UPDATE journal_entries SET isReversed = 1 WHERE id = :entryId")
    suspend fun markJournalEntryReversed(entryId: String)

    @Query("SELECT * FROM journal_lines ORDER BY id ASC")
    fun observeAllJournalLines(): Flow<List<JournalLineEntity>>

    @Query("SELECT * FROM journal_lines WHERE journalEntryId = :entryId")
    suspend fun getLinesForEntry(entryId: String): List<JournalLineEntity>

    @Query("SELECT * FROM journal_lines WHERE accountId = :accountId")
    suspend fun getLinesForAccount(accountId: String): List<JournalLineEntity>

    @Query("SELECT * FROM journal_lines WHERE tenantId = :tenantId")
    fun observeLinesForTenant(tenantId: String): Flow<List<JournalLineEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJournalLines(lines: List<JournalLineEntity>)

    @Query("SELECT COUNT(*) FROM journal_entries")
    suspend fun countJournalEntries(): Long

    @Query("SELECT * FROM expense_categories ORDER BY code ASC")
    fun observeExpenseCategories(): Flow<List<ExpenseCategoryEntity>>

    @Query("SELECT * FROM expense_categories WHERE id = :id LIMIT 1")
    suspend fun getExpenseCategoryById(id: String): ExpenseCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExpenseCategories(categories: List<ExpenseCategoryEntity>)

    @Query("SELECT * FROM expenses ORDER BY expenseDateIso DESC, createdAt DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :expenseId")
    suspend fun getExpenseById(expenseId: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)
}
