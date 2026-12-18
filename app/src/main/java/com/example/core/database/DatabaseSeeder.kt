package com.example.core.database

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Seeds essential accounting chart of accounts, payment methods, utility types,
 * and expense categories using SQLite INSERT OR IGNORE.
 * Contains ZERO fake properties, tenants, or financial transactions.
 */
object DatabaseSeeder {

    fun seedReferenceData(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()

        val accounts = listOf(
            listOf("acc_1010", "1010", "Cash on Hand", "ASSET", "DEBIT"),
            listOf("acc_1020", "1020", "Bank Account", "ASSET", "DEBIT"),
            listOf("acc_1030", "1030", "Mobile Banking (bKash)", "ASSET", "DEBIT"),
            listOf("acc_1031", "1031", "Mobile Banking (Nagad)", "ASSET", "DEBIT"),
            listOf("acc_1032", "1032", "Mobile Banking (Rocket)", "ASSET", "DEBIT"),
            listOf("acc_1033", "1033", "Other Mobile Financial Services", "ASSET", "DEBIT"),
            listOf("acc_1100", "1100", "Tenant Receivables", "ASSET", "DEBIT"),
            listOf("acc_2100", "2100", "Security Deposit Liability", "LIABILITY", "CREDIT"),
            listOf("acc_2200", "2200", "Tenant Advance Liability", "LIABILITY", "CREDIT"),
            listOf("acc_4010", "4010", "Rental Income", "INCOME", "CREDIT"),
            listOf("acc_4020", "4020", "Utility Recovery", "INCOME", "CREDIT"),
            listOf("acc_4030", "4030", "Service Charge Income", "INCOME", "CREDIT"),
            listOf("acc_4090", "4090", "Other Income", "INCOME", "CREDIT"),
            listOf("acc_5010", "5010", "Maintenance Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5020", "5020", "Repair Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5030", "5030", "Cleaning Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5040", "5040", "Security Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5050", "5050", "Electricity Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5060", "5060", "Water Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5070", "5070", "Property Management Expense", "EXPENSE", "DEBIT"),
            listOf("acc_5090", "5090", "Other Expenses", "EXPENSE", "DEBIT")
        )
        accounts.forEach { (id, code, name, type, normal) ->
            db.execSQL(
                """
                INSERT OR IGNORE INTO accounts (id, code, name, accountType, normalBalance, isSystemAccount, isActive, createdAt)
                VALUES (?, ?, ?, ?, ?, 1, 1, ?)
                """.trimIndent(),
                arrayOf<Any>(id, code, name, type, normal, now)
            )
        }

        val paymentMethods = listOf(
            listOf("pm_cash", "CASH", "Cash", "acc_1010"),
            listOf("pm_bank", "BANK", "Bank Transfer", "acc_1020"),
            listOf("pm_bkash", "BKASH", "bKash", "acc_1030"),
            listOf("pm_nagad", "NAGAD", "Nagad", "acc_1031"),
            listOf("pm_rocket", "ROCKET", "Rocket", "acc_1032"),
            listOf("pm_other", "OTHER_MFS", "Other MFS", "acc_1033")
        )
        paymentMethods.forEach { (id, code, display, accId) ->
            db.execSQL(
                """
                INSERT OR IGNORE INTO payment_methods (id, code, displayName, accountId, isActive)
                VALUES (?, ?, ?, ?, 1)
                """.trimIndent(),
                arrayOf(id, code, display, accId)
            )
        }

        val utilityTypes = listOf(
            arrayOf<Any>("ut_elec", "Electricity", "ELECTRICITY", "METERED", 1029L, "kWh", now),
            arrayOf<Any>("ut_gas", "Gas", "GAS", "FIXED", 108000L, "month", now),
            arrayOf<Any>("ut_water", "Water", "WATER", "FIXED", 50000L, "month", now),
            arrayOf<Any>("ut_internet", "Internet", "INTERNET", "FIXED", 80000L, "month", now),
            arrayOf<Any>("ut_service", "Service Charge", "SERVICE_CHARGE", "FIXED", 50000L, "month", now),
            arrayOf<Any>("ut_cleaning", "Cleaning Charge", "CLEANING", "FIXED", 30000L, "month", now)
        )
        utilityTypes.forEach { args ->
            db.execSQL(
                """
                INSERT OR IGNORE INTO utility_types (id, name, category, billingMode, defaultRatePoishaPerUnit, unitLabel, isActive, createdAt)
                VALUES (?, ?, ?, ?, ?, ?, 1, ?)
                """.trimIndent(),
                args
            )
        }

        val expenseCategories = listOf(
            listOf("ec_maint", "MAINTENANCE", "Maintenance", "acc_5010"),
            listOf("ec_repair", "REPAIR", "Repair", "acc_5020"),
            listOf("ec_clean", "CLEANING", "Cleaning", "acc_5030"),
            listOf("ec_sec", "SECURITY", "Security", "acc_5040"),
            listOf("ec_elec", "ELECTRICITY", "Electricity", "acc_5050"),
            listOf("ec_water", "WATER", "Water", "acc_5060"),
            listOf("ec_mgmt", "MANAGEMENT", "Property Management", "acc_5070"),
            listOf("ec_other", "OTHER", "Other Expenses", "acc_5090")
        )
        expenseCategories.forEach { (id, code, name, accId) ->
            db.execSQL(
                """
                INSERT OR IGNORE INTO expense_categories (id, code, name, expenseAccountId, isSystem)
                VALUES (?, ?, ?, ?, 1)
                """.trimIndent(),
                arrayOf(id, code, name, accId)
            )
        }
    }
}
