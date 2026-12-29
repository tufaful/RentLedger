package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.DepositEntity
import com.example.core.database.entity.DepositTransactionEntity
import com.example.data.mapper.toDomain
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.AllocationExceedsChargeException
import com.example.domain.model.ChargeStatus
import com.example.domain.model.DepositAccount
import com.example.domain.model.DepositTransaction
import com.example.domain.model.DepositTxType
import com.example.domain.model.InsufficientDepositBalanceException
import com.example.domain.model.ValidationException
import com.example.domain.repository.DepositRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class DepositRepositoryImpl(
    private val db: RentLedgerDatabase,
    private val helper: JournalPersistenceHelper
) : DepositRepository {

    private val dao = db.paymentDepositDao()
    private val tenancyDao = db.tenantTenancyDao()
    private val unitDao = db.propertyUnitDao()
    private val billingDao = db.billingDao()

    override fun observeAllDeposits(): Flow<List<DepositAccount>> =
        dao.observeAllDeposits().map { list -> list.map { it.toDomain() } }

    override fun observeAllDepositTransactions(): Flow<List<DepositTransaction>> =
        dao.observeAllDepositTransactions().map { list -> list.map { it.toDomain() } }

    private suspend fun getOrCreateDeposit(tenancyId: String, now: Long): DepositEntity {
        val existing = dao.getDepositByTenancy(tenancyId)
        if (existing != null) return existing
        val tenancy = tenancyDao.getTenancyById(tenancyId)
            ?: throw ValidationException("Tenancy not found")
        val created = DepositEntity(
            id = UUID.randomUUID().toString(),
            tenancyId = tenancyId,
            tenantId = tenancy.tenantId,
            requiredAmountPoisha = tenancy.securityDepositRequiredPoisha,
            heldBalancePoisha = 0L,
            updatedAt = now
        )
        dao.insertDeposit(created)
        return created
    }

    override suspend fun receiveDeposit(
        tenancyId: String,
        amountPoisha: Long,
        paymentMethodCode: String,
        transactionDateIso: String,
        description: String
    ): DepositTransaction {
        if (amountPoisha <= 0L) throw ValidationException("Deposit amount must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val deposit = getOrCreateDeposit(tenancyId, now)
            val tenancy = tenancyDao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            val unit = unitDao.getUnitById(tenancy.unitId)
            val txType = if (deposit.heldBalancePoisha == 0L) DepositTxType.RECEIVE else DepositTxType.ADDITIONAL
            val txId = UUID.randomUUID().toString()
            val cashAcc = helper.requireAccountByCode(AccountingEngine.paymentMethodToAccountCode(paymentMethodCode))
            val liabilityAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.SECURITY_DEPOSIT_LIABILITY)
            val cleanDesc = description.trim().ifBlank { "Security deposit received (${unit?.unitNumber ?: ""})" }

            val journal = AccountingEngine.createDepositReceiveEntry(
                entryNumber = helper.nextEntryNumber(transactionDateIso),
                transactionDateIso = transactionDateIso,
                txId = txId,
                cashOrBankAccountId = cashAcc.id,
                depositLiabilityAccountId = liabilityAcc.id,
                amountPoisha = amountPoisha,
                propertyId = unit?.propertyId,
                unitId = unit?.id,
                tenantId = deposit.tenantId,
                description = cleanDesc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val tx = DepositTransactionEntity(
                id = txId,
                depositId = deposit.id,
                transactionType = txType.name,
                amountPoisha = amountPoisha,
                paymentMethodCode = paymentMethodCode.uppercase(),
                chargeId = null,
                description = cleanDesc,
                transactionDateIso = transactionDateIso,
                journalEntryId = journal.entry.id,
                createdAt = now
            )
            dao.insertDepositTransaction(tx)
            dao.updateDeposit(
                deposit.copy(
                    heldBalancePoisha = deposit.heldBalancePoisha + amountPoisha,
                    updatedAt = now
                )
            )
            helper.logAudit("DEPOSIT_RECEIVE", "DEPOSIT", deposit.id, cleanDesc)
            tx.toDomain()
        }
    }

    override suspend fun applyDepositToCharge(
        tenancyId: String,
        chargeId: String,
        amountPoisha: Long,
        transactionDateIso: String,
        description: String
    ): DepositTransaction {
        if (amountPoisha <= 0L) throw ValidationException("Amount must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val deposit = getOrCreateDeposit(tenancyId, now)
            if (amountPoisha > deposit.heldBalancePoisha) {
                throw InsufficientDepositBalanceException(deposit.heldBalancePoisha, amountPoisha)
            }
            val charge = billingDao.getChargeById(chargeId)
                ?: throw ValidationException("Charge not found")
            val remaining = charge.netAmountPoisha - charge.paidAmountPoisha
            if (amountPoisha > remaining) {
                throw AllocationExceedsChargeException(chargeId, amountPoisha, remaining)
            }

            val txId = UUID.randomUUID().toString()
            val liabilityAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.SECURITY_DEPOSIT_LIABILITY)
            val receivableAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
            val cleanDesc = description.trim().ifBlank { "Deposit applied to ${charge.description}" }

            val journal = AccountingEngine.createDepositSettlementEntry(
                entryNumber = helper.nextEntryNumber(transactionDateIso),
                transactionDateIso = transactionDateIso,
                txId = txId,
                depositLiabilityAccountId = liabilityAcc.id,
                targetCreditAccountId = receivableAcc.id,
                amountPoisha = amountPoisha,
                propertyId = charge.propertyId,
                unitId = charge.unitId,
                tenantId = deposit.tenantId,
                sourceType = "DEPOSIT_APPLY",
                description = cleanDesc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val newPaid = charge.paidAmountPoisha + amountPoisha
            val newStatus = if (newPaid >= charge.netAmountPoisha) ChargeStatus.PAID else ChargeStatus.PARTIAL
            billingDao.updateCharge(
                charge.copy(
                    paidAmountPoisha = newPaid,
                    status = newStatus.name,
                    updatedAt = now
                )
            )

            val tx = DepositTransactionEntity(
                id = txId,
                depositId = deposit.id,
                transactionType = DepositTxType.APPLY_TO_DUE.name,
                amountPoisha = amountPoisha,
                paymentMethodCode = "DEPOSIT",
                chargeId = chargeId,
                description = cleanDesc,
                transactionDateIso = transactionDateIso,
                journalEntryId = journal.entry.id,
                createdAt = now
            )
            dao.insertDepositTransaction(tx)
            dao.updateDeposit(
                deposit.copy(
                    heldBalancePoisha = deposit.heldBalancePoisha - amountPoisha,
                    updatedAt = now
                )
            )
            helper.logAudit("DEPOSIT_APPLY", "DEPOSIT", deposit.id, cleanDesc)
            tx.toDomain()
        }
    }

    override suspend fun deductDeposit(
        tenancyId: String,
        amountPoisha: Long,
        transactionDateIso: String,
        description: String
    ): DepositTransaction {
        if (amountPoisha <= 0L) throw ValidationException("Deduction amount must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val deposit = getOrCreateDeposit(tenancyId, now)
            if (amountPoisha > deposit.heldBalancePoisha) {
                throw InsufficientDepositBalanceException(deposit.heldBalancePoisha, amountPoisha)
            }
            val tenancy = tenancyDao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            val unit = unitDao.getUnitById(tenancy.unitId)
            val txId = UUID.randomUUID().toString()
            val liabilityAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.SECURITY_DEPOSIT_LIABILITY)
            val otherIncomeAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.OTHER_INCOME)
            val cleanDesc = description.trim().ifBlank { "Security deposit deduction" }

            val journal = AccountingEngine.createDepositSettlementEntry(
                entryNumber = helper.nextEntryNumber(transactionDateIso),
                transactionDateIso = transactionDateIso,
                txId = txId,
                depositLiabilityAccountId = liabilityAcc.id,
                targetCreditAccountId = otherIncomeAcc.id,
                amountPoisha = amountPoisha,
                propertyId = unit?.propertyId,
                unitId = unit?.id,
                tenantId = deposit.tenantId,
                sourceType = "DEPOSIT_DEDUCT",
                description = cleanDesc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val tx = DepositTransactionEntity(
                id = txId,
                depositId = deposit.id,
                transactionType = DepositTxType.DEDUCT.name,
                amountPoisha = amountPoisha,
                paymentMethodCode = "DEPOSIT",
                chargeId = null,
                description = cleanDesc,
                transactionDateIso = transactionDateIso,
                journalEntryId = journal.entry.id,
                createdAt = now
            )
            dao.insertDepositTransaction(tx)
            dao.updateDeposit(
                deposit.copy(
                    heldBalancePoisha = deposit.heldBalancePoisha - amountPoisha,
                    updatedAt = now
                )
            )
            helper.logAudit("DEPOSIT_DEDUCT", "DEPOSIT", deposit.id, cleanDesc)
            tx.toDomain()
        }
    }

    override suspend fun refundDeposit(
        tenancyId: String,
        amountPoisha: Long,
        paymentMethodCode: String,
        transactionDateIso: String,
        isFullRefund: Boolean,
        description: String
    ): DepositTransaction {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val deposit = getOrCreateDeposit(tenancyId, now)
            val refundAmount = if (isFullRefund) deposit.heldBalancePoisha else amountPoisha
            if (refundAmount <= 0L) throw ValidationException("No held deposit balance available to refund")
            if (refundAmount > deposit.heldBalancePoisha) {
                throw InsufficientDepositBalanceException(deposit.heldBalancePoisha, refundAmount)
            }
            val tenancy = tenancyDao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            val unit = unitDao.getUnitById(tenancy.unitId)
            val txId = UUID.randomUUID().toString()
            val liabilityAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.SECURITY_DEPOSIT_LIABILITY)
            val cashAcc = helper.requireAccountByCode(AccountingEngine.paymentMethodToAccountCode(paymentMethodCode))
            val txType = if (refundAmount == deposit.heldBalancePoisha) {
                DepositTxType.FULL_REFUND
            } else {
                DepositTxType.PARTIAL_REFUND
            }
            val cleanDesc = description.trim().ifBlank { "Security deposit refund (${unit?.unitNumber ?: ""})" }

            val journal = AccountingEngine.createDepositRefundEntry(
                entryNumber = helper.nextEntryNumber(transactionDateIso),
                transactionDateIso = transactionDateIso,
                txId = txId,
                depositLiabilityAccountId = liabilityAcc.id,
                cashOrBankAccountId = cashAcc.id,
                amountPoisha = refundAmount,
                propertyId = unit?.propertyId,
                unitId = unit?.id,
                tenantId = deposit.tenantId,
                description = cleanDesc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val tx = DepositTransactionEntity(
                id = txId,
                depositId = deposit.id,
                transactionType = txType.name,
                amountPoisha = refundAmount,
                paymentMethodCode = paymentMethodCode.uppercase(),
                chargeId = null,
                description = cleanDesc,
                transactionDateIso = transactionDateIso,
                journalEntryId = journal.entry.id,
                createdAt = now
            )
            dao.insertDepositTransaction(tx)
            dao.updateDeposit(
                deposit.copy(
                    heldBalancePoisha = deposit.heldBalancePoisha - refundAmount,
                    updatedAt = now
                )
            )
            helper.logAudit("DEPOSIT_REFUND", "DEPOSIT", deposit.id, cleanDesc)
            tx.toDomain()
        }
    }
}
