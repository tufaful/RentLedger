package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.PaymentAllocationEntity
import com.example.core.database.entity.PaymentEntity
import com.example.data.mapper.toDomain
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.AllocationExceedsChargeException
import com.example.domain.model.ChargeStatus
import com.example.domain.model.DuplicatePaymentException
import com.example.domain.model.ImmutableTransactionException
import com.example.domain.model.InsufficientAdvanceBalanceException
import com.example.domain.model.Payment
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ValidationException
import com.example.domain.repository.PaymentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

class PaymentRepositoryImpl(
    private val db: RentLedgerDatabase,
    private val helper: JournalPersistenceHelper
) : PaymentRepository {

    private val dao = db.paymentDepositDao()
    private val billingDao = db.billingDao()
    private val tenantDao = db.tenantTenancyDao()
    private val accountingDao = db.accountingDao()

    override fun observePaymentMethods(): Flow<List<PaymentMethod>> =
        dao.observePaymentMethods().map { list -> list.map { it.toDomain() } }

    override fun observeAllPayments(): Flow<List<Payment>> =
        dao.observeAllPayments().map { list -> list.map { it.toDomain() } }

    override fun observePaymentsForTenant(tenantId: String): Flow<List<Payment>> =
        dao.observePaymentsForTenant(tenantId).map { list -> list.map { it.toDomain() } }

    override fun observeTenantAdvanceBalance(tenantId: String): Flow<Long> {
        return combine(
            accountingDao.observeAccounts(),
            accountingDao.observeLinesForTenant(tenantId)
        ) { accounts, lines ->
            val advAccount = accounts.firstOrNull { it.code == AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY }
                ?: return@combine 0L
            AccountingEngine.computeTenantAdvanceBalance(advAccount.id, lines.map { it.toDomain() })
        }
    }

    override suspend fun receivePayment(
        tenantId: String,
        tenancyId: String?,
        totalAmountPoisha: Long,
        paymentMethodCode: String,
        referenceNumber: String,
        transactionDateIso: String,
        notes: String,
        explicitAllocations: Map<String, Long>?,
        idempotencyKey: String
    ): Payment {
        if (totalAmountPoisha <= 0L) throw ValidationException("Payment amount must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            if (dao.getPaymentByIdempotencyKey(idempotencyKey) != null) {
                throw DuplicatePaymentException(idempotencyKey)
            }
            val tenant = tenantDao.getTenantById(tenantId)
                ?: throw ValidationException("Tenant not found")

            val openCharges = billingDao.getOpenChargesForTenant(tenantId)
            val openMap = openCharges.associateBy { it.id }

            val allocations = mutableListOf<Pair<String, Long>>()
            var allocatedTotal = 0L

            if (explicitAllocations != null) {
                for ((chargeId, amt) in explicitAllocations) {
                    if (amt <= 0L) continue
                    val charge = openMap[chargeId]
                        ?: throw ValidationException("Charge $chargeId is not open for allocation")
                    val remaining = charge.netAmountPoisha - charge.paidAmountPoisha
                    if (amt > remaining) {
                        throw AllocationExceedsChargeException(chargeId, amt, remaining)
                    }
                    allocations.add(chargeId to amt)
                    allocatedTotal += amt
                }
                if (allocatedTotal > totalAmountPoisha) {
                    throw ValidationException(
                        "Total allocations (${com.example.core.common.MoneyFormatter.formatBdt(allocatedTotal)}) exceed payment amount (${com.example.core.common.MoneyFormatter.formatBdt(totalAmountPoisha)})"
                    )
                }
            } else {
                var remainingPayment = totalAmountPoisha
                for (charge in openCharges) {
                    if (remainingPayment <= 0L) break
                    val due = (charge.netAmountPoisha - charge.paidAmountPoisha).coerceAtLeast(0L)
                    if (due > 0L) {
                        val alloc = minOf(remainingPayment, due)
                        allocations.add(charge.id to alloc)
                        allocatedTotal += alloc
                        remainingPayment -= alloc
                    }
                }
            }

            val advanceCredit = totalAmountPoisha - allocatedTotal
            val methodAccountCode = AccountingEngine.paymentMethodToAccountCode(paymentMethodCode)
            val cashAccount = helper.requireAccountByCode(methodAccountCode)
            val receivableAccount = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
            val advanceAccount = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY)

            val firstCharge = allocations.firstOrNull()?.first?.let { openMap[it] }
            val paymentId = UUID.randomUUID().toString()
            val yearPrefix = "RL-${transactionDateIso.take(4)}-"
            val maxSeq = dao.getReceiptNumbersForPrefix("$yearPrefix%")
                .mapNotNull { it.removePrefix(yearPrefix).toLongOrNull() }
                .maxOrNull() ?: 0L
            val receiptNumber = "$yearPrefix%05d".format(Locale.US, maxSeq + 1L)
            val desc = "Payment from ${tenant.fullName} via $paymentMethodCode ($receiptNumber)"

            val journal = AccountingEngine.createPaymentEntry(
                entryNumber = helper.nextEntryNumber(transactionDateIso),
                transactionDateIso = transactionDateIso,
                paymentId = paymentId,
                receiptNumber = receiptNumber,
                cashOrBankAccountId = cashAccount.id,
                receivableAccountId = receivableAccount.id,
                advanceLiabilityAccountId = advanceAccount.id,
                totalAmountPoisha = totalAmountPoisha,
                allocatedToReceivablePoisha = allocatedTotal,
                advanceCreditPoisha = advanceCredit,
                propertyId = firstCharge?.propertyId,
                unitId = firstCharge?.unitId,
                tenantId = tenantId,
                description = desc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val paymentEntity = PaymentEntity(
                id = paymentId,
                tenantId = tenantId,
                tenancyId = tenancyId ?: firstCharge?.tenancyId,
                paymentMethodCode = paymentMethodCode.uppercase(),
                referenceNumber = referenceNumber.trim(),
                idempotencyKey = idempotencyKey,
                transactionDateIso = transactionDateIso,
                totalAmountPoisha = totalAmountPoisha,
                allocatedAmountPoisha = allocatedTotal,
                advanceAmountPoisha = advanceCredit,
                receiptNumber = receiptNumber,
                notes = notes.trim(),
                status = "POSTED",
                journalEntryId = journal.entry.id,
                reversalJournalEntryId = null,
                createdAt = now
            )
            dao.insertPayment(paymentEntity)

            val allocEntities = allocations.map { (chargeId, allocAmt) ->
                val ch = openMap.getValue(chargeId)
                val newPaid = ch.paidAmountPoisha + allocAmt
                val newStatus = if (newPaid >= ch.netAmountPoisha) ChargeStatus.PAID else ChargeStatus.PARTIAL
                billingDao.updateCharge(
                    ch.copy(
                        paidAmountPoisha = newPaid,
                        status = newStatus.name,
                        updatedAt = now
                    )
                )
                PaymentAllocationEntity(
                    id = UUID.randomUUID().toString(),
                    paymentId = paymentId,
                    chargeId = chargeId,
                    allocatedAmountPoisha = allocAmt,
                    isReversed = false,
                    createdAt = now
                )
            }
            if (allocEntities.isNotEmpty()) {
                dao.insertAllocations(allocEntities)
            }

            helper.logAudit("PAYMENT_POST", "PAYMENT", paymentId, desc)
            paymentEntity.toDomain()
        }
    }

    override suspend fun applyTenantAdvanceToCharge(
        tenantId: String,
        chargeId: String,
        amountPoisha: Long,
        transactionDateIso: String
    ): String {
        if (amountPoisha <= 0L) throw ValidationException("Advance application amount must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val advAccount = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY)
            val receivableAccount = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
            val allLines = accountingDao.getLinesForAccount(advAccount.id)
                .filter { it.tenantId == tenantId }
                .map { it.toDomain() }
            val availableAdvance = AccountingEngine.computeTenantAdvanceBalance(advAccount.id, allLines)
            if (amountPoisha > availableAdvance) {
                throw InsufficientAdvanceBalanceException(availableAdvance, amountPoisha)
            }

            val charge = billingDao.getChargeById(chargeId)
                ?: throw ValidationException("Charge not found")
            val remainingDue = charge.netAmountPoisha - charge.paidAmountPoisha
            if (amountPoisha > remainingDue) {
                throw AllocationExceedsChargeException(chargeId, amountPoisha, remainingDue)
            }

            val desc = "Applied tenant advance to ${charge.description}"
            val journal = AccountingEngine.createAdvanceApplicationEntry(
                entryNumber = helper.nextEntryNumber(transactionDateIso),
                transactionDateIso = transactionDateIso,
                sourceId = chargeId,
                advanceLiabilityAccountId = advAccount.id,
                receivableAccountId = receivableAccount.id,
                amountPoisha = amountPoisha,
                propertyId = charge.propertyId,
                unitId = charge.unitId,
                tenantId = tenantId,
                description = desc,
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
            helper.logAudit("ADVANCE_APPLY", "CHARGE", chargeId, desc)
            journal.entry.id
        }
    }

    override suspend fun reversePayment(paymentId: String, reason: String): String {
        val now = System.currentTimeMillis()
        val txDateIso = com.example.core.common.DateUtil.todayIso(now)
        return db.withTransaction {
            val payment = dao.getPaymentById(paymentId)
                ?: throw ValidationException("Payment not found")
            if (payment.status == "REVERSED") {
                throw ImmutableTransactionException("Payment", paymentId)
            }
            if (payment.advanceAmountPoisha > 0L) {
                val advAccount = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY)
                val advLines = accountingDao.getLinesForAccount(advAccount.id)
                    .filter { it.tenantId == payment.tenantId }
                    .map { it.toDomain() }
                val availableAdvance = AccountingEngine.computeTenantAdvanceBalance(advAccount.id, advLines)
                if (payment.advanceAmountPoisha > availableAdvance) {
                    throw ValidationException(
                        "Cannot reverse payment: tenant advance credit has already been applied to charges."
                    )
                }
            }
            val reversal = helper.reverseJournalEntry(
                originalEntryId = payment.journalEntryId,
                transactionDateIso = txDateIso,
                reason = reason.trim().ifBlank { "Payment reversal" },
                now = now
            )
            val allocations = dao.getAllocationsForPayment(paymentId)
            for (alloc in allocations) {
                if (alloc.isReversed) continue
                val charge = billingDao.getChargeById(alloc.chargeId) ?: continue
                val newPaid = (charge.paidAmountPoisha - alloc.allocatedAmountPoisha).coerceAtLeast(0L)
                val newStatus = when {
                    charge.netAmountPoisha == 0L -> ChargeStatus.WAIVED
                    newPaid >= charge.netAmountPoisha -> ChargeStatus.PAID
                    newPaid > 0L -> ChargeStatus.PARTIAL
                    else -> ChargeStatus.UNPAID
                }
                billingDao.updateCharge(
                    charge.copy(
                        paidAmountPoisha = newPaid,
                        status = newStatus.name,
                        updatedAt = now
                    )
                )
            }
            dao.markAllocationsReversed(paymentId)
            dao.updatePayment(
                payment.copy(
                    status = "REVERSED",
                    reversalJournalEntryId = reversal.entry.id
                )
            )
            helper.logAudit("PAYMENT_REVERSE", "PAYMENT", paymentId, reason)
            reversal.entry.id
        }
    }

    override suspend fun reverseAdvanceApplication(journalEntryId: String, reason: String): String {
        val now = System.currentTimeMillis()
        val txDateIso = com.example.core.common.DateUtil.todayIso(now)
        return db.withTransaction {
            val entry = accountingDao.getJournalEntryById(journalEntryId)
                ?: throw ValidationException("Advance application entry not found")
            if (entry.sourceType !in setOf("ADVANCE_ADJUSTMENT", "ADVANCE_APPLY") || entry.isReversed) {
                throw ValidationException("This advance application cannot be reversed")
            }
            val lines = accountingDao.getLinesForEntry(entry.id)
            val amount = lines.sumOf { it.debitPoisha }
            val chargeId = entry.sourceId
            val charge = billingDao.getChargeById(chargeId)
                ?: throw ValidationException("Original charge not found for this advance application")

            val cleanReason = reason.trim().ifBlank { "Advance application reversed" }
            val reversal = helper.reverseJournalEntry(
                originalEntryId = entry.id,
                transactionDateIso = txDateIso,
                reason = cleanReason,
                now = now
            )

            val newPaid = (charge.paidAmountPoisha - amount).coerceAtLeast(0L)
            val newStatus = when {
                charge.netAmountPoisha == 0L -> ChargeStatus.WAIVED
                newPaid >= charge.netAmountPoisha -> ChargeStatus.PAID
                newPaid > 0L -> ChargeStatus.PARTIAL
                else -> ChargeStatus.UNPAID
            }
            billingDao.updateCharge(
                charge.copy(
                    paidAmountPoisha = newPaid,
                    status = newStatus.name,
                    updatedAt = now
                )
            )
            helper.logAudit("ADVANCE_REVERSE", "CHARGE", charge.id, cleanReason)
            reversal.entry.id
        }
    }
}
