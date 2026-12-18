package com.example.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit Room database migrations for rentledger.db.
 * Never use fallbackToDestructiveMigration in production.
 */
object DatabaseMigrations {
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()

    fun ensurePartialIndexes(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_tenancies_unit_active ON tenancies(unitId) WHERE status = 'ACTIVE'"
        )
    }
}
