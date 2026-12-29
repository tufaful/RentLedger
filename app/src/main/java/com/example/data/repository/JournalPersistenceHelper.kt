package com.example.data.repository

import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.AccountEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.ValidationException
import java.util.Locale
import java.util.UUID

class JournalPersistenceHelper(private val db: RentLedgerDatabase) {

    private val accountingDao = db.accountingDao()
    private val systemDao = db.systemDao()

    suspend fun nextEntryNumber(transactionDateIso: String): String {
        val count = accountingDao.countJournalEntries() + 1L
        val year = transactionDateIso.take(4).ifBlank { DateUtil.currentYear().toString() }
        return "JE-$year-%04d".format(Locale.US, count)
    }

    suspend fun requireAccountByCode(code: String): AccountEntity {
        return accountingDao.getAccountByCode(code)
            ?: throw ValidationException("System account $code is missing from chart of accounts")
    }

    suspend fun persistJournalEntry(entryWithLines: JournalEntryWithLines) {
        AccountingEngine.buildAndValidateEntry(
            entryId = entryWithLines.entry.id,
            entryNumber = entryWithLines.entry.entryNumber,
            transactionDateIso = entryWithLines.entry.transactionDateIso,
            referenceNumber = entryWithLines.entry.referenceNumber,
            sourceType = entryWithLines.entry.sourceType,
            sourceId = entryWithLines.entry.sourceId,
            description = entryWithLines.entry.description,
            reversalOfEntryId = entryWithLines.entry.reversalOfEntryId,
            createdAt = entryWithLines.entry.createdAt,
            lines = entryWithLines.lines
        )
        accountingDao.insertJournalEntry(entryWithLines.entry.toEntity())
        accountingDao.insertJournalLines(entryWithLines.lines.map { it.toEntity() })
    }

    suspend fun reverseJournalEntry(
        originalEntryId: String,
        transactionDateIso: String,
        reason: String,
        now: Long = System.currentTimeMillis()
    ): JournalEntryWithLines {
        val originalEntity = accountingDao.getJournalEntryById(originalEntryId)
            ?: throw ValidationException("Journal entry $originalEntryId not found")
        if (originalEntity.isReversed) {
            throw ValidationException("Journal entry ${originalEntity.entryNumber} is already reversed")
        }
        val originalLines = accountingDao.getLinesForEntry(originalEntryId).map { it.toDomain() }
        val reversal = AccountingEngine.createReversalEntry(
            original = JournalEntryWithLines(originalEntity.toDomain(), originalLines),
            entryNumber = nextEntryNumber(transactionDateIso),
            transactionDateIso = transactionDateIso,
            reason = reason,
            createdAt = now
        )
        accountingDao.markJournalEntryReversed(originalEntryId)
        persistJournalEntry(reversal)
        return reversal
    }

    suspend fun logAudit(action: String, entityType: String, entityId: String, details: String) {
        val now = System.currentTimeMillis()
        val safeDetails = details.replace("\"", "'")
        systemDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                action = action,
                entityType = entityType,
                entityId = entityId,
                detailsJson = """{"summary":"$safeDetails"}""",
                createdAt = now
            )
        )
        systemDao.deleteExpiredAuditLogs(now - AUDIT_RETENTION_MS)
        systemDao.trimAuditLogsToMax(AUDIT_MAX_LOGS)
    }

    companion object {
        const val AUDIT_RETENTION_DAYS = 7L
        const val AUDIT_RETENTION_MS = AUDIT_RETENTION_DAYS * 24L * 60L * 60L * 1000L
        const val AUDIT_MAX_LOGS = 100
    }
}
