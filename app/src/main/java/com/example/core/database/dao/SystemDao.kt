package com.example.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.core.database.entity.AppSettingEntity
import com.example.core.database.entity.AttachmentEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.core.database.entity.BackupHistoryEntity
import com.example.core.database.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SystemDao {

    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY createdAt DESC")
    fun observeAttachments(ownerType: String, ownerId: String): Flow<List<AttachmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: AttachmentEntity)

    @Query("SELECT * FROM reminders WHERE isDismissed = 0 ORDER BY isCompleted ASC, targetDateIso ASC")
    fun observeActiveReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders")
    suspend fun getAllReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: String)

    @Query("UPDATE reminders SET isCompleted = 1 WHERE id = :id")
    suspend fun markReminderCompleted(id: String)

    @Query("UPDATE reminders SET isDismissed = 1 WHERE id = :id")
    suspend fun dismissReminder(id: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs WHERE createdAt >= :minCreatedAt ORDER BY createdAt DESC LIMIT :limit")
    fun observeAuditLogs(minCreatedAt: Long, limit: Int = 100): Flow<List<AuditLogEntity>>

    @Query("DELETE FROM audit_logs WHERE createdAt < :cutoffMillis")
    suspend fun deleteExpiredAuditLogs(cutoffMillis: Long)

    @Query("DELETE FROM audit_logs WHERE id NOT IN (SELECT id FROM audit_logs ORDER BY createdAt DESC LIMIT :maxLogs)")
    suspend fun trimAuditLogsToMax(maxLogs: Int = 100)

    @Query("SELECT * FROM app_settings")
    fun observeAppSettings(): Flow<List<AppSettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AppSettingEntity)

    @Query("SELECT * FROM backup_history ORDER BY createdAt DESC")
    fun observeBackupHistory(): Flow<List<BackupHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBackupHistory(record: BackupHistoryEntity)
}
