package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.ChargeAdjustmentEntity
import com.example.core.database.entity.ChargeEntity
import com.example.core.database.entity.UtilityMeterEntity
import com.example.core.database.entity.UtilityReadingEntity
import com.example.core.database.entity.UtilityTypeEntity
import com.example.data.mapper.toDomain
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.AdjustmentType
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.DuplicateBillingException
import com.example.domain.model.TenancyStatus
import com.example.domain.model.UtilityBillingMode
import com.example.domain.model.UtilityMeter
import com.example.domain.model.UtilityReading
import com.example.domain.model.UtilityType
import com.example.domain.model.ValidationException
import com.example.domain.repository.BillingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class BillingRepositoryImpl(
    private val db: RentLedgerDatabase,
    private val helper: JournalPersistenceHelper
) : BillingRepository {

    private val dao = db.billingDao()
    private val tenancyDao = db.tenantTenancyDao()
    private val unitDao = db.propertyUnitDao()

    override fun observeUtilityTypes(): Flow<List<UtilityType>> =
        dao.observeUtilityTypes().map { list -> list.map { it.toDomain() } }

    override suspend fun addUtilityType(
        name: String,
        category: ChargeType,
        billingMode: UtilityBillingMode,
        defaultRatePoishaPerUnit: Long,
        unitLabel: String
    ): UtilityType {
        val cleanName = name.trim()
        if (cleanName.isBlank()) throw ValidationException("Utility name is required")
        if (defaultRatePoishaPerUnit < 0L) throw ValidationException("Rate cannot be negative")
        val now = System.currentTimeMillis()
        val entity = UtilityTypeEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            category = category.name,
            billingMode = billingMode.name,
            defaultRatePoishaPerUnit = defaultRatePoishaPerUnit,
            unitLabel = unitLabel.trim().ifBlank { "unit" },
            isActive = true,
            createdAt = now
        )
        dao.insertUtilityType(entity)
        return entity.toDomain()
    }

    override fun observeAllActiveMeters(): Flow<List<UtilityMeter>> =
        dao.observeAllActiveMeters().map { list -> list.map { it.toDomain() } }

    override fun observeMetersForUnit(unitId: String): Flow<List<UtilityMeter>> =
        dao.observeMetersForUnit(unitId).map { list -> list.map { it.toDomain() } }

    override suspend fun saveUtilityMeter(
        unitId: String,
        utilityTypeId: String,
        meterNumber: String,
        ratePoishaPerUnit: Long
    ): UtilityMeter {
        if (ratePoishaPerUnit <= 0L) throw ValidationException("Utility rate must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val existing = dao.getMeter(unitId, utilityTypeId)
            val entity = UtilityMeterEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                unitId = unitId,
                utilityTypeId = utilityTypeId,
                meterNumber = meterNumber.trim().ifBlank { "M-${unitId.take(4)}" },
                ratePoishaPerUnit = ratePoishaPerUnit,
                isActive = true,
                createdAt = existing?.createdAt ?: now
            )
            if (existing == null) dao.insertMeter(entity) else dao.updateMeter(entity)
            entity.toDomain()
        }
    }

    override suspend fun saveUtilityMeterWithOpeningReading(
        unitId: String,
        utilityTypeId: String,
        meterNumber: String,
        ratePoishaPerUnit: Long,
        openingReading: Long?,
        baselineMonth: String
    ): UtilityMeter {
        return db.withTransaction {
            val existing = dao.getMeter(unitId, utilityTypeId)
            val entity = UtilityMeterEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                unitId = unitId,
                utilityTypeId = utilityTypeId,
                meterNumber = meterNumber.trim().ifBlank { "M-${unitId.take(4)}" },
                ratePoishaPerUnit = ratePoishaPerUnit,
                isActive = true,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            if (existing == null) dao.insertMeter(entity) else dao.updateMeter(entity)
            if (openingReading != null && openingReading > 0L) {
                val prevMonth = DateUtil.previousBillingMonth(baselineMonth, 1)
                val existingPrev = dao.getPreviousReading(entity.id, baselineMonth)
                if (existingPrev == null) {
                    val baseline = UtilityReadingEntity(
                        id = UUID.randomUUID().toString(),
                        meterId = entity.id,
                        billingMonth = prevMonth,
                        previousReading = openingReading,
                        currentReading = openingReading,
                        consumption = 0L,
                        ratePoishaPerUnit = ratePoishaPerUnit,
                        computedAmountPoisha = 0L,
                        readingDateIso = "$prevMonth-28",
                        chargeId = null,
                        createdAt = System.currentTimeMillis()
                    )
                    dao.insertReading(baseline)
                    helper.logAudit(
                        "UTILITY_METER_BASELINE",
                        "UTILITY_METER",
                        entity.id,
                        "Opening reading $openingReading saved for ${entity.meterNumber}"
                    )
                }
            }
            entity.toDomain()
        }
    }

    override fun observeReadingsForMonth(billingMonth: String): Flow<List<UtilityReading>> =
        dao.observeReadingsForMonth(billingMonth).map { list -> list.map { it.toDomain() } }

    override suspend fun recordMeterReadingAndBill(
        meterId: String,
        billingMonth: String,
        currentReading: Long,
        readingDateIso: String
    ): UtilityReading {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val meter = dao.getMeterById(meterId)
                ?: throw ValidationException("Utility meter not found")
            val existingForMonth = dao.getReadingForMonth(meterId, billingMonth)
            if (existingForMonth != null) {
                throw ValidationException("Reading for $billingMonth already exists for this meter")
            }
            val prev = dao.getPreviousReading(meterId, billingMonth)?.currentReading ?: 0L
            if (currentReading < prev) {
                throw ValidationException("Current reading ($currentReading) cannot be less than previous ($prev)")
            }
            val next = dao.getNextReading(meterId, billingMonth)
            if (next != null && currentReading > next.currentReading) {
                throw ValidationException("Current reading ($currentReading) cannot exceed next month reading (${next.currentReading})")
            }
            val consumption = currentReading - prev
            val computedAmountPoisha = consumption * meter.ratePoishaPerUnit

            val activeTenancy = tenancyDao.getActiveTenancyForUnit(meter.unitId)
                ?: throw ValidationException("No active tenancy for unit to bill utility reading")
            val unit = unitDao.getUnitById(meter.unitId)
                ?: throw ValidationException("Unit not found")
            val utilType = dao.getUtilityTypeById(meter.utilityTypeId)
                ?: throw ValidationException("Utility type not found")

            val chargeKey = "UTILITY:${meter.utilityTypeId}"
            if (dao.getChargeByUniqueKey(activeTenancy.id, billingMonth, chargeKey) != null) {
                throw DuplicateBillingException(activeTenancy.id, billingMonth, chargeKey)
            }
            releaseReversedChargeKeyIfPresent(activeTenancy.id, billingMonth, chargeKey, now)

            var createdChargeId: String? = null
            if (computedAmountPoisha > 0L) {
                val chargeId = UUID.randomUUID().toString()
                val chargeType = ChargeType.valueOf(utilType.category)
                val receivableAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
                val incomeCode = AccountingEngine.chargeTypeToIncomeAccountCode(chargeType)
                val incomeAcc = helper.requireAccountByCode(incomeCode)
                val dueDate = DateUtil.dueDateForMonth(billingMonth, activeTenancy.dueDay)
                val desc = "${utilType.name} (${DateUtil.formatMonthYear(billingMonth, short = true)}: $prev → $currentReading ${utilType.unitLabel})"
                val journal = AccountingEngine.createChargeEntry(
                    entryNumber = helper.nextEntryNumber(readingDateIso),
                    transactionDateIso = readingDateIso,
                    chargeId = chargeId,
                    chargeType = chargeType,
                    amountPoisha = computedAmountPoisha,
                    receivableAccountId = receivableAcc.id,
                    incomeAccountId = incomeAcc.id,
                    propertyId = unit.propertyId,
                    unitId = unit.id,
                    tenantId = activeTenancy.tenantId,
                    description = desc,
                    createdAt = now
                )
                helper.persistJournalEntry(journal)
                dao.insertCharge(
                    ChargeEntity(
                        id = chargeId,
                        tenancyId = activeTenancy.id,
                        propertyId = unit.propertyId,
                        unitId = unit.id,
                        tenantId = activeTenancy.tenantId,
                        billingMonth = billingMonth,
                        chargeKey = chargeKey,
                        chargeType = chargeType.name,
                        utilityTypeId = utilType.id,
                        description = desc,
                        grossAmountPoisha = computedAmountPoisha,
                        adjustmentPoisha = 0L,
                        netAmountPoisha = computedAmountPoisha,
                        paidAmountPoisha = 0L,
                        dueDateIso = dueDate,
                        status = ChargeStatus.UNPAID.name,
                        journalEntryId = journal.entry.id,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                createdChargeId = chargeId
            }

            val reading = UtilityReadingEntity(
                id = UUID.randomUUID().toString(),
                meterId = meterId,
                billingMonth = billingMonth,
                previousReading = prev,
                currentReading = currentReading,
                consumption = consumption,
                ratePoishaPerUnit = meter.ratePoishaPerUnit,
                computedAmountPoisha = computedAmountPoisha,
                readingDateIso = readingDateIso,
                chargeId = createdChargeId,
                createdAt = now
            )
            dao.insertReading(reading)
            helper.logAudit("UTILITY_BILL", "UTILITY_READING", reading.id, "Billed $computedAmountPoisha poisha")
            reading.toDomain()
        }
    }

    override fun observeAllCharges(): Flow<List<Charge>> =
        dao.observeAllCharges().map { list -> list.map { it.toDomain() } }

    override fun observeChargesForMonth(billingMonth: String): Flow<List<Charge>> =
        dao.observeChargesForMonth(billingMonth).map { list -> list.map { it.toDomain() } }

    override fun observeChargesForTenant(tenantId: String): Flow<List<Charge>> =
        dao.observeChargesForTenant(tenantId).map { list -> list.map { it.toDomain() } }

    override suspend fun getOpenChargesForTenant(tenantId: String): List<Charge> =
        dao.getOpenChargesForTenant(tenantId).map { it.toDomain() }

    override suspend fun getChargeById(chargeId: String): Charge? =
        dao.getChargeById(chargeId)?.toDomain()

    /**
     * Idempotent monthly rent generation: creates RENT charges for all ACTIVE tenancies
     * that do not yet have a RENT charge for [billingMonth]. Returns count of newly generated charges.
     */
    override suspend fun generateMonthlyRentCharges(billingMonth: String): Int {
        val now = System.currentTimeMillis()
        val txDateIso = "$billingMonth-01"
        return db.withTransaction {
            val activeTenancies = tenancyDao.getActiveTenancies()
            if (activeTenancies.isEmpty()) return@withTransaction 0

            val receivableAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
            val rentalIncomeAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.RENTAL_INCOME)

            var createdCount = 0
            for (tenancy in activeTenancies) {
                if (tenancy.startDateIso.take(7) > billingMonth) continue
                if (tenancy.endDateIso != null && tenancy.endDateIso.take(7) < billingMonth) continue

                val existing = dao.getChargeByUniqueKey(tenancy.id, billingMonth, "RENT")
                if (existing != null) continue // Idempotent skip
                releaseReversedChargeKeyIfPresent(tenancy.id, billingMonth, "RENT", now)

                val dueDate = DateUtil.dueDateForMonth(billingMonth, tenancy.dueDay)
                val rentTerm = tenancyDao.getEffectiveRentTerm(tenancy.id, dueDate)
                    ?: tenancyDao.getLatestRentTerm(tenancy.id)
                    ?: continue

                val unit = unitDao.getUnitById(tenancy.unitId) ?: continue
                val chargeId = UUID.randomUUID().toString()
                val desc = "${DateUtil.formatMonthYear(billingMonth, short = true)} Monthly Rent • Unit ${unit.unitNumber}"

                val journal = AccountingEngine.createChargeEntry(
                    entryNumber = helper.nextEntryNumber(txDateIso),
                    transactionDateIso = txDateIso,
                    chargeId = chargeId,
                    chargeType = ChargeType.RENT,
                    amountPoisha = rentTerm.monthlyRentPoisha,
                    receivableAccountId = receivableAcc.id,
                    incomeAccountId = rentalIncomeAcc.id,
                    propertyId = unit.propertyId,
                    unitId = unit.id,
                    tenantId = tenancy.tenantId,
                    description = desc,
                    createdAt = now
                )
                helper.persistJournalEntry(journal)

                dao.insertCharge(
                    ChargeEntity(
                        id = chargeId,
                        tenancyId = tenancy.id,
                        propertyId = unit.propertyId,
                        unitId = unit.id,
                        tenantId = tenancy.tenantId,
                        billingMonth = billingMonth,
                        chargeKey = "RENT",
                        chargeType = ChargeType.RENT.name,
                        utilityTypeId = null,
                        description = desc,
                        grossAmountPoisha = rentTerm.monthlyRentPoisha,
                        adjustmentPoisha = 0L,
                        netAmountPoisha = rentTerm.monthlyRentPoisha,
                        paidAmountPoisha = 0L,
                        dueDateIso = dueDate,
                        status = ChargeStatus.UNPAID.name,
                        journalEntryId = journal.entry.id,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                createdCount++
            }
            if (createdCount > 0) {
                helper.logAudit("GENERATE_RENT", "BILLING", billingMonth, "Generated $createdCount rent charges")
            }
            createdCount
        }
    }

    override suspend fun createManualCharge(
        tenancyId: String,
        billingMonth: String,
        chargeType: ChargeType,
        utilityTypeId: String?,
        description: String,
        amountPoisha: Long,
        dueDateIso: String
    ): Charge {
        if (amountPoisha <= 0L) throw ValidationException("Charge amount must be positive")
        val now = System.currentTimeMillis()
        val txDateIso = DateUtil.todayIso(now)
        return db.withTransaction {
            val tenancy = tenancyDao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            if (tenancy.status != TenancyStatus.ACTIVE.name) {
                throw ValidationException("Manual charges can only be added to active tenancies")
            }
            val unit = unitDao.getUnitById(tenancy.unitId)
                ?: throw ValidationException("Unit not found")

            val chargeKey = when (chargeType) {
                ChargeType.RENT -> "RENT"
                else -> "MANUAL:${UUID.randomUUID().toString().take(8)}"
            }
            if (chargeType == ChargeType.RENT) {
                if (dao.getChargeByUniqueKey(tenancyId, billingMonth, chargeKey) != null) {
                    throw DuplicateBillingException(tenancyId, billingMonth, chargeKey)
                }
                releaseReversedChargeKeyIfPresent(tenancyId, billingMonth, chargeKey, now)
            }

            val chargeId = UUID.randomUUID().toString()
            val receivableAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
            val incomeAcc = helper.requireAccountByCode(AccountingEngine.chargeTypeToIncomeAccountCode(chargeType))
            val cleanDesc = description.trim().ifBlank {
                "${chargeType.name.lowercase().replaceFirstChar { it.uppercase() }} • ${DateUtil.formatMonthYear(billingMonth, true)}"
            }

            val journal = AccountingEngine.createChargeEntry(
                entryNumber = helper.nextEntryNumber(txDateIso),
                transactionDateIso = txDateIso,
                chargeId = chargeId,
                chargeType = chargeType,
                amountPoisha = amountPoisha,
                receivableAccountId = receivableAcc.id,
                incomeAccountId = incomeAcc.id,
                propertyId = unit.propertyId,
                unitId = unit.id,
                tenantId = tenancy.tenantId,
                description = cleanDesc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            val entity = ChargeEntity(
                id = chargeId,
                tenancyId = tenancyId,
                propertyId = unit.propertyId,
                unitId = unit.id,
                tenantId = tenancy.tenantId,
                billingMonth = billingMonth,
                chargeKey = chargeKey,
                chargeType = chargeType.name,
                utilityTypeId = utilityTypeId,
                description = cleanDesc,
                grossAmountPoisha = amountPoisha,
                adjustmentPoisha = 0L,
                netAmountPoisha = amountPoisha,
                paidAmountPoisha = 0L,
                dueDateIso = dueDateIso,
                status = ChargeStatus.UNPAID.name,
                journalEntryId = journal.entry.id,
                createdAt = now,
                updatedAt = now
            )
            dao.insertCharge(entity)
            helper.logAudit("MANUAL_CHARGE", "CHARGE", chargeId, cleanDesc)
            entity.toDomain()
        }
    }

    override suspend fun applyDiscountOrWaiver(
        chargeId: String,
        amountPoisha: Long,
        isWaiver: Boolean,
        reason: String
    ): String {
        if (amountPoisha <= 0L) throw ValidationException("Adjustment amount must be positive")
        val now = System.currentTimeMillis()
        val txDateIso = DateUtil.todayIso(now)
        return db.withTransaction {
            val charge = dao.getChargeById(chargeId)
                ?: throw ValidationException("Charge not found")
            val remaining = charge.netAmountPoisha - charge.paidAmountPoisha
            if (amountPoisha > remaining) {
                throw ValidationException(
                    "Discount/waiver (${com.example.core.common.MoneyFormatter.formatBdt(amountPoisha)}) exceeds unpaid balance (${com.example.core.common.MoneyFormatter.formatBdt(remaining)})"
                )
            }
            val adjId = UUID.randomUUID().toString()
            val receivableAcc = helper.requireAccountByCode(AccountingEngine.AccountCodes.TENANT_RECEIVABLES)
            val incomeAcc = helper.requireAccountByCode(
                AccountingEngine.chargeTypeToIncomeAccountCode(ChargeType.valueOf(charge.chargeType))
            )
            val desc = "${if (isWaiver) "Waiver" else "Discount"} on ${charge.description}: ${reason.trim()}"
            val journal = AccountingEngine.createChargeDiscountOrWaiverEntry(
                entryNumber = helper.nextEntryNumber(txDateIso),
                transactionDateIso = txDateIso,
                adjustmentId = adjId,
                amountPoisha = amountPoisha,
                incomeAccountId = incomeAcc.id,
                receivableAccountId = receivableAcc.id,
                propertyId = charge.propertyId,
                unitId = charge.unitId,
                tenantId = charge.tenantId,
                description = desc,
                createdAt = now
            )
            helper.persistJournalEntry(journal)

            dao.insertChargeAdjustment(
                ChargeAdjustmentEntity(
                    id = adjId,
                    chargeId = chargeId,
                    adjustmentType = if (isWaiver) AdjustmentType.WAIVER.name else AdjustmentType.DISCOUNT.name,
                    amountPoisha = amountPoisha,
                    reason = reason.trim(),
                    journalEntryId = journal.entry.id,
                    createdAt = now
                )
            )
            val newNet = charge.netAmountPoisha - amountPoisha
            val newStatus = when {
                newNet == 0L -> ChargeStatus.WAIVED
                charge.paidAmountPoisha >= newNet -> ChargeStatus.PAID
                charge.paidAmountPoisha > 0L -> ChargeStatus.PARTIAL
                else -> ChargeStatus.UNPAID
            }
            dao.updateCharge(
                charge.copy(
                    adjustmentPoisha = charge.adjustmentPoisha + amountPoisha,
                    netAmountPoisha = newNet,
                    status = newStatus.name,
                    updatedAt = now
                )
            )
            helper.logAudit("CHARGE_ADJUSTMENT", "CHARGE", chargeId, desc)
            journal.entry.id
        }
    }

    override suspend fun reverseCharge(chargeId: String, reason: String): String {
        val now = System.currentTimeMillis()
        val txDateIso = DateUtil.todayIso(now)
        return db.withTransaction {
            val charge = dao.getChargeById(chargeId)
                ?: throw ValidationException("Charge not found")
            if (charge.status == ChargeStatus.REVERSED.name) {
                throw ValidationException("Charge is already reversed")
            }
            if (charge.paidAmountPoisha > 0L) {
                throw ValidationException(
                    "Cannot reverse a charge with payments applied. Reverse the payment/advance first."
                )
            }
            if (charge.adjustmentPoisha > 0L) {
                throw ValidationException(
                    "Cannot reverse a charge that already has a discount/waiver adjustment."
                )
            }
            val cleanReason = reason.trim().ifBlank { "Charge reversed" }
            val reversal = helper.reverseJournalEntry(
                originalEntryId = charge.journalEntryId,
                transactionDateIso = txDateIso,
                reason = cleanReason,
                now = now
            )
            val releasedKey = if (!charge.chargeKey.contains(":REV:")) {
                "${charge.chargeKey}:REV:${charge.id.take(8)}"
            } else {
                charge.chargeKey
            }
            dao.updateCharge(
                charge.copy(
                    chargeKey = releasedKey,
                    status = ChargeStatus.REVERSED.name,
                    updatedAt = now
                )
            )
            // If linked to a utility meter reading, remove it so the user can re-enter the right reading.
            val linkedReading = dao.getReadingForCharge(chargeId)
            if (linkedReading != null) {
                dao.deleteReadingById(linkedReading.id)
            }
            helper.logAudit("CHARGE_REVERSE", "CHARGE", chargeId, "$cleanReason (${charge.description})")
            reversal.entry.id
        }
    }

    private suspend fun releaseReversedChargeKeyIfPresent(
        tenancyId: String,
        billingMonth: String,
        chargeKey: String,
        now: Long
    ) {
        val legacyReversed = dao.getAnyChargeByUniqueKey(tenancyId, billingMonth, chargeKey)
        if (legacyReversed != null && legacyReversed.status == ChargeStatus.REVERSED.name) {
            dao.updateCharge(
                legacyReversed.copy(
                    chargeKey = "${legacyReversed.chargeKey}:REV:${legacyReversed.id.take(8)}",
                    updatedAt = now
                )
            )
        }
    }
}
