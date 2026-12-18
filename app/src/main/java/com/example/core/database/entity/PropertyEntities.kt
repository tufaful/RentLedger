package com.example.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "owner_profile")
data class OwnerProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val email: String,
    val businessName: String,
    val address: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "properties",
    indices = [Index(value = ["isArchived"]), Index(value = ["name"])]
)
data class PropertyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val address: String,
    val propertyType: String,
    val description: String,
    val imageUri: String?,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "units",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["status"]),
        Index(value = ["propertyId", "unitNumber"], unique = true)
    ]
)
data class UnitEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val unitNumber: String,
    val floorNumber: String,
    val areaSqFt: Int,
    val bedrooms: Int,
    val bathrooms: Int,
    val defaultRentPoisha: Long,
    val status: String, // VACANT, OCCUPIED, MAINTENANCE, ARCHIVED
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "tenants",
    indices = [Index(value = ["isArchived"]), Index(value = ["fullName"])]
)
data class TenantEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val mobileNumber: String,
    val address: String,
    val photoUri: String?,
    val identityType: String?,
    val identityNumberMasked: String?,
    val emergencyContactName: String?,
    val emergencyContactPhone: String?,
    val notes: String,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "tenancies",
    foreignKeys = [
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
        Index(value = ["unitId"]),
        Index(value = ["tenantId"]),
        Index(value = ["status"])
    ]
)
data class TenancyEntity(
    @PrimaryKey val id: String,
    val unitId: String,
    val tenantId: String,
    val startDateIso: String,
    val endDateIso: String?,
    val securityDepositRequiredPoisha: Long,
    val dueDay: Int,
    val billingCycle: String, // MONTHLY
    val agreementNumber: String?,
    val agreementNotes: String,
    val status: String, // ACTIVE, FUTURE, ENDED, TERMINATED
    val terminatedAt: Long?,
    val terminationReason: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "rent_terms",
    foreignKeys = [
        ForeignKey(
            entity = TenancyEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenancyId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenancyId"]),
        Index(value = ["tenancyId", "effectiveFromIso"], unique = true)
    ]
)
data class RentTermEntity(
    @PrimaryKey val id: String,
    val tenancyId: String,
    val monthlyRentPoisha: Long,
    val effectiveFromIso: String,
    val effectiveToIso: String?,
    val reason: String,
    val createdAt: Long
)
