package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.DepositEntity
import com.example.core.database.entity.RentTermEntity
import com.example.core.database.entity.TenancyEntity
import com.example.core.database.entity.TenantEntity
import com.example.data.mapper.toDomain
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.RentTerm
import com.example.domain.model.Tenancy
import com.example.domain.model.TenancyStatus
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import com.example.domain.model.UnitAlreadyOccupiedException
import com.example.domain.model.UnitStatus
import com.example.domain.model.ValidationException
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class TenantRepositoryImpl(
    private val db: RentLedgerDatabase,
    private val helper: JournalPersistenceHelper
) : TenantRepository {

    private val dao = db.tenantTenancyDao()
    private val unitDao = db.propertyUnitDao()
    private val billingDao = db.billingDao()
    private val paymentDao = db.paymentDepositDao()
    private val accountingDao = db.accountingDao()

    override fun observeActiveTenants(): Flow<List<Tenant>> =
        dao.observeActiveTenants().map { list -> list.map { it.toDomain() } }

    override fun observeAllTenants(): Flow<List<Tenant>> =
        dao.observeAllTenants().map { list -> list.map { it.toDomain() } }

    override fun observeTenant(tenantId: String): Flow<Tenant?> =
        dao.observeTenant(tenantId).map { it?.toDomain() }

    override suspend fun saveTenant(
        id: String?,
        fullName: String,
        mobileNumber: String,
        address: String,
        photoUri: String?,
        identityType: String?,
        identityNumberMasked: String?,
        emergencyContactName: String?,
        emergencyContactPhone: String?,
        notes: String
    ): Tenant {
        val cleanName = fullName.trim()
        val cleanMobile = mobileNumber.trim()
        if (cleanName.isBlank()) throw ValidationException("Tenant full name is required")
        if (cleanMobile.isBlank()) throw ValidationException("Mobile number is required")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val existing = id?.let { dao.getTenantById(it) }
            val entity = TenantEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                fullName = cleanName,
                mobileNumber = cleanMobile,
                address = address.trim(),
                photoUri = photoUri ?: existing?.photoUri,
                identityType = identityType?.trim()?.ifBlank { null },
                identityNumberMasked = identityNumberMasked?.trim()?.ifBlank { null },
                emergencyContactName = emergencyContactName?.trim()?.ifBlank { null },
                emergencyContactPhone = emergencyContactPhone?.trim()?.ifBlank { null },
                notes = notes.trim(),
                isArchived = existing?.isArchived ?: false,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            if (existing == null) dao.insertTenant(entity) else dao.updateTenant(entity)
            helper.logAudit(
                if (existing == null) "CREATE" else "UPDATE",
                "TENANT",
                entity.id,
                "Saved tenant ${entity.fullName}"
            )
            entity.toDomain()
        }
    }

    override suspend fun archiveTenant(tenantId: String, archived: Boolean) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.setTenantArchived(tenantId, archived, now)
            helper.logAudit(
                if (archived) "ARCHIVE" else "RESTORE",
                "TENANT",
                tenantId,
                "Tenant archive=$archived"
            )
        }
    }

    override fun observeAllTenancies(): Flow<List<Tenancy>> =
        dao.observeAllTenancies().map { list -> list.map { it.toDomain() } }

    override fun observeActiveTenancies(): Flow<List<Tenancy>> =
        dao.observeActiveTenancies().map { list -> list.map { it.toDomain() } }

    override fun observeTenanciesForUnit(unitId: String): Flow<List<Tenancy>> =
        dao.observeTenanciesForUnit(unitId).map { list -> list.map { it.toDomain() } }

    override fun observeTenanciesForTenant(tenantId: String): Flow<List<Tenancy>> =
        dao.observeTenanciesForTenant(tenantId).map { list -> list.map { it.toDomain() } }

    override fun observeRentTerms(tenancyId: String): Flow<List<RentTerm>> =
        dao.observeRentTerms(tenancyId).map { list -> list.map { it.toDomain() } }

    override suspend fun createTenancy(
        unitId: String,
        tenantId: String,
        startDateIso: String,
        endDateIso: String?,
        monthlyRentPoisha: Long,
        securityDepositRequiredPoisha: Long,
        dueDay: Int,
        agreementNumber: String?,
        agreementNotes: String
    ): Tenancy {
        if (monthlyRentPoisha <= 0L) throw ValidationException("Monthly rent must be positive")
        if (securityDepositRequiredPoisha < 0L) throw ValidationException("Security deposit cannot be negative")
        if (dueDay !in 1..28) throw ValidationException("Due day must be between 1 and 28")

        val now = System.currentTimeMillis()
        return db.withTransaction {
            val unit = unitDao.getUnitById(unitId)
                ?: throw ValidationException("Unit not found")
            if (unit.status == UnitStatus.ARCHIVED.name) {
                throw ValidationException("Cannot assign tenancy to an archived unit")
            }
            val existingActive = dao.getActiveTenancyForUnit(unitId)
            if (existingActive != null) {
                throw UnitAlreadyOccupiedException(unitId)
            }

            val tenancyId = UUID.randomUUID().toString()
            val tenancy = TenancyEntity(
                id = tenancyId,
                unitId = unitId,
                tenantId = tenantId,
                startDateIso = startDateIso,
                endDateIso = endDateIso?.ifBlank { null },
                securityDepositRequiredPoisha = securityDepositRequiredPoisha,
                dueDay = dueDay,
                billingCycle = "MONTHLY",
                agreementNumber = agreementNumber?.trim()?.ifBlank { null },
                agreementNotes = agreementNotes.trim(),
                status = TenancyStatus.ACTIVE.name,
                terminatedAt = null,
                terminationReason = null,
                createdAt = now,
                updatedAt = now
            )
            dao.insertTenancy(tenancy)

            dao.insertRentTerm(
                RentTermEntity(
                    id = UUID.randomUUID().toString(),
                    tenancyId = tenancyId,
                    monthlyRentPoisha = monthlyRentPoisha,
                    effectiveFromIso = startDateIso,
                    effectiveToIso = null,
                    reason = "Initial tenancy agreement",
                    createdAt = now
                )
            )

            paymentDao.insertDeposit(
                DepositEntity(
                    id = UUID.randomUUID().toString(),
                    tenancyId = tenancyId,
                    tenantId = tenantId,
                    requiredAmountPoisha = securityDepositRequiredPoisha,
                    heldBalancePoisha = 0L,
                    updatedAt = now
                )
            )

            unitDao.updateUnitStatus(unitId, UnitStatus.OCCUPIED.name, now)
            helper.logAudit("CREATE", "TENANCY", tenancyId, "Assigned tenant=$tenantId to unit=$unitId")
            tenancy.toDomain()
        }
    }

    override suspend fun updateTenancyDetails(
        tenancyId: String,
        endDateIso: String?,
        dueDay: Int,
        agreementNumber: String?,
        agreementNotes: String
    ) {
        if (dueDay !in 1..28) throw ValidationException("Due day must be between 1 and 28")
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = dao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            val cleanEnd = endDateIso?.trim()?.ifBlank { null }
            if (cleanEnd != null && cleanEnd < existing.startDateIso) {
                throw ValidationException("End date cannot be earlier than start date (${existing.startDateIso})")
            }
            dao.updateTenancy(
                existing.copy(
                    endDateIso = cleanEnd,
                    dueDay = dueDay,
                    agreementNumber = agreementNumber?.trim()?.ifBlank { null },
                    agreementNotes = agreementNotes.trim(),
                    updatedAt = now
                )
            )
            helper.logAudit("TENANCY_UPDATE", "TENANCY", tenancyId, "Updated agreement details")
        }
    }

    override suspend fun updateRentTerm(
        tenancyId: String,
        newMonthlyRentPoisha: Long,
        effectiveFromIso: String,
        reason: String
    ): RentTerm {
        if (newMonthlyRentPoisha <= 0L) throw ValidationException("New monthly rent must be positive")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val tenancy = dao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            if (tenancy.status != TenancyStatus.ACTIVE.name && tenancy.status != TenancyStatus.FUTURE.name) {
                throw ValidationException("Cannot change rent on an ended/terminated tenancy")
            }
            val latest = dao.getLatestRentTerm(tenancyId)
            if (latest != null) {
                if (effectiveFromIso <= latest.effectiveFromIso) {
                    throw ValidationException("New rent effective date must be after ${latest.effectiveFromIso}")
                }
                dao.closeRentTerm(latest.id, effectiveFromIso)
            }
            val term = RentTermEntity(
                id = UUID.randomUUID().toString(),
                tenancyId = tenancyId,
                monthlyRentPoisha = newMonthlyRentPoisha,
                effectiveFromIso = effectiveFromIso,
                effectiveToIso = null,
                reason = reason.trim().ifBlank { "Rent revision" },
                createdAt = now
            )
            dao.insertRentTerm(term)
            helper.logAudit("RENT_TERM_ADD", "TENANCY", tenancyId, "New rent=$newMonthlyRentPoisha from $effectiveFromIso")
            term.toDomain()
        }
    }

    override suspend fun endOrTerminateTenancy(
        tenancyId: String,
        endDateIso: String,
        terminate: Boolean,
        reason: String?
    ) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val tenancy = dao.getTenancyById(tenancyId)
                ?: throw ValidationException("Tenancy not found")
            if (tenancy.status == TenancyStatus.ENDED.name || tenancy.status == TenancyStatus.TERMINATED.name) {
                return@withTransaction
            }
            val newStatus = if (terminate) TenancyStatus.TERMINATED else TenancyStatus.ENDED
            dao.updateTenancy(
                tenancy.copy(
                    endDateIso = endDateIso,
                    status = newStatus.name,
                    terminatedAt = if (terminate) now else null,
                    terminationReason = reason?.trim()?.ifBlank { null },
                    updatedAt = now
                )
            )
            unitDao.updateUnitStatus(tenancy.unitId, UnitStatus.VACANT.name, now)
            helper.logAudit(newStatus.name, "TENANCY", tenancyId, "Ended on $endDateIso")
        }
    }

    override fun observeTenantFinancialSummary(tenantId: String): Flow<TenantFinancialSummary?> {
        return combine(
            dao.observeTenant(tenantId),
            dao.observeTenanciesForTenant(tenantId),
            billingDao.observeChargesForTenant(tenantId),
            accountingDao.observeLinesForTenant(tenantId),
            paymentDao.observeAllDeposits()
        ) { tenantEntity, tenancies, charges, lines, deposits ->
            tenantEntity ?: return@combine null
            val advAccount = accountingDao.getAccountByCode(AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY)
            val activeTenancy = tenancies.firstOrNull { it.status == TenancyStatus.ACTIVE.name }?.toDomain()
            val activeCharges = charges.filter { it.status != "REVERSED" }
            val billed = activeCharges.sumOf { it.netAmountPoisha }
            val paid = activeCharges.sumOf { it.paidAmountPoisha }
            val outstanding = activeCharges.sumOf { (it.netAmountPoisha - it.paidAmountPoisha).coerceAtLeast(0L) }
            val adv = if (advAccount != null) {
                AccountingEngine.computeTenantAdvanceBalance(advAccount.id, lines.map { it.toDomain() })
            } else 0L
            val depositHeld = deposits.filter { it.tenantId == tenantId }.sumOf { it.heldBalancePoisha }

            TenantFinancialSummary(
                tenant = tenantEntity.toDomain(),
                activeTenancy = activeTenancy,
                totalBilledPoisha = billed,
                totalPaidPoisha = paid,
                outstandingPoisha = outstanding,
                advanceBalancePoisha = adv,
                securityDepositHeldPoisha = depositHeld
            )
        }
    }

    override fun observeAllTenantSummaries(): Flow<List<TenantFinancialSummary>> {
        return combine(
            dao.observeActiveTenants(),
            dao.observeAllTenancies(),
            billingDao.observeAllCharges(),
            accountingDao.observeAllJournalLines(),
            paymentDao.observeAllDeposits()
        ) { tenants, tenancies, charges, lines, deposits ->
            val advAccount = accountingDao.getAccountByCode(AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY)
            val tenanciesByTenant = tenancies.groupBy { it.tenantId }
            val chargesByTenant = charges.filter { it.status != "REVERSED" }.groupBy { it.tenantId }
            val linesByTenant = lines.groupBy { it.tenantId }
            val depositsByTenant = deposits.groupBy { it.tenantId }

            tenants.map { t ->
                val activeTenancy = tenanciesByTenant[t.id].orEmpty()
                    .firstOrNull { it.status == TenancyStatus.ACTIVE.name }?.toDomain()
                val tCharges = chargesByTenant[t.id].orEmpty()
                val billed = tCharges.sumOf { it.netAmountPoisha }
                val paid = tCharges.sumOf { it.paidAmountPoisha }
                val outstanding = tCharges.sumOf { (it.netAmountPoisha - it.paidAmountPoisha).coerceAtLeast(0L) }
                val adv = if (advAccount != null) {
                    AccountingEngine.computeTenantAdvanceBalance(
                        advAccount.id,
                        linesByTenant[t.id].orEmpty().map { it.toDomain() }
                    )
                } else 0L
                val depositHeld = depositsByTenant[t.id].orEmpty().sumOf { it.heldBalancePoisha }

                TenantFinancialSummary(
                    tenant = t.toDomain(),
                    activeTenancy = activeTenancy,
                    totalBilledPoisha = billed,
                    totalPaidPoisha = paid,
                    outstandingPoisha = outstanding,
                    advanceBalancePoisha = adv,
                    securityDepositHeldPoisha = depositHeld
                )
            }
        }
    }
}
