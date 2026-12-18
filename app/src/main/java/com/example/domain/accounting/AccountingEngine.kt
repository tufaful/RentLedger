package com.example.domain.accounting

import com.example.domain.model.Account
import com.example.domain.model.AccountBalanceRow
import com.example.domain.model.AccountType
import com.example.domain.model.ChargeType
import com.example.domain.model.JournalEntry
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.JournalLine
import com.example.domain.model.NormalBalance
import com.example.domain.model.TrialBalanceReport
import com.example.domain.model.UnbalancedJournalException
import com.example.domain.model.ValidationException
import java.util.UUID

/**
 * Pure Kotlin Double-Entry Accounting Engine.
 * All amounts are strictly integer minor currency units (poisha; 1 BDT = 100 poisha).
 * Every posted entry guarantees:
 * 1. At least 2 journal lines
 * 2. Every line has non-negative debit and credit, with exactly one > 0
 * 3. Total Debit == Total Credit
 */
object AccountingEngine {

    object AccountCodes {
        const val CASH = "1010"
        const val BANK = "1020"
        const val BKASH = "1030"
        const val NAGAD = "1031"
        const val ROCKET = "1032"
        const val OTHER_MFS = "1033"
        const val TENANT_RECEIVABLES = "1100"
        const val SECURITY_DEPOSIT_LIABILITY = "2100"
        const val TENANT_ADVANCE_LIABILITY = "2200"
        const val RENTAL_INCOME = "4010"
        const val UTILITY_RECOVERY = "4020"
        const val SERVICE_CHARGE_INCOME = "4030"
        const val OTHER_INCOME = "4090"
        const val MAINTENANCE_EXPENSE = "5010"
        const val REPAIR_EXPENSE = "5020"
        const val CLEANING_EXPENSE = "5030"
        const val SECURITY_EXPENSE = "5040"
        const val ELECTRICITY_EXPENSE = "5050"
        const val WATER_EXPENSE = "5060"
        const val MANAGEMENT_EXPENSE = "5070"
        const val OTHER_EXPENSES = "5090"
    }

    fun paymentMethodToAccountCode(methodCode: String): String = when (methodCode.uppercase()) {
        "CASH" -> AccountCodes.CASH
        "BANK" -> AccountCodes.BANK
        "BKASH" -> AccountCodes.BKASH
        "NAGAD" -> AccountCodes.NAGAD
        "ROCKET" -> AccountCodes.ROCKET
        else -> AccountCodes.OTHER_MFS
    }

    fun chargeTypeToIncomeAccountCode(chargeType: ChargeType): String = when (chargeType) {
        ChargeType.RENT -> AccountCodes.RENTAL_INCOME
        ChargeType.SERVICE_CHARGE, ChargeType.CLEANING -> AccountCodes.SERVICE_CHARGE_INCOME
        ChargeType.ELECTRICITY, ChargeType.GAS, ChargeType.WATER, ChargeType.INTERNET -> AccountCodes.UTILITY_RECOVERY
        ChargeType.OTHER -> AccountCodes.OTHER_INCOME
    }

    fun buildAndValidateEntry(
        entryId: String = UUID.randomUUID().toString(),
        entryNumber: String,
        transactionDateIso: String,
        referenceNumber: String,
        sourceType: String,
        sourceId: String,
        description: String,
        reversalOfEntryId: String? = null,
        createdAt: Long,
        lines: List<JournalLine>
    ): JournalEntryWithLines {
        if (lines.size < 2) {
            throw ValidationException("Journal entry must have at least 2 lines")
        }
        var totalDebit = 0L
        var totalCredit = 0L
        for (line in lines) {
            if (line.debitPoisha < 0L || line.creditPoisha < 0L) {
                throw ValidationException("Journal line amounts cannot be negative")
            }
            if ((line.debitPoisha == 0L && line.creditPoisha == 0L) ||
                (line.debitPoisha > 0L && line.creditPoisha > 0L)
            ) {
                throw ValidationException("Each journal line must have either a positive debit or positive credit")
            }
            totalDebit += line.debitPoisha
            totalCredit += line.creditPoisha
        }
        if (totalDebit != totalCredit || totalDebit <= 0L) {
            throw UnbalancedJournalException(totalDebit, totalCredit)
        }
        val normalizedLines = lines.map { it.copy(journalEntryId = entryId) }
        val entry = JournalEntry(
            id = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = referenceNumber,
            sourceType = sourceType,
            sourceId = sourceId,
            description = description,
            reversalOfEntryId = reversalOfEntryId,
            isReversed = false,
            createdAt = createdAt
        )
        return JournalEntryWithLines(entry = entry, lines = normalizedLines)
    }

    fun createChargeEntry(
        entryNumber: String,
        transactionDateIso: String,
        chargeId: String,
        chargeType: ChargeType,
        amountPoisha: Long,
        receivableAccountId: String,
        incomeAccountId: String,
        propertyId: String,
        unitId: String,
        tenantId: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Charge amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = chargeId.take(8).uppercase(),
            sourceType = "CHARGE",
            sourceId = chargeId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = receivableAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = incomeAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        )
    }

    fun createChargeDiscountOrWaiverEntry(
        entryNumber: String,
        transactionDateIso: String,
        adjustmentId: String,
        amountPoisha: Long,
        incomeAccountId: String,
        receivableAccountId: String,
        propertyId: String,
        unitId: String,
        tenantId: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Adjustment amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = adjustmentId.take(8).uppercase(),
            sourceType = "CHARGE_ADJUSTMENT",
            sourceId = adjustmentId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = incomeAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = receivableAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        )
    }

    fun createPaymentEntry(
        entryNumber: String,
        transactionDateIso: String,
        paymentId: String,
        receiptNumber: String,
        cashOrBankAccountId: String,
        receivableAccountId: String,
        advanceLiabilityAccountId: String,
        totalAmountPoisha: Long,
        allocatedToReceivablePoisha: Long,
        advanceCreditPoisha: Long,
        propertyId: String?,
        unitId: String?,
        tenantId: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (totalAmountPoisha <= 0L) throw ValidationException("Payment amount must be positive")
        if (allocatedToReceivablePoisha + advanceCreditPoisha != totalAmountPoisha) {
            throw ValidationException("Allocated + advance must equal total payment amount")
        }
        val entryId = UUID.randomUUID().toString()
        val lines = mutableListOf(
            JournalLine(
                id = UUID.randomUUID().toString(),
                journalEntryId = entryId,
                accountId = cashOrBankAccountId,
                propertyId = propertyId,
                unitId = unitId,
                tenantId = tenantId,
                debitPoisha = totalAmountPoisha,
                creditPoisha = 0L,
                memo = description
            )
        )
        if (allocatedToReceivablePoisha > 0L) {
            lines.add(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = receivableAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = allocatedToReceivablePoisha,
                    memo = "Payment applied to receivables"
                )
            )
        }
        if (advanceCreditPoisha > 0L) {
            lines.add(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = advanceLiabilityAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = advanceCreditPoisha,
                    memo = "Unallocated advance held as liability"
                )
            )
        }
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = receiptNumber,
            sourceType = "PAYMENT",
            sourceId = paymentId,
            description = description,
            createdAt = createdAt,
            lines = lines
        )
    }

    fun createAdvanceApplicationEntry(
        entryNumber: String,
        transactionDateIso: String,
        sourceId: String,
        advanceLiabilityAccountId: String,
        receivableAccountId: String,
        amountPoisha: Long,
        propertyId: String?,
        unitId: String?,
        tenantId: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Advance adjustment amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = sourceId.take(8).uppercase(),
            sourceType = "ADVANCE_ADJUSTMENT",
            sourceId = sourceId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = advanceLiabilityAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = receivableAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        )
    }

    fun createDepositReceiveEntry(
        entryNumber: String,
        transactionDateIso: String,
        txId: String,
        cashOrBankAccountId: String,
        depositLiabilityAccountId: String,
        amountPoisha: Long,
        propertyId: String?,
        unitId: String?,
        tenantId: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Deposit amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = txId.take(8).uppercase(),
            sourceType = "DEPOSIT_RECEIVE",
            sourceId = txId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = cashOrBankAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = depositLiabilityAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        )
    }

    fun createDepositRefundEntry(
        entryNumber: String,
        transactionDateIso: String,
        txId: String,
        depositLiabilityAccountId: String,
        cashOrBankAccountId: String,
        amountPoisha: Long,
        propertyId: String?,
        unitId: String?,
        tenantId: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Refund amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = txId.take(8).uppercase(),
            sourceType = "DEPOSIT_REFUND",
            sourceId = txId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = depositLiabilityAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = cashOrBankAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        )
    }

    fun createDepositSettlementEntry(
        entryNumber: String,
        transactionDateIso: String,
        txId: String,
        depositLiabilityAccountId: String,
        targetCreditAccountId: String,
        amountPoisha: Long,
        propertyId: String?,
        unitId: String?,
        tenantId: String,
        sourceType: String,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Deposit settlement amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryId.take(8),
            transactionDateIso = transactionDateIso,
            referenceNumber = txId.take(8).uppercase(),
            sourceType = sourceType,
            sourceId = txId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = depositLiabilityAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = targetCreditAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = tenantId,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        ).let { built -> built.copy(entry = built.entry.copy(entryNumber = entryNumber)) }
    }

    fun createExpenseEntry(
        entryNumber: String,
        transactionDateIso: String,
        expenseId: String,
        expenseAccountId: String,
        cashOrBankAccountId: String,
        amountPoisha: Long,
        propertyId: String?,
        unitId: String?,
        description: String,
        createdAt: Long
    ): JournalEntryWithLines {
        if (amountPoisha <= 0L) throw ValidationException("Expense amount must be positive")
        val entryId = UUID.randomUUID().toString()
        return buildAndValidateEntry(
            entryId = entryId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = expenseId.take(8).uppercase(),
            sourceType = "EXPENSE",
            sourceId = expenseId,
            description = description,
            createdAt = createdAt,
            lines = listOf(
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = expenseAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = null,
                    debitPoisha = amountPoisha,
                    creditPoisha = 0L,
                    memo = description
                ),
                JournalLine(
                    id = UUID.randomUUID().toString(),
                    journalEntryId = entryId,
                    accountId = cashOrBankAccountId,
                    propertyId = propertyId,
                    unitId = unitId,
                    tenantId = null,
                    debitPoisha = 0L,
                    creditPoisha = amountPoisha,
                    memo = description
                )
            )
        )
    }

    fun createReversalEntry(
        original: JournalEntryWithLines,
        entryNumber: String,
        transactionDateIso: String,
        reason: String,
        createdAt: Long
    ): JournalEntryWithLines {
        val reversalId = UUID.randomUUID().toString()
        val reversedLines = original.lines.map { line ->
            JournalLine(
                id = UUID.randomUUID().toString(),
                journalEntryId = reversalId,
                accountId = line.accountId,
                propertyId = line.propertyId,
                unitId = line.unitId,
                tenantId = line.tenantId,
                debitPoisha = line.creditPoisha,
                creditPoisha = line.debitPoisha,
                memo = "Reversal: ${line.memo}"
            )
        }
        return buildAndValidateEntry(
            entryId = reversalId,
            entryNumber = entryNumber,
            transactionDateIso = transactionDateIso,
            referenceNumber = "REV-${original.entry.entryNumber}",
            sourceType = "REVERSAL_${original.entry.sourceType}",
            sourceId = original.entry.sourceId,
            description = "Reversal of ${original.entry.entryNumber}: $reason",
            reversalOfEntryId = original.entry.id,
            createdAt = createdAt,
            lines = reversedLines
        )
    }

    fun computeAccountBalance(account: Account, lines: List<JournalLine>): Long {
        val accountLines = lines.filter { it.accountId == account.id }
        val debit = accountLines.sumOf { it.debitPoisha }
        val credit = accountLines.sumOf { it.creditPoisha }
        return when (account.normalBalance) {
            NormalBalance.DEBIT -> debit - credit
            NormalBalance.CREDIT -> credit - debit
        }
    }

    fun computeTrialBalance(
        accounts: List<Account>,
        allLines: List<JournalLine>
    ): TrialBalanceReport {
        val byAccount = allLines.groupBy { it.accountId }
        val rows = accounts.map { account ->
            val lines = byAccount[account.id].orEmpty()
            val debit = lines.sumOf { it.debitPoisha }
            val credit = lines.sumOf { it.creditPoisha }
            val net = when (account.normalBalance) {
                NormalBalance.DEBIT -> debit - credit
                NormalBalance.CREDIT -> credit - debit
            }
            AccountBalanceRow(
                account = account,
                totalDebitPoisha = debit,
                totalCreditPoisha = credit,
                netBalancePoisha = net
            )
        }
        return TrialBalanceReport(
            rows = rows,
            totalDebitPoisha = rows.sumOf { it.totalDebitPoisha },
            totalCreditPoisha = rows.sumOf { it.totalCreditPoisha }
        )
    }

    fun computeTenantAdvanceBalance(
        advanceAccountId: String,
        tenantLines: List<JournalLine>
    ): Long {
        val advLines = tenantLines.filter { it.accountId == advanceAccountId }
        val credit = advLines.sumOf { it.creditPoisha }
        val debit = advLines.sumOf { it.debitPoisha }
        return (credit - debit).coerceAtLeast(0L)
    }

    fun computeNetIncomeFromLines(
        accountsById: Map<String, Account>,
        lines: List<JournalLine>
    ): Long {
        var income = 0L
        var expense = 0L
        for (line in lines) {
            val acc = accountsById[line.accountId] ?: continue
            when (acc.accountType) {
                AccountType.INCOME -> income += (line.creditPoisha - line.debitPoisha)
                AccountType.EXPENSE -> expense += (line.debitPoisha - line.creditPoisha)
                else -> Unit
            }
        }
        return income - expense
    }
}
