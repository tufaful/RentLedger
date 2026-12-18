package com.example.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attachments",
    indices = [Index(value = ["ownerType", "ownerId"])]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val ownerType: String,
    val ownerId: String,
    val fileName: String,
    val mimeType: String,
    val localPath: String,
    val sha256: String,
    val sizeBytes: Long,
    val createdAt: Long
)

@Entity(
    tableName = "reminders",
    indices = [Index(value = ["targetDateIso"]), Index(value = ["isCompleted", "isDismissed"])]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val reminderType: String, // MONTHLY_RENT, DUE, PAYMENT, AGREEMENT_EXPIRY, UTILITY_BILL
    val title: String,
    val message: String,
    val targetDateIso: String,
    val tenancyId: String?,
    val propertyId: String?,
    val isCompleted: Boolean,
    val isDismissed: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["entityType", "entityId"]), Index(value = ["createdAt"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val detailsJson: String,
    val createdAt: Long
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long
)

@Entity(
    tableName = "backup_history",
    indices = [Index(value = ["createdAt"])]
)
data class BackupHistoryEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val formatVersion: Int,
    val schemaVersion: Int,
    val checksumSha256: String,
    val sizeBytes: Long,
    val operationType: String, // EXPORT, RESTORE, PRE_RESTORE
    val status: String,
    val createdAt: Long
)
