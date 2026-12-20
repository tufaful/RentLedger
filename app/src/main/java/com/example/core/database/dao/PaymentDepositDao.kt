package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.core.database.entity.DepositEntity
import com.example.core.database.entity.DepositTransactionEntity
import com.example.core.database.entity.PaymentAllocationEntity
import com.example.core.database.entity.PaymentEntity
import com.example.core.database.entity.PaymentMethodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDepositDao {

    @Query("SELECT * FROM payment_methods WHERE isActive = 1")
    fun observePaymentMethods(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods WHERE code = :code LIMIT 1")
    suspend fun getPaymentMethodByCode(code: String): PaymentMethodEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPaymentMethods(methods: List<PaymentMethodEntity>)

    @Query("SELECT * FROM payments ORDER BY transactionDateIso DESC, createdAt DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE tenantId = :tenantId ORDER BY transactionDateIso DESC, createdAt DESC")
    fun observePaymentsForTenant(tenantId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE id = :paymentId")
    suspend fun getPaymentById(paymentId: String): PaymentEntity?

    @Query("SELECT * FROM payments WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getPaymentByIdempotencyKey(key: String): PaymentEntity?

    @Query("SELECT receiptNumber FROM payments WHERE receiptNumber LIKE :prefixPattern")
    suspend fun getReceiptNumbersForPrefix(prefixPattern: String): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity)

    @Update
    suspend fun updatePayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocations(allocations: List<PaymentAllocationEntity>)

    @Query("SELECT * FROM payment_allocations WHERE paymentId = :paymentId")
    suspend fun getAllocationsForPayment(paymentId: String): List<PaymentAllocationEntity>

    @Query("UPDATE payment_allocations SET isReversed = 1 WHERE paymentId = :paymentId")
    suspend fun markAllocationsReversed(paymentId: String)

    @Query("SELECT * FROM deposits ORDER BY updatedAt DESC")
    fun observeAllDeposits(): Flow<List<DepositEntity>>

    @Query("SELECT * FROM deposits WHERE tenancyId = :tenancyId LIMIT 1")
    suspend fun getDepositByTenancy(tenancyId: String): DepositEntity?

    @Query("SELECT * FROM deposits WHERE id = :depositId")
    suspend fun getDepositById(depositId: String): DepositEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeposit(deposit: DepositEntity)

    @Update
    suspend fun updateDeposit(deposit: DepositEntity)

    @Query("SELECT * FROM deposit_transactions ORDER BY transactionDateIso DESC, createdAt DESC")
    fun observeAllDepositTransactions(): Flow<List<DepositTransactionEntity>>

    @Query("SELECT * FROM deposit_transactions WHERE depositId = :depositId ORDER BY transactionDateIso DESC, createdAt DESC")
    fun observeTransactionsForDeposit(depositId: String): Flow<List<DepositTransactionEntity>>

    @Query("SELECT * FROM deposit_transactions WHERE id = :txId LIMIT 1")
    suspend fun getDepositTransactionById(txId: String): DepositTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDepositTransaction(tx: DepositTransactionEntity)
}
