package com.example.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "utility_types",
    indices = [Index(value = ["name"], unique = true)]
)
data class UtilityTypeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String, // ELECTRICITY, GAS, WATER, INTERNET, SERVICE_CHARGE, CLEANING, OTHER
    val billingMode: String, // FIXED, METERED
    val defaultRatePoishaPerUnit: Long,
    val unitLabel: String,
    val isActive: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "utility_meters",
    foreignKeys = [
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = UtilityTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["utilityTypeId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["utilityTypeId"]),
        Index(value = ["unitId", "utilityTypeId"], unique = true)
    ]
)
data class UtilityMeterEntity(
    @PrimaryKey val id: String,
    val unitId: String,
    val utilityTypeId: String,
    val meterNumber: String,
    val ratePoishaPerUnit: Long,
    val isActive: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "charges",
    foreignKeys = [
        ForeignKey(
            entity = TenancyEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenancyId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenantId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenancyId"]),
        Index(value = ["propertyId"]),
        Index(value = ["unitId"]),
        Index(value = ["tenantId"]),
        Index(value = ["billingMonth"]),
        Index(value = ["status"]),
        Index(value = ["tenancyId", "billingMonth", "chargeKey"], unique = true)
    ]
)
data class ChargeEntity(
    @PrimaryKey val id: String,
    val tenancyId: String,
    val propertyId: String,
    val unitId: String,
    val tenantId: String,
    val billingMonth: String, // YYYY-MM
    val chargeKey: String, // "RENT" or "UTILITY:<utilityTypeId>" or "MANUAL:<id>"
    val chargeType: String, // RENT, ELECTRICITY, GAS, WATER, INTERNET, SERVICE_CHARGE, CLEANING, OTHER
    val utilityTypeId: String?,
    val description: String,
    val grossAmountPoisha: Long,
    val adjustmentPoisha: Long,
    val netAmountPoisha: Long,
    val paidAmountPoisha: Long,
    val dueDateIso: String,
    val status: String, // UNPAID, PARTIAL, PAID, WAIVED, REVERSED
    val journalEntryId: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "charge_adjustments",
    foreignKeys = [
        ForeignKey(
            entity = ChargeEntity::class,
            parentColumns = ["id"],
            childColumns = ["chargeId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["chargeId"])]
)
data class ChargeAdjustmentEntity(
    @PrimaryKey val id: String,
    val chargeId: String,
    val adjustmentType: String, // DISCOUNT, WAIVER, SURCHARGE, REVERSAL
    val amountPoisha: Long,
    val reason: String,
    val journalEntryId: String,
    val createdAt: Long
)

@Entity(
    tableName = "utility_readings",
    foreignKeys = [
        ForeignKey(
            entity = UtilityMeterEntity::class,
            parentColumns = ["id"],
            childColumns = ["meterId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["meterId"]),
        Index(value = ["billingMonth"]),
        Index(value = ["meterId", "billingMonth"], unique = true)
    ]
)
data class UtilityReadingEntity(
    @PrimaryKey val id: String,
    val meterId: String,
    val billingMonth: String,
    val previousReading: Long,
    val currentReading: Long,
    val consumption: Long,
    val ratePoishaPerUnit: Long,
    val computedAmountPoisha: Long,
    val readingDateIso: String,
    val chargeId: String?,
    val createdAt: Long
)

@Entity(
    tableName = "payment_allocations",
    foreignKeys = [
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ChargeEntity::class,
            parentColumns = ["id"],
            childColumns = ["chargeId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["paymentId"]),
        Index(value = ["chargeId"])
    ]
)
data class PaymentAllocationEntity(
    @PrimaryKey val id: String,
    val paymentId: String,
    val chargeId: String,
    val allocatedAmountPoisha: Long,
    val isReversed: Boolean,
    val createdAt: Long
)
