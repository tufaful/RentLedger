package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupManager
import com.example.core.database.RentLedgerDatabase
import com.example.data.repository.BillingRepositoryImpl
import com.example.data.repository.JournalPersistenceHelper
import com.example.data.repository.PaymentRepositoryImpl
import com.example.data.repository.PortfolioRepositoryImpl
import com.example.data.repository.SystemRepositoryImpl
import com.example.data.repository.TenantRepositoryImpl
import com.example.domain.model.ChargeStatus
import com.example.domain.model.UnitStatus
import com.example.domain.model.ValidationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesRegressionTest {

    private lateinit var context: Context
    private lateinit var db: RentLedgerDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        db = buildDb()
    }

    private fun buildDb(): RentLedgerDatabase {
        return Room.databaseBuilder(context, RentLedgerDatabase::class.java, RentLedgerDatabase.DATABASE_NAME)
            .allowMainThreadQueries()
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    RentLedgerDatabase.applyDatabaseConstraintsAndSeed(db)
                }
            })
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        File(context.filesDir, "attachments").deleteRecursively()
        File(context.filesDir, "receipts").deleteRecursively()
        File(context.filesDir, "pre_restore").deleteRecursively()
    }

    @Test
    fun `reversing a rent charge releases unique key so same month can be re-billed`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)
        val billingRepo = BillingRepositoryImpl(db, helper)

        val prop = portfolioRepo.saveProperty(name = "Green View", address = "Banani", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "2A", floorNumber = "2", areaSqFt = 1200, bedrooms = 3, bathrooms = 2, defaultRentPoisha = 20000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Karim", mobileNumber = "01711111111", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 20000_00L, 40000_00L, 5, null, "")

        val firstCount = billingRepo.generateMonthlyRentCharges("2026-04")
        assertEquals(1, firstCount)
        val originalCharge = billingRepo.observeChargesForMonth("2026-04").first().single()

        billingRepo.reverseCharge(originalCharge.id, "Billing mistake")
        val afterReverse = db.billingDao().getChargeById(originalCharge.id)
        assertNotNull(afterReverse)
        assertEquals(ChargeStatus.REVERSED.name, afterReverse?.status)
        assertTrue(afterReverse?.chargeKey?.contains(":REV:") == true)

        val secondCount = billingRepo.generateMonthlyRentCharges("2026-04")
        assertEquals(1, secondCount)
        val activeCharges = billingRepo.observeChargesForMonth("2026-04").first().filter { it.status != ChargeStatus.REVERSED }
        assertEquals(1, activeCharges.size)
        assertTrue(activeCharges.single().id != originalCharge.id)
    }

    @Test
    fun `reversing ADVANCE_ADJUSTMENT restores tenant advance and reopens charge`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)
        val billingRepo = BillingRepositoryImpl(db, helper)
        val paymentRepo = PaymentRepositoryImpl(db, helper)

        val prop = portfolioRepo.saveProperty(name = "Skyline", address = "Gulshan", propertyType = "Apartment", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "5B", floorNumber = "5", areaSqFt = 1400, bedrooms = 3, bathrooms = 3, defaultRentPoisha = 15000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Nadia", mobileNumber = "01722222222", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 15000_00L, 30000_00L, 5, null, "")

        // Receive advance with no open charges
        paymentRepo.receivePayment(tenant.id, null, 15000_00L, "CASH", "ADV-1", "2026-03-01", "Advance", idempotencyKey = "adv-1")
        assertEquals(15000_00L, paymentRepo.observeTenantAdvanceBalance(tenant.id).first())

        billingRepo.generateMonthlyRentCharges("2026-04")
        val charge = billingRepo.observeChargesForMonth("2026-04").first().single()

        val applyEntryId = paymentRepo.applyTenantAdvanceToCharge(tenant.id, charge.id, 10000_00L, "2026-04-01")
        val activeAdvanceApps = db.accountingDao().observeActiveAdvanceApplications().first()
        assertTrue(activeAdvanceApps.any { it.id == applyEntryId && it.sourceType == "ADVANCE_ADJUSTMENT" })
        assertEquals(5000_00L, paymentRepo.observeTenantAdvanceBalance(tenant.id).first())
        assertEquals(10000_00L, db.billingDao().getChargeById(charge.id)?.paidAmountPoisha)

        // Reverse the ADVANCE_ADJUSTMENT journal entry
        paymentRepo.reverseAdvanceApplication(applyEntryId, "Undo mistake")
        assertEquals(15000_00L, paymentRepo.observeTenantAdvanceBalance(tenant.id).first())
        val reopenedCharge = db.billingDao().getChargeById(charge.id)
        assertEquals(0L, reopenedCharge?.paidAmountPoisha)
        assertEquals(ChargeStatus.UNPAID.name, reopenedCharge?.status)
    }

    @Test(expected = ValidationException::class)
    fun `archiving property with active tenancy is blocked`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)

        val prop = portfolioRepo.saveProperty(name = "Active Villa", address = "Dhanmondi", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "1A", floorNumber = "1", areaSqFt = 1100, bedrooms = 2, bathrooms = 2, defaultRentPoisha = 18000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Hasan", mobileNumber = "01733333333", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 18000_00L, 36000_00L, 5, null, "")

        portfolioRepo.archiveProperty(prop.id, archived = true)
    }

    @Test
    fun `refreshAutomatedReminders preserves dismissed reminders and deletes resolved ones`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)
        val billingRepo = BillingRepositoryImpl(db, helper)
        val paymentRepo = PaymentRepositoryImpl(db, helper)
        val systemRepo = SystemRepositoryImpl(db)

        val prop = portfolioRepo.saveProperty(name = "Reminder Estate", address = "Uttara", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "3C", floorNumber = "3", areaSqFt = 1000, bedrooms = 2, bathrooms = 2, defaultRentPoisha = 12000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Farhana", mobileNumber = "01744444444", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 12000_00L, 24000_00L, 5, null, "")

        billingRepo.generateMonthlyRentCharges("2026-04")
        val charge = billingRepo.observeChargesForMonth("2026-04").first().single()

        systemRepo.refreshAutomatedReminders(todayIso = "2026-04-06", isBengali = false, bengaliNumerals = false)
        val dueReminderId = "rem_due_${tenant.id}"
        assertNotNull(db.systemDao().getReminderById(dueReminderId))

        // Dismiss the reminder, then refresh again — it must stay dismissed
        systemRepo.dismissReminder(dueReminderId)
        systemRepo.refreshAutomatedReminders(todayIso = "2026-04-06", isBengali = false, bengaliNumerals = false)
        assertTrue(db.systemDao().getReminderById(dueReminderId)?.isDismissed == true)

        // Pay the charge in full, then refresh — the resolved reminder must be deleted
        paymentRepo.receivePayment(tenant.id, null, 12000_00L, "CASH", "RCP-9", "2026-04-06", "", idempotencyKey = "rem-pay-1")
        systemRepo.refreshAutomatedReminders(todayIso = "2026-04-06", isBengali = false, bengaliNumerals = false)
        assertNull(db.systemDao().getReminderById(dueReminderId))
    }

    @Test
    fun `streaming backup restore clears stale attachments and prunes pre_restore snapshots`() = runTest {
        var currentDb: RentLedgerDatabase = db
        val backupManager = BackupManager(
            context = context,
            databaseProvider = { currentDb },
            databaseReopener = { currentDb = buildDb() }
        )

        // Create backup with zero attachments
        val out = ByteArrayOutputStream()
        backupManager.createEncryptedBackup(out, "SafePass99", "clean.rledger")
        val bytes = out.toByteArray()

        // Drop stale attachment/receipt files and multiple old pre_restore snapshots
        val attDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val staleAtt = File(attDir, "stale.jpg").apply { writeText("old-photo") }
        val recDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val staleRec = File(recDir, "stale.pdf").apply { writeText("old-receipt") }
        val preDir = File(context.filesDir, "pre_restore").apply { mkdirs() }
        File(preDir, "pre_restore_1.db").apply { writeText("a"); setLastModified(1_000L) }
        File(preDir, "pre_restore_2.db").apply { writeText("b"); setLastModified(2_000L) }

        backupManager.restoreEncryptedBackup(ByteArrayInputStream(bytes), "SafePass99", "clean.rledger")

        assertFalse(staleAtt.exists())
        assertFalse(staleRec.exists())
        val remainingSnapshots = preDir.listFiles { f -> f.name.startsWith("pre_restore_") }.orEmpty()
        assertEquals(1, remainingSnapshots.size)
        currentDb.close()
    }

    @Test
    fun `audit logs retain only entries within 7 days and up to 100 newest records`() = runTest {
        val now = System.currentTimeMillis()
        val systemDao = db.systemDao()
        val systemRepo = SystemRepositoryImpl(db)
        val helper = JournalPersistenceHelper(db)

        // Insert an 8-day-old entry and a 2-day-old entry
        systemDao.insertAuditLog(
            com.example.core.database.entity.AuditLogEntity(
                id = "old-8d",
                action = "CREATE",
                entityType = "PROPERTY",
                entityId = "p-old",
                detailsJson = """{"summary":"expired log"}""",
                createdAt = now - (8L * 24L * 60L * 60L * 1000L)
            )
        )
        systemDao.insertAuditLog(
            com.example.core.database.entity.AuditLogEntity(
                id = "recent-2d",
                action = "CREATE",
                entityType = "PROPERTY",
                entityId = "p-recent",
                detailsJson = """{"summary":"recent log"}""",
                createdAt = now - (2L * 24L * 60L * 60L * 1000L)
            )
        )

        systemRepo.pruneAuditLogs(nowMillis = now)
        val afterAgePrune = systemRepo.observeAuditLogs().first()
        assertEquals(1, afterAgePrune.size)
        assertEquals("recent-2d", afterAgePrune.single().id)

        // Insert 110 fresh logs via helper.logAudit and verify strictly capped at 100 newest
        for (i in 1..110) {
            helper.logAudit("UPDATE", "UNIT", "u-$i", "Update $i")
        }
        val afterCountPrune = systemRepo.observeAuditLogs().first()
        assertEquals(100, afterCountPrune.size)
        assertTrue(afterCountPrune.none { it.entityId == "p-recent" })
        assertEquals("u-110", afterCountPrune.first().entityId)
    }
}
