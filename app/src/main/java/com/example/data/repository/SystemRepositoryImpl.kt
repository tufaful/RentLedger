package com.example.data.repository

import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.BackupHistoryEntity
import com.example.core.database.entity.ReminderEntity
import com.example.data.mapper.toDomain
import com.example.domain.model.AuditLog
import com.example.domain.model.BackupHistoryItem
import com.example.domain.model.Reminder
import com.example.domain.model.ReminderType
import com.example.domain.repository.SystemRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SystemRepositoryImpl(
    private val db: RentLedgerDatabase
) : SystemRepository {

    private val systemDao = db.systemDao()
    private val tenancyDao = db.tenantTenancyDao()
    private val billingDao = db.billingDao()
    private val unitDao = db.propertyUnitDao()

    override fun observeReminders(): Flow<List<Reminder>> =
        systemDao.observeActiveReminders().map { list -> list.map { it.toDomain() } }

    override suspend fun refreshAutomatedReminders(todayIso: String) {
        val isBn = LocalizationHelper.isSystemBengali()
        refreshAutomatedReminders(todayIso = todayIso, isBengali = isBn, bengaliNumerals = isBn)
    }

    override suspend fun refreshAutomatedReminders(
        todayIso: String,
        isBengali: Boolean,
        bengaliNumerals: Boolean
    ) {
        val now = System.currentTimeMillis()
        val billingMonth = todayIso.take(7)
        val activeTenancies = tenancyDao.getActiveTenancies()
        val units = unitDao.observeAllUnits().first().associateBy { it.id }
        val tenants = tenancyDao.observeAllTenants().first().associateBy { it.id }
        val charges = billingDao.observeAllCharges().first()

        val activeAutomatedIds = mutableSetOf<String>()

        suspend fun upsertAutomatedReminder(reminder: ReminderEntity) {
            activeAutomatedIds += reminder.id
            val existing = systemDao.getReminderById(reminder.id)
            if (existing != null) {
                // Preserve user's dismissed/completed choice while refreshing localized message & totals.
                systemDao.insertReminder(
                    reminder.copy(
                        isCompleted = existing.isCompleted,
                        isDismissed = existing.isDismissed,
                        createdAt = existing.createdAt
                    )
                )
            } else {
                systemDao.insertReminder(reminder)
            }
        }

        // 1. Overdue rent charges
        val overdueByTenant = charges.filter {
            it.status in listOf("UNPAID", "PARTIAL") &&
                it.dueDateIso < todayIso &&
                (it.netAmountPoisha - it.paidAmountPoisha) > 0L
        }.groupBy { it.tenantId }

        for ((tenantId, overdueList) in overdueByTenant) {
            val totalDue = overdueList.sumOf { (it.netAmountPoisha - it.paidAmountPoisha).coerceAtLeast(0L) }
            val tenantName = tenants[tenantId]?.fullName ?: if (isBengali) "ভাড়াটিয়া" else "Tenant"
            val countStr = LocalizationHelper.toDisplayDigits(overdueList.size.toString(), bengaliNumerals)
            val amtStr = MoneyFormatter.formatBdt(totalDue, bengaliNumerals = bengaliNumerals)
            upsertAutomatedReminder(
                ReminderEntity(
                    id = "rem_due_$tenantId",
                    reminderType = ReminderType.DUE.name,
                    title = if (isBengali) "বকেয়া ব্যালেন্স • $tenantName" else "Overdue Balance • $tenantName",
                    message = if (isBengali) {
                        "${countStr}টি চার্জে $amtStr বকেয়া রয়েছে।"
                    } else {
                        "$amtStr overdue across $countStr charge(s)."
                    },
                    targetDateIso = overdueList.minOf { it.dueDateIso },
                    tenancyId = overdueList.firstOrNull()?.tenancyId,
                    propertyId = overdueList.firstOrNull()?.propertyId,
                    isCompleted = false,
                    isDismissed = false,
                    createdAt = now
                )
            )
        }

        // 2. Monthly rent generation reminder if active tenancies have no rent charge this month
        val unbilledCount = activeTenancies.count { t ->
            t.startDateIso.take(7) <= billingMonth &&
                charges.none {
                    it.tenancyId == t.id &&
                        it.billingMonth == billingMonth &&
                        it.chargeKey == "RENT" &&
                        it.status != "REVERSED"
                }
        }
        if (unbilledCount > 0) {
            val monthStr = DateUtil.formatMonthYear(
                billingMonth,
                short = true,
                isBengali = isBengali,
                bengaliNumerals = bengaliNumerals
            )
            val countStr = LocalizationHelper.toDisplayDigits(unbilledCount.toString(), bengaliNumerals)
            upsertAutomatedReminder(
                ReminderEntity(
                    id = "rem_monthly_$billingMonth",
                    reminderType = ReminderType.MONTHLY_RENT.name,
                    title = if (isBengali) "$monthStr ভাড়া বিল তৈরি করুন" else "Generate $monthStr Rent",
                    message = if (isBengali) {
                        "${countStr}টি সক্রিয় ভাড়া চুক্তির বিল এখনো তৈরি হয়নি।"
                    } else {
                        "$countStr active tenancy(ies) pending rent generation."
                    },
                    targetDateIso = "$billingMonth-01",
                    tenancyId = null,
                    propertyId = null,
                    isCompleted = false,
                    isDismissed = false,
                    createdAt = now
                )
            )
        }

        // 3. Agreement expiration within 30 days
        for (tenancy in activeTenancies) {
            val endIso = tenancy.endDateIso ?: continue
            val days = DateUtil.daysBetween(todayIso, endIso) ?: continue
            if (days in 0..30) {
                val unit = units[tenancy.unitId]
                val tenant = tenants[tenancy.tenantId]
                val unitNo = unit?.unitNumber ?: ""
                val tenantName = tenant?.fullName ?: if (isBengali) "ভাড়াটিয়া" else "Tenant"
                val daysStr = LocalizationHelper.toDisplayDigits(days.toString(), bengaliNumerals)
                val endDisplay = DateUtil.formatDisplayDate(
                    endIso,
                    isBengali = isBengali,
                    bengaliNumerals = bengaliNumerals
                )
                upsertAutomatedReminder(
                    ReminderEntity(
                        id = "rem_exp_${tenancy.id}",
                        reminderType = ReminderType.AGREEMENT_EXPIRY.name,
                        title = if (isBengali) "চুক্তির মেয়াদ শেষ হচ্ছে • ইউনিট $unitNo" else "Agreement Expiring • Unit $unitNo",
                        message = if (isBengali) {
                            "$tenantName-এর চুক্তি $daysStr দিনের মধ্যে শেষ হবে ($endDisplay)।"
                        } else {
                            "$tenantName lease ends in $daysStr day(s) ($endDisplay)."
                        },
                        targetDateIso = endIso,
                        tenancyId = tenancy.id,
                        propertyId = unit?.propertyId,
                        isCompleted = false,
                        isDismissed = false,
                        createdAt = now
                    )
                )
            }
        }

        // 4. Remove stale automated reminders whose condition is now resolved
        val allExisting = systemDao.getAllReminders()
        for (existing in allExisting) {
            val isAutomated = existing.id.startsWith("rem_due_") ||
                existing.id.startsWith("rem_monthly_") ||
                existing.id.startsWith("rem_exp_")
            if (isAutomated && existing.id !in activeAutomatedIds) {
                systemDao.deleteReminderById(existing.id)
            }
        }
    }

    override suspend fun markReminderCompleted(id: String) {
        systemDao.markReminderCompleted(id)
    }

    override suspend fun dismissReminder(id: String) {
        systemDao.dismissReminder(id)
    }

    override fun observeAuditLogs(): Flow<List<AuditLog>> {
        val minCreatedAt = System.currentTimeMillis() - JournalPersistenceHelper.AUDIT_RETENTION_MS
        return systemDao.observeAuditLogs(
            minCreatedAt = minCreatedAt,
            limit = JournalPersistenceHelper.AUDIT_MAX_LOGS
        ).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun pruneAuditLogs(nowMillis: Long) {
        systemDao.deleteExpiredAuditLogs(nowMillis - JournalPersistenceHelper.AUDIT_RETENTION_MS)
        systemDao.trimAuditLogsToMax(JournalPersistenceHelper.AUDIT_MAX_LOGS)
    }

    override fun observeBackupHistory(): Flow<List<BackupHistoryItem>> =
        systemDao.observeBackupHistory().map { list -> list.map { it.toDomain() } }

    override suspend fun recordBackupHistory(item: BackupHistoryItem) {
        systemDao.insertBackupHistory(
            BackupHistoryEntity(
                id = item.id,
                fileName = item.fileName,
                formatVersion = item.formatVersion,
                schemaVersion = item.schemaVersion,
                checksumSha256 = item.checksumSha256,
                sizeBytes = item.sizeBytes,
                operationType = item.operationType,
                status = item.status,
                createdAt = item.createdAt
            )
        )
    }
}
