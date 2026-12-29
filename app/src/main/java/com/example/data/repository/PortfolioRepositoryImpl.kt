package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.PropertyEntity
import com.example.core.database.entity.UnitEntity
import com.example.data.mapper.toDomain
import com.example.domain.model.OwnerProfile
import com.example.domain.model.Property
import com.example.domain.model.PropertyFinancialSummary
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus
import com.example.domain.model.ValidationException
import com.example.domain.repository.PortfolioRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class PortfolioRepositoryImpl(
    private val db: RentLedgerDatabase,
    private val helper: JournalPersistenceHelper
) : PortfolioRepository {

    private val dao = db.propertyUnitDao()
    private val billingDao = db.billingDao()
    private val accountingDao = db.accountingDao()

    override fun observeOwnerProfile(): Flow<OwnerProfile?> =
        dao.observeOwnerProfile().map { it?.toDomain() }

    override suspend fun saveOwnerProfile(
        name: String,
        phone: String,
        email: String,
        businessName: String,
        address: String
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) throw ValidationException("Owner name is required")
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = dao.getOwnerProfile()
            dao.upsertOwnerProfile(
                OwnerProfileEntity(
                    id = existing?.id ?: "owner_primary",
                    name = cleanName,
                    phone = phone.trim(),
                    email = email.trim(),
                    businessName = businessName.trim(),
                    address = address.trim(),
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            helper.logAudit("UPSERT", "OWNER_PROFILE", "owner_primary", "Updated owner profile")
        }
    }

    override fun observeActiveProperties(): Flow<List<Property>> =
        dao.observeActiveProperties().map { list -> list.map { it.toDomain() } }

    override fun observeAllProperties(): Flow<List<Property>> =
        dao.observeAllProperties().map { list -> list.map { it.toDomain() } }

    override fun observeProperty(propertyId: String): Flow<Property?> =
        dao.observeProperty(propertyId).map { it?.toDomain() }

    override suspend fun saveProperty(
        id: String?,
        name: String,
        address: String,
        propertyType: String,
        description: String,
        imageUri: String?
    ): Property {
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        if (cleanName.isBlank()) throw ValidationException("Property name is required")
        if (cleanAddress.isBlank()) throw ValidationException("Property address is required")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val existing = id?.let { dao.getPropertyById(it) }
            val entity = PropertyEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = cleanName,
                address = cleanAddress,
                propertyType = propertyType.trim().ifBlank { "Residential" },
                description = description.trim(),
                imageUri = imageUri ?: existing?.imageUri,
                isArchived = existing?.isArchived ?: false,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            if (existing == null) dao.insertProperty(entity) else dao.updateProperty(entity)
            helper.logAudit(
                if (existing == null) "CREATE" else "UPDATE",
                "PROPERTY",
                entity.id,
                "Saved property ${entity.name}"
            )
            entity.toDomain()
        }
    }

    override suspend fun archiveProperty(propertyId: String, archived: Boolean) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (archived) {
                val units = dao.getUnitsForProperty(propertyId)
                val tenancyDao = db.tenantTenancyDao()
                val hasActiveTenancy = units.any { tenancyDao.getActiveTenancyForUnit(it.id) != null }
                if (hasActiveTenancy) {
                    throw ValidationException("End active tenancies before archiving this property")
                }
            }
            dao.setPropertyArchived(propertyId, archived, now)
            helper.logAudit(
                if (archived) "ARCHIVE" else "RESTORE",
                "PROPERTY",
                propertyId,
                "Property archive=$archived"
            )
        }
    }

    override fun observeUnitsForProperty(propertyId: String): Flow<List<UnitItem>> =
        dao.observeUnitsForProperty(propertyId).map { list -> list.map { it.toDomain() } }

    override fun observeAllUnits(): Flow<List<UnitItem>> =
        dao.observeAllUnits().map { list -> list.map { it.toDomain() } }

    override suspend fun saveUnit(
        id: String?,
        propertyId: String,
        unitNumber: String,
        floorNumber: String,
        areaSqFt: Int,
        bedrooms: Int,
        bathrooms: Int,
        defaultRentPoisha: Long,
        status: UnitStatus,
        notes: String
    ): UnitItem {
        val cleanUnit = unitNumber.trim()
        if (cleanUnit.isBlank()) throw ValidationException("Unit number is required")
        if (defaultRentPoisha < 0L) throw ValidationException("Default rent cannot be negative")
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val existing = id?.let { dao.getUnitById(it) }
            val entity = UnitEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                propertyId = propertyId,
                unitNumber = cleanUnit,
                floorNumber = floorNumber.trim(),
                areaSqFt = areaSqFt.coerceAtLeast(0),
                bedrooms = bedrooms.coerceAtLeast(0),
                bathrooms = bathrooms.coerceAtLeast(0),
                defaultRentPoisha = defaultRentPoisha,
                status = status.name,
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            if (existing == null) dao.insertUnit(entity) else dao.updateUnit(entity)
            helper.logAudit(
                if (existing == null) "CREATE" else "UPDATE",
                "UNIT",
                entity.id,
                "Saved unit ${entity.unitNumber}"
            )
            entity.toDomain()
        }
    }

    override suspend fun updateUnitStatus(unitId: String, status: UnitStatus) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val active = db.tenantTenancyDao().getActiveTenancyForUnit(unitId)
            if (active != null && status != UnitStatus.OCCUPIED) {
                throw ValidationException("End the active tenancy before changing unit status from Occupied")
            }
            dao.updateUnitStatus(unitId, status.name, now)
            helper.logAudit("STATUS_CHANGE", "UNIT", unitId, "Unit status -> ${status.name}")
        }
    }

    override suspend fun archiveUnit(unitId: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val unit = dao.getUnitById(unitId) ?: throw ValidationException("Unit not found")
            val active = db.tenantTenancyDao().getActiveTenancyForUnit(unitId)
            if (active != null) {
                throw ValidationException("End the active tenancy before archiving this unit")
            }
            dao.updateUnitStatus(unitId, UnitStatus.ARCHIVED.name, now)
            helper.logAudit("UNIT_ARCHIVE", "UNIT", unitId, "Archived unit ${unit.unitNumber}")
        }
    }

    override fun observePropertySummaries(billingMonth: String): Flow<List<PropertyFinancialSummary>> {
        return combine(
            dao.observeActiveProperties(),
            dao.observeAllUnits(),
            billingDao.observeAllCharges(),
            accountingDao.observeAllExpenses()
        ) { properties, units, charges, expenses ->
            val unitsByProp = units.groupBy { it.propertyId }
            val chargesByProp = charges.filter { it.status != "REVERSED" }.groupBy { it.propertyId }
            val expensesByProp = expenses.filter { it.status == "POSTED" }.groupBy { it.propertyId }

            properties.map { prop ->
                val propUnits = unitsByProp[prop.id].orEmpty().filter { it.status != "ARCHIVED" }
                val propCharges = chargesByProp[prop.id].orEmpty()
                val monthCharges = propCharges.filter { it.billingMonth == billingMonth }
                val billed = monthCharges.sumOf { it.netAmountPoisha }
                val collected = monthCharges.sumOf { it.paidAmountPoisha }
                val outstanding = propCharges.sumOf { (it.netAmountPoisha - it.paidAmountPoisha).coerceAtLeast(0L) }
                val monthExp = expensesByProp[prop.id].orEmpty()
                    .filter { it.expenseDateIso.startsWith(billingMonth) }
                    .sumOf { it.amountPoisha }

                PropertyFinancialSummary(
                    property = prop.toDomain(),
                    totalUnits = propUnits.size,
                    occupiedUnits = propUnits.count { it.status == "OCCUPIED" },
                    vacantUnits = propUnits.count { it.status == "VACANT" },
                    billedPoisha = billed,
                    collectedPoisha = collected,
                    outstandingPoisha = outstanding,
                    expensesPoisha = monthExp,
                    netIncomePoisha = collected - monthExp
                )
            }
        }
    }
}
