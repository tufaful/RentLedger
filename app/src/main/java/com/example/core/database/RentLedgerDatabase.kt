package com.example.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.database.dao.AccountingDao
import com.example.core.database.dao.BillingDao
import com.example.core.database.dao.PaymentDepositDao
import com.example.core.database.dao.PropertyUnitDao
import com.example.core.database.dao.SystemDao
import com.example.core.database.dao.TenantTenancyDao
import com.example.core.database.entity.AccountEntity
import com.example.core.database.entity.AppSettingEntity
import com.example.core.database.entity.AttachmentEntity
import com.example.core.database.entity.AuditLogEntity
import com.example.core.database.entity.BackupHistoryEntity
import com.example.core.database.entity.ChargeAdjustmentEntity
import com.example.core.database.entity.ChargeEntity
import com.example.core.database.entity.DepositEntity
import com.example.core.database.entity.DepositTransactionEntity
import com.example.core.database.entity.ExpenseCategoryEntity
import com.example.core.database.entity.ExpenseEntity
import com.example.core.database.entity.JournalEntryEntity
import com.example.core.database.entity.JournalLineEntity
import com.example.core.database.entity.OwnerProfileEntity
import com.example.core.database.entity.PaymentAllocationEntity
import com.example.core.database.entity.PaymentEntity
import com.example.core.database.entity.PaymentMethodEntity
import com.example.core.database.entity.PropertyEntity
import com.example.core.database.entity.ReminderEntity
import com.example.core.database.entity.RentTermEntity
import com.example.core.database.entity.TenancyEntity
import com.example.core.database.entity.TenantEntity
import com.example.core.database.entity.UnitEntity
import com.example.core.database.entity.UtilityMeterEntity
import com.example.core.database.entity.UtilityReadingEntity
import com.example.core.database.entity.UtilityTypeEntity

@Database(
    entities = [
        OwnerProfileEntity::class,
        PropertyEntity::class,
        UnitEntity::class,
        TenantEntity::class,
        TenancyEntity::class,
        RentTermEntity::class,
        ChargeEntity::class,
        ChargeAdjustmentEntity::class,
        UtilityTypeEntity::class,
        UtilityMeterEntity::class,
        UtilityReadingEntity::class,
        PaymentAllocationEntity::class,
        PaymentEntity::class,
        PaymentMethodEntity::class,
        DepositEntity::class,
        DepositTransactionEntity::class,
        AccountEntity::class,
        JournalEntryEntity::class,
        JournalLineEntity::class,
        ExpenseCategoryEntity::class,
        ExpenseEntity::class,
        AttachmentEntity::class,
        ReminderEntity::class,
        AuditLogEntity::class,
        AppSettingEntity::class,
        BackupHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class RentLedgerDatabase : RoomDatabase() {
    abstract fun propertyUnitDao(): PropertyUnitDao
    abstract fun tenantTenancyDao(): TenantTenancyDao
    abstract fun billingDao(): BillingDao
    abstract fun paymentDepositDao(): PaymentDepositDao
    abstract fun accountingDao(): AccountingDao
    abstract fun systemDao(): SystemDao

    companion object {
        const val DATABASE_NAME = "rentledger.db"

        fun applyDatabaseConstraintsAndSeed(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_tenancies_unit_active ON tenancies(unitId) WHERE status = 'ACTIVE'"
            )
            DatabaseSeeder.seedReferenceData(db)
        }
    }
}
