package com.example.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.backup.BackupManager
import com.example.core.database.DatabaseMigrations
import com.example.core.database.RentLedgerDatabase
import com.example.core.datastore.SettingsDataStore
import com.example.core.export.ReportExportEngine
import com.example.core.notifications.ReminderScheduler
import com.example.core.security.PinSecurityManager
import com.example.data.repository.AccountingRepositoryImpl
import com.example.data.repository.BillingRepositoryImpl
import com.example.data.repository.DepositRepositoryImpl
import com.example.data.repository.ExpenseRepositoryImpl
import com.example.data.repository.JournalPersistenceHelper
import com.example.data.repository.PaymentRepositoryImpl
import com.example.data.repository.PortfolioRepositoryImpl
import com.example.data.repository.SystemRepositoryImpl
import com.example.data.repository.TenantRepositoryImpl
import com.example.data.voucher.TransactionVoucherResolver
import com.example.domain.repository.AccountingRepository
import com.example.domain.repository.BillingRepository
import com.example.domain.repository.DepositRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PaymentRepository
import com.example.domain.repository.PortfolioRepository
import com.example.domain.repository.SystemRepository
import com.example.domain.repository.TenantRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class RentLedgerContainer(private val appContext: Context) {

    @Volatile
    private var _database: RentLedgerDatabase = buildDatabase()

    private fun buildDatabase(): RentLedgerDatabase {
        return Room.databaseBuilder(
            appContext,
            RentLedgerDatabase::class.java,
            RentLedgerDatabase.DATABASE_NAME
        )
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    RentLedgerDatabase.applyDatabaseConstraintsAndSeed(db)
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    RentLedgerDatabase.applyDatabaseConstraintsAndSeed(db)
                }
            })
            .build()
    }

    val restoreGeneration = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val restoreBannerMessage = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    @Synchronized
    fun reopenDatabase() {
        _database = buildDatabase()
        initRepositories()
        restoreGeneration.value += 1L
    }

    val settingsDataStore = SettingsDataStore(appContext)
    val pinSecurityManager = PinSecurityManager()
    val exportEngine = ReportExportEngine(appContext)
    val reminderScheduler = ReminderScheduler(appContext)
    val voucherResolver = TransactionVoucherResolver(databaseProvider = { _database })

    val backupManager = BackupManager(
        context = appContext,
        databaseProvider = { _database },
        databaseReopener = { reopenDatabase() }
    )

    lateinit var portfolioRepository: PortfolioRepository
        private set
    lateinit var tenantRepository: TenantRepository
        private set
    lateinit var billingRepository: BillingRepository
        private set
    lateinit var paymentRepository: PaymentRepository
        private set
    lateinit var depositRepository: DepositRepository
        private set
    lateinit var expenseRepository: ExpenseRepository
        private set
    lateinit var accountingRepository: AccountingRepository
        private set
    lateinit var systemRepository: SystemRepository
        private set
    private val resetMutex = Mutex()

    init {
        initRepositories()
    }

    private fun initRepositories() {
        val helper = JournalPersistenceHelper(_database)
        portfolioRepository = PortfolioRepositoryImpl(_database, helper)
        tenantRepository = TenantRepositoryImpl(_database, helper)
        billingRepository = BillingRepositoryImpl(_database, helper)
        paymentRepository = PaymentRepositoryImpl(_database, helper)
        depositRepository = DepositRepositoryImpl(_database, helper)
        expenseRepository = ExpenseRepositoryImpl(_database, helper)
        accountingRepository = AccountingRepositoryImpl(_database)
        systemRepository = SystemRepositoryImpl(_database)
    }

    suspend fun clearAllBusinessData() = resetMutex.withLock {
        withContext(Dispatchers.IO) {
            val db = _database
            db.runInTransaction {
                db.clearAllTables()
                RentLedgerDatabase.applyDatabaseConstraintsAndSeed(db.openHelper.writableDatabase)
            }
            File(appContext.filesDir, "attachments").deleteRecursively()
            File(appContext.filesDir, "receipts").deleteRecursively()
        }
    }
}
