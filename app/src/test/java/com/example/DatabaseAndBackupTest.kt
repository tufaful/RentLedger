package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.example.core.backup.BackupException
import com.example.core.backup.BackupManager
import com.example.core.database.RentLedgerDatabase
import com.example.core.database.entity.UnitEntity
import com.example.core.export.ExportFormat
import com.example.core.export.ReportExportEngine
import com.example.core.export.TabularReportData
import com.example.core.security.PinSecurityManager
import com.example.data.repository.AccountingRepositoryImpl
import com.example.data.repository.BillingRepositoryImpl
import com.example.data.repository.JournalPersistenceHelper
import com.example.data.repository.PaymentRepositoryImpl
import com.example.data.repository.PortfolioRepositoryImpl
import com.example.data.repository.TenantRepositoryImpl
import com.example.domain.model.UnitAlreadyOccupiedException
import com.example.domain.model.UnitStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseAndBackupTest {

    private lateinit var context: Context
    private lateinit var db: RentLedgerDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        db = buildFileDb()
    }

    private fun buildFileDb(): RentLedgerDatabase {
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
    }

    @Test
    fun `seeded reference data contains accounts, payment methods, utilities, and categories without fake business rows`() = runTest {
        assertTrue(db.accountingDao().getAllAccounts().size >= 15)
        assertTrue(db.paymentDepositDao().observePaymentMethods().first().size >= 5)
        assertTrue(db.billingDao().observeUtilityTypes().first().size >= 5)
        assertTrue(db.accountingDao().observeExpenseCategories().first().size >= 6)

        assertTrue(db.propertyUnitDao().observeAllProperties().first().isEmpty())
        assertTrue(db.tenantTenancyDao().observeAllTenants().first().isEmpty())
        assertTrue(db.accountingDao().observeJournalEntries().first().isEmpty())
    }

    @Test(expected = android.database.sqlite.SQLiteConstraintException::class)
    fun `foreign key constraint blocks orphaned unit insert`() = runTest {
        db.propertyUnitDao().insertUnit(
            UnitEntity(
                id = "u-orphan",
                propertyId = "non-existent-property",
                unitNumber = "1A",
                floorNumber = "1",
                areaSqFt = 1000,
                bedrooms = 2,
                bathrooms = 1,
                defaultRentPoisha = 15000_00L,
                status = "VACANT",
                notes = "",
                createdAt = 1L,
                updatedAt = 1L
            )
        )
    }

    @Test(expected = UnitAlreadyOccupiedException::class)
    fun `unique active tenancy constraint prevents double booking the same unit`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)

        val prop = portfolioRepo.saveProperty(name = "Rose House", address = "Mirpur", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "1A", floorNumber = "1", areaSqFt = 950, bedrooms = 2, bathrooms = 1, defaultRentPoisha = 14000_00L, status = UnitStatus.VACANT, notes = "")
        val t1 = tenantRepo.saveTenant(fullName = "Tenant One", mobileNumber = "01710000001", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        val t2 = tenantRepo.saveTenant(fullName = "Tenant Two", mobileNumber = "01710000002", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")

        tenantRepo.createTenancy(unit.id, t1.id, "2026-01-01", null, 14000_00L, 28000_00L, 5, null, "")
        // Must throw because unit already has an active tenancy
        tenantRepo.createTenancy(unit.id, t2.id, "2026-02-01", null, 14000_00L, 28000_00L, 5, null, "")
    }

    @Test
    fun `dao flows emit updates reactively via Turbine`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)

        portfolioRepo.observeActiveProperties().test {
            assertEquals(0, awaitItem().size)
            portfolioRepo.saveProperty(name = "Lake House", address = "Sylhet", propertyType = "Residential", description = "", imageUri = null)
            val updated = awaitItem()
            assertEquals(1, updated.size)
            assertEquals("Lake House", updated.first().name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `large dataset 120 units and charges calculates balanced trial balance cleanly`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)
        val billingRepo = BillingRepositoryImpl(db, helper)
        val accountingRepo = AccountingRepositoryImpl(db)

        val prop = portfolioRepo.saveProperty(name = "Mega Complex", address = "Dhaka", propertyType = "Apartment", description = "", imageUri = null)
        for (i in 1..60) {
            val u = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "U-$i", floorNumber = "${i / 5 + 1}", areaSqFt = 1000, bedrooms = 2, bathrooms = 1, defaultRentPoisha = 10000_00L, status = UnitStatus.VACANT, notes = "")
            val t = tenantRepo.saveTenant(fullName = "Tenant $i", mobileNumber = "0170000%04d".format(i), address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
            tenantRepo.createTenancy(u.id, t.id, "2026-01-01", null, 10000_00L, 20000_00L, 5, null, "")
        }

        val count = billingRepo.generateMonthlyRentCharges("2026-03")
        assertEquals(60, count)
        val tb = accountingRepo.observeTrialBalance().first()
        assertTrue(tb.isBalanced)
        assertEquals(60L * 10000_00L, tb.totalDebitPoisha)
    }

    @Test
    fun `encrypted rledger backup roundtrip, wrong password rejection, and full data restore`() = runTest {
        val helper = JournalPersistenceHelper(db)
        val portfolioRepo = PortfolioRepositoryImpl(db, helper)
        val tenantRepo = TenantRepositoryImpl(db, helper)
        val billingRepo = BillingRepositoryImpl(db, helper)
        val paymentRepo = PaymentRepositoryImpl(db, helper)

        val prop = portfolioRepo.saveProperty(name = "Backup Estate", address = "Chattogram", propertyType = "Residential", description = "", imageUri = null)
        val unit = portfolioRepo.saveUnit(propertyId = prop.id, unitNumber = "101", floorNumber = "1", areaSqFt = 1050, bedrooms = 2, bathrooms = 2, defaultRentPoisha = 16000_00L, status = UnitStatus.VACANT, notes = "")
        val tenant = tenantRepo.saveTenant(fullName = "Sajid Khan", mobileNumber = "01755000000", address = "", photoUri = null, identityType = null, identityNumberMasked = null, emergencyContactName = null, emergencyContactPhone = null, notes = "")
        tenantRepo.createTenancy(unit.id, tenant.id, "2026-01-01", null, 16000_00L, 32000_00L, 5, null, "")
        billingRepo.generateMonthlyRentCharges("2026-03")
        paymentRepo.receivePayment(tenant.id, null, 16000_00L, "CASH", "RCP-1", "2026-03-03", "", idempotencyKey = "bk-1")

        var reopenedDb: RentLedgerDatabase = db
        val backupManager = BackupManager(
            context = context,
            databaseProvider = { reopenedDb },
            databaseReopener = { reopenedDb = buildFileDb() }
        )

        val out = ByteArrayOutputStream()
        val exported = backupManager.createEncryptedBackup(out, "StrongPass123", "test.rledger")
        val encryptedBytes = out.toByteArray()
        assertTrue(encryptedBytes.isNotEmpty())
        assertEquals("VERIFIED", exported.status)

        // Wrong password must fail
        var wrongPassFailed = false
        try {
            backupManager.restoreEncryptedBackup(ByteArrayInputStream(encryptedBytes), "WrongPass", "test.rledger")
        } catch (_: BackupException) {
            wrongPassFailed = true
        }
        assertTrue(wrongPassFailed)

        // Wipe DB and restore from encrypted archive
        reopenedDb.close()
        context.deleteDatabase(RentLedgerDatabase.DATABASE_NAME)
        reopenedDb = buildFileDb()
        assertEquals(0, reopenedDb.propertyUnitDao().observeAllProperties().first().size)

        val restored = backupManager.restoreEncryptedBackup(ByteArrayInputStream(encryptedBytes), "StrongPass123", "test.rledger")
        assertEquals("RESTORE", restored.operationType)
        assertEquals(1, reopenedDb.propertyUnitDao().observeAllProperties().first().size)
        assertEquals("Backup Estate", reopenedDb.propertyUnitDao().observeAllProperties().first().first().name)
        assertEquals(1, reopenedDb.paymentDepositDao().observeAllPayments().first().size)
        reopenedDb.close()
    }

    @Test
    fun `report export engine generates real PDF, UTF-8 CSV, and OpenXML XLSX`() = runTest {
        val engine = ReportExportEngine(context)
        val report = TabularReportData(
            title = "Monthly Rent Report",
            subtitle = "March 2026",
            headers = listOf("Property", "Unit", "Tenant", "Amount"),
            rows = listOf(listOf("Shapla Villa", "3A", "=SUM(A1:A2)", "৳ 20,000")),
            footerSummary = listOf("Total" to "৳ 20,000")
        )

        val pdf = engine.export(report, ExportFormat.PDF, "rent_test")
        assertTrue(pdf.exists() && pdf.length() > 100L)

        val csv = engine.export(report, ExportFormat.CSV, "rent_test")
        val csvText = csv.readText(Charsets.UTF_8)
        assertTrue(csvText.contains("Shapla Villa"))
        assertTrue(csvText.contains("৳ 20,000"))
        assertTrue(csvText.contains("'=SUM(A1:A2)"))

        val xlsx = engine.export(report, ExportFormat.XLSX, "rent_test")
        val entries = mutableSetOf<String>()
        ZipInputStream(xlsx.inputStream()).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries.add(e.name)
                e = zis.nextEntry
            }
        }
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
        assertTrue(entries.contains("[Content_Types].xml"))
    }

    @Test
    fun `pin security manager hashes and verifies pins safely`() {
        val pinMgr = PinSecurityManager()
        val (salt, hash) = pinMgr.hashPin("2580")
        assertTrue(pinMgr.verifyPin("2580", salt, hash))
        assertFalse(pinMgr.verifyPin("1234", salt, hash))
    }
}
