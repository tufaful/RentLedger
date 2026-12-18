package com.example.domain.model

enum class VoucherKind {
    PAYMENT_RECEIPT,
    EXPENSE_VOUCHER,
    DEPOSIT_VOUCHER,
    BILL_INVOICE,
    ADJUSTMENT_VOUCHER,
    JOURNAL_VOUCHER
}

enum class VoucherDirection {
    INFLOW,
    OUTFLOW,
    NEUTRAL
}

data class VoucherDetailRow(
    val labelEn: String,
    val labelBn: String,
    val value: String
)

data class VoucherJournalLine(
    val accountCode: String,
    val accountName: String,
    val debitPoisha: Long,
    val creditPoisha: Long,
    val memo: String
)

data class TransactionVoucher(
    val journalEntryId: String,
    val entryNumber: String,
    val documentNumber: String,
    val kind: VoucherKind,
    val direction: VoucherDirection,
    val titleEn: String,
    val titleBn: String,
    val statusLabel: String,
    val isReversed: Boolean,
    val isReversalEntry: Boolean,
    val transactionDateIso: String,
    val amountPoisha: Long,
    val description: String,
    val ownerBusinessName: String,
    val ownerName: String,
    val ownerPhone: String,
    val ownerAddress: String,
    val propertyName: String?,
    val unitNumber: String?,
    val tenantName: String?,
    val tenantMobile: String?,
    val paymentMethod: String?,
    val referenceNumber: String?,
    val notes: String?,
    val metadataRows: List<VoucherDetailRow>,
    val breakdownRows: List<VoucherDetailRow>,
    val journalLines: List<VoucherJournalLine>,
    val totalDebitPoisha: Long,
    val totalCreditPoisha: Long
) {
    val isBalanced: Boolean
        get() = totalDebitPoisha == totalCreditPoisha && totalDebitPoisha > 0L
}
