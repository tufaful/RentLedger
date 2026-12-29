package com.example.data.voucher

import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.database.RentLedgerDatabase
import com.example.domain.model.ChargeType
import com.example.domain.model.DepositTxType
import com.example.domain.model.TransactionVoucher
import com.example.domain.model.VoucherDetailRow
import com.example.domain.model.VoucherDirection
import com.example.domain.model.VoucherJournalLine
import com.example.domain.model.VoucherKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TransactionVoucherResolver(
    private val databaseProvider: () -> RentLedgerDatabase
) {

    suspend fun resolveByJournalEntryId(
        journalEntryId: String,
        bengaliNumerals: Boolean = false,
        isBengali: Boolean = LocalizationHelper.isSystemBengali()
    ): TransactionVoucher? = withContext(Dispatchers.IO) {
        val db = databaseProvider()
        val accountingDao = db.accountingDao()
        val paymentDepositDao = db.paymentDepositDao()
        val billingDao = db.billingDao()
        val propertyUnitDao = db.propertyUnitDao()
        val tenantDao = db.tenantTenancyDao()

        val entry = accountingDao.getJournalEntryById(journalEntryId) ?: return@withContext null
        val lines = accountingDao.getLinesForEntry(journalEntryId)
        val accountsById = accountingDao.getAllAccounts().associateBy { it.id }
        val owner = propertyUnitDao.getOwnerProfile()

        val isReversal = entry.reversalOfEntryId != null
        val originalEntry = entry.reversalOfEntryId?.let { accountingDao.getJournalEntryById(it) }
        val effectiveSourceType = originalEntry?.sourceType ?: entry.sourceType
        val effectiveSourceId = originalEntry?.sourceId ?: entry.sourceId

        val journalLines = lines.map { line ->
            val acc = accountsById[line.accountId]
            VoucherJournalLine(
                accountCode = acc?.code ?: "",
                accountName = acc?.name ?: line.accountId,
                debitPoisha = line.debitPoisha,
                creditPoisha = line.creditPoisha,
                memo = line.memo
            )
        }
        val totalDebit = journalLines.sumOf { it.debitPoisha }
        val totalCredit = journalLines.sumOf { it.creditPoisha }

        var propertyId = lines.firstOrNull { !it.propertyId.isNullOrBlank() }?.propertyId
        var unitId = lines.firstOrNull { !it.unitId.isNullOrBlank() }?.unitId
        var tenantId = lines.firstOrNull { !it.tenantId.isNullOrBlank() }?.tenantId

        val metaRows = mutableListOf<VoucherDetailRow>()
        val breakdownRows = mutableListOf<VoucherDetailRow>()

        var kind = VoucherKind.JOURNAL_VOUCHER
        var direction = VoucherDirection.NEUTRAL
        var titleEn = "Journal Voucher"
        var titleBn = "জার্নাল ভাউচার"
        var statusLabel = when {
            isReversal -> "REVERSAL"
            entry.isReversed -> "REVERSED"
            else -> "POSTED"
        }
        var docNumber = entry.entryNumber
        var amountPoisha = totalDebit
        var paymentMethod: String? = null
        var refNumber: String? = null
        var notes: String? = null

        when (effectiveSourceType) {
            "PAYMENT" -> {
                kind = VoucherKind.PAYMENT_RECEIPT
                direction = if (isReversal) VoucherDirection.OUTFLOW else VoucherDirection.INFLOW
                titleEn = if (isReversal) "Payment Reversal Receipt" else "Payment Receipt Issued"
                titleBn = if (isReversal) "পেমেন্ট রিভার্সাল রসিদ" else "পেমেন্ট রসিদ ইস্যু হয়েছে"

                val payment = paymentDepositDao.getPaymentById(effectiveSourceId)
                if (payment != null) {
                    docNumber = payment.receiptNumber
                    amountPoisha = payment.totalAmountPoisha
                    paymentMethod = payment.paymentMethodCode
                    refNumber = payment.referenceNumber.trim().takeIf { it.isNotBlank() && it != docNumber }
                    notes = payment.notes.ifBlank { null }
                    tenantId = tenantId ?: payment.tenantId
                    if (!isReversal) {
                        statusLabel = payment.status
                    }
                    metaRows += VoucherDetailRow("Receipt No", "রসিদ নং", payment.receiptNumber)
                    breakdownRows += VoucherDetailRow(
                        "Applied to Charges",
                        "বিলের বিপরীতে সমন্বয়",
                        MoneyFormatter.formatBdt(payment.allocatedAmountPoisha, bengaliNumerals = bengaliNumerals)
                    )
                    val allocations = paymentDepositDao.getAllocationsForPayment(payment.id)
                    allocations.forEach { alloc ->
                        val ch = billingDao.getChargeById(alloc.chargeId)
                        if (ch != null) {
                            propertyId = propertyId ?: ch.propertyId
                            unitId = unitId ?: ch.unitId
                            breakdownRows += VoucherDetailRow(
                                labelEn = "  • ${ch.description}",
                                labelBn = "  • ${ch.description}",
                                value = MoneyFormatter.formatBdt(alloc.allocatedAmountPoisha, bengaliNumerals = bengaliNumerals)
                            )
                        }
                    }
                    if (payment.advanceAmountPoisha > 0L) {
                        breakdownRows += VoucherDetailRow(
                            "Booked to Advance",
                            "অগ্রিম হিসেবে জমা",
                            MoneyFormatter.formatBdt(payment.advanceAmountPoisha, bengaliNumerals = bengaliNumerals)
                        )
                    }
                }
            }

            "EXPENSE" -> {
                kind = VoucherKind.EXPENSE_VOUCHER
                direction = if (isReversal) VoucherDirection.INFLOW else VoucherDirection.OUTFLOW
                docNumber = "EXP-${entry.entryNumber.removePrefix("JE-")}"
                titleEn = if (isReversal) "Expense Reversal Voucher" else "Expense Voucher"
                titleBn = if (isReversal) "খরচ রিভার্সাল ভাউচার" else "খরচের ভাউচার"

                val expense = accountingDao.getExpenseById(effectiveSourceId)
                if (expense != null) {
                    val category = accountingDao.getExpenseCategoryById(expense.categoryId)
                    amountPoisha = expense.amountPoisha
                    paymentMethod = expense.paymentMethodCode
                    notes = expense.notes.ifBlank { null }
                    propertyId = propertyId ?: expense.propertyId
                    unitId = unitId ?: expense.unitId
                    if (!isReversal) {
                        statusLabel = expense.status
                    }
                    metaRows += VoucherDetailRow("Expense Title", "খরচের বিবরণ", expense.title)
                    if (category != null) {
                        metaRows += VoucherDetailRow(
                            "Category",
                            "খরচের খাত",
                            LocalizationHelper.expenseCategoryByCodeOrName(category.code, category.name, isBengali)
                        )
                    }
                    if (expense.receiptAttachmentId != null) {
                        breakdownRows += VoucherDetailRow(
                            "Receipt Photo",
                            "রসিদের ছবি",
                            if (isBengali) "সংযুক্ত" else "Attached"
                        )
                    }
                    breakdownRows += VoucherDetailRow(
                        "Expense Amount",
                        "মোট খরচ",
                        MoneyFormatter.formatBdt(expense.amountPoisha, bengaliNumerals = bengaliNumerals)
                    )
                }
            }

            "DEPOSIT_RECEIVE", "DEPOSIT_REFUND", "DEPOSIT_APPLY", "DEPOSIT_DEDUCT" -> {
                kind = VoucherKind.DEPOSIT_VOUCHER
                docNumber = "DEP-${entry.entryNumber.removePrefix("JE-")}"
                direction = when (effectiveSourceType) {
                    "DEPOSIT_RECEIVE" -> if (isReversal) VoucherDirection.OUTFLOW else VoucherDirection.INFLOW
                    "DEPOSIT_REFUND" -> if (isReversal) VoucherDirection.INFLOW else VoucherDirection.OUTFLOW
                    else -> VoucherDirection.NEUTRAL
                }
                titleEn = when {
                    isReversal -> "Deposit Reversal Voucher"
                    effectiveSourceType == "DEPOSIT_RECEIVE" -> "Security Deposit Receipt"
                    effectiveSourceType == "DEPOSIT_REFUND" -> "Security Deposit Refund Voucher"
                    effectiveSourceType == "DEPOSIT_APPLY" -> "Deposit Adjustment Voucher"
                    else -> "Deposit Deduction Voucher"
                }
                titleBn = when {
                    isReversal -> "জামানত রিভার্সাল ভাউচার"
                    effectiveSourceType == "DEPOSIT_RECEIVE" -> "জামানত গ্রহণের রসিদ"
                    effectiveSourceType == "DEPOSIT_REFUND" -> "জামানত ফেরতের ভাউচার"
                    effectiveSourceType == "DEPOSIT_APPLY" -> "জামানত বিল সমন্বয় ভাউচার"
                    else -> "জামানত কর্তন ভাউচার"
                }

                val depositTx = paymentDepositDao.getDepositTransactionById(effectiveSourceId)
                if (depositTx != null) {
                    amountPoisha = depositTx.amountPoisha
                    paymentMethod = depositTx.paymentMethodCode
                    val depositAcc = paymentDepositDao.getDepositById(depositTx.depositId)
                    if (depositAcc != null) {
                        tenantId = tenantId ?: depositAcc.tenantId
                        val tenancy = tenantDao.getTenancyById(depositAcc.tenancyId)
                        if (tenancy != null && unitId == null) {
                            unitId = tenancy.unitId
                        }
                        val depositTxLabel = runCatching {
                            DepositTxType.valueOf(depositTx.transactionType)
                        }.getOrNull()?.let { LocalizationHelper.depositTxLabel(it, isBengali) }
                            ?: depositTx.transactionType.replace("_", " ")
                        metaRows += VoucherDetailRow(
                            "Transaction Type",
                            "লেনদেনের ধরন",
                            depositTxLabel
                        )
                        breakdownRows += VoucherDetailRow(
                            "Current Held Deposit",
                            "বর্তমান জমাকৃত জামানত",
                            MoneyFormatter.formatBdt(depositAcc.heldBalancePoisha, bengaliNumerals = bengaliNumerals)
                        )
                        breakdownRows += VoucherDetailRow(
                            "Required Deposit",
                            "নির্ধারিত জামানত",
                            MoneyFormatter.formatBdt(depositAcc.requiredAmountPoisha, bengaliNumerals = bengaliNumerals)
                        )
                    }
                    depositTx.chargeId?.let { chId ->
                        val ch = billingDao.getChargeById(chId)
                        if (ch != null) {
                            breakdownRows += VoucherDetailRow("Applied Charge", "সমন্বয়কৃত বিল", ch.description)
                        }
                    }
                }
            }

            "CHARGE" -> {
                kind = VoucherKind.BILL_INVOICE
                direction = VoucherDirection.NEUTRAL
                docNumber = "BILL-${entry.entryNumber.removePrefix("JE-")}"
                titleEn = if (isReversal) "Bill Reversal Voucher" else "Rent / Utility Bill"
                titleBn = if (isReversal) "বিল রিভার্সাল ভাউচার" else "ভাড়া / ইউটিলিটি বিল"

                val charge = billingDao.getChargeById(effectiveSourceId)
                if (charge != null) {
                    amountPoisha = charge.netAmountPoisha
                    propertyId = propertyId ?: charge.propertyId
                    unitId = unitId ?: charge.unitId
                    tenantId = tenantId ?: charge.tenantId
                    if (!isReversal) {
                        statusLabel = charge.status
                    }
                    metaRows += VoucherDetailRow("Billing Month", "বিলিং মাস", DateUtil.formatMonthYear(charge.billingMonth, isBengali = isBengali, bengaliNumerals = bengaliNumerals))
                    val cTypeLabel = runCatching {
                        ChargeType.valueOf(charge.chargeType)
                    }.getOrNull()?.let { LocalizationHelper.chargeTypeLabel(it, isBengali) }
                        ?: charge.chargeType.replace("_", " ")
                    metaRows += VoucherDetailRow("Charge Type", "বিলের ধরন", cTypeLabel)
                    metaRows += VoucherDetailRow("Due Date", "পরিশোধের শেষ তারিখ", DateUtil.formatDisplayDate(charge.dueDateIso, isBengali = isBengali, bengaliNumerals = bengaliNumerals))

                    breakdownRows += VoucherDetailRow(
                        "Gross Billed",
                        "মোট ধার্যকৃত বিল",
                        MoneyFormatter.formatBdt(charge.grossAmountPoisha, bengaliNumerals = bengaliNumerals)
                    )
                    if (charge.adjustmentPoisha > 0L) {
                        breakdownRows += VoucherDetailRow(
                            "Discount / Waiver",
                            "ছাড় / মওকুফ",
                            "-${MoneyFormatter.formatBdt(charge.adjustmentPoisha, bengaliNumerals = bengaliNumerals)}"
                        )
                    }
                    breakdownRows += VoucherDetailRow(
                        "Net Payable",
                        "নিট প্রদেয়",
                        MoneyFormatter.formatBdt(charge.netAmountPoisha, bengaliNumerals = bengaliNumerals)
                    )
                    breakdownRows += VoucherDetailRow(
                        "Paid So Far",
                        "পরিশোধিত",
                        MoneyFormatter.formatBdt(charge.paidAmountPoisha, bengaliNumerals = bengaliNumerals)
                    )
                    breakdownRows += VoucherDetailRow(
                        "Remaining Due",
                        "বকেয়া",
                        MoneyFormatter.formatBdt((charge.netAmountPoisha - charge.paidAmountPoisha).coerceAtLeast(0L), bengaliNumerals = bengaliNumerals)
                    )

                    val reading = billingDao.getReadingForCharge(charge.id)
                    if (reading != null) {
                        val unitWord = if (isBengali) "ইউনিট" else "units"
                        breakdownRows += VoucherDetailRow(
                            "Meter Reading",
                            "মিটার রিডিং",
                            "${reading.previousReading} -> ${reading.currentReading} (${reading.consumption} $unitWord @ ${MoneyFormatter.formatBdt(reading.ratePoishaPerUnit, bengaliNumerals = bengaliNumerals)})"
                        )
                    }
                }
            }

            "CHARGE_ADJUSTMENT" -> {
                kind = VoucherKind.ADJUSTMENT_VOUCHER
                direction = VoucherDirection.NEUTRAL
                docNumber = "ADJ-${entry.entryNumber.removePrefix("JE-")}"
                titleEn = "Discount / Waiver Voucher"
                titleBn = "ছাড় / মওকুফ ভাউচার"

                val adj = billingDao.getChargeAdjustmentById(effectiveSourceId)
                if (adj != null) {
                    amountPoisha = adj.amountPoisha
                    notes = adj.reason.ifBlank { null }
                    val ch = billingDao.getChargeById(adj.chargeId)
                    val adjLabel = when (adj.adjustmentType.uppercase()) {
                        "DISCOUNT" -> if (isBengali) "ছাড়" else "Discount"
                        "WAIVER" -> if (isBengali) "মওকুফ" else "Waiver"
                        else -> adj.adjustmentType
                    }
                    metaRows += VoucherDetailRow("Adjustment Type", "সমন্বয়ের ধরন", adjLabel)
                    if (ch != null) {
                        propertyId = propertyId ?: ch.propertyId
                        unitId = unitId ?: ch.unitId
                        tenantId = tenantId ?: ch.tenantId
                        breakdownRows += VoucherDetailRow("Target Bill", "সংশ্লিষ্ট বিল", ch.description)
                        breakdownRows += VoucherDetailRow(
                            "Adjusted Amount",
                            "সমন্বিত পরিমাণ",
                            MoneyFormatter.formatBdt(adj.amountPoisha, bengaliNumerals = bengaliNumerals)
                        )
                        breakdownRows += VoucherDetailRow(
                            "Remaining Due",
                            "অবশিষ্ট বকেয়া",
                            MoneyFormatter.formatBdt((ch.netAmountPoisha - ch.paidAmountPoisha).coerceAtLeast(0L), bengaliNumerals = bengaliNumerals)
                        )
                    }
                }
            }

            "ADVANCE_ADJUSTMENT" -> {
                kind = VoucherKind.ADJUSTMENT_VOUCHER
                direction = VoucherDirection.NEUTRAL
                docNumber = "ADV-${entry.entryNumber.removePrefix("JE-")}"
                titleEn = "Advance Credit Applied"
                titleBn = "অগ্রিম সমন্বয় ভাউচার"
                breakdownRows += VoucherDetailRow(
                    "Advance Applied",
                    "অগ্রিম থেকে পরিশোধ",
                    MoneyFormatter.formatBdt(amountPoisha, bengaliNumerals = bengaliNumerals)
                )
            }
        }

        val unit = unitId?.let { propertyUnitDao.getUnitById(it) }
        if (propertyId == null && unit != null) {
            propertyId = unit.propertyId
        }
        val property = propertyId?.let { propertyUnitDao.getPropertyById(it) }
        val tenant = tenantId?.let { tenantDao.getTenantById(it) }

        val cleanDescription = if (isReversal) {
            entry.description
                .replace(Regex("""\bof\s+JE-[A-Za-z0-9-]+:?\s*"""), ": ")
                .trim()
                .trimEnd(':')
        } else {
            entry.description
        }

        TransactionVoucher(
            journalEntryId = entry.id,
            entryNumber = entry.entryNumber,
            documentNumber = docNumber,
            kind = kind,
            direction = direction,
            titleEn = titleEn,
            titleBn = titleBn,
            statusLabel = statusLabel,
            isReversed = entry.isReversed,
            isReversalEntry = isReversal,
            transactionDateIso = entry.transactionDateIso,
            amountPoisha = amountPoisha,
            description = cleanDescription,
            ownerBusinessName = owner?.businessName?.ifBlank { null } ?: if (isBengali) "রেন্টলেজার" else "RentLedger",
            ownerName = owner?.name?.ifBlank { null } ?: if (isBengali) "বাড়িওয়ালা" else "Landlord",
            ownerPhone = owner?.phone ?: "",
            ownerAddress = owner?.address ?: "",
            propertyName = property?.name,
            unitNumber = unit?.unitNumber,
            tenantName = tenant?.fullName,
            tenantMobile = tenant?.mobileNumber,
            paymentMethod = paymentMethod,
            referenceNumber = refNumber,
            notes = notes,
            metadataRows = metaRows,
            breakdownRows = breakdownRows,
            journalLines = journalLines,
            totalDebitPoisha = totalDebit,
            totalCreditPoisha = totalCredit
        )
    }
}
