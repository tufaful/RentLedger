package com.example.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.feature.backup.BackupViewModel
import com.example.feature.billing.BillingViewModel
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.deposits.DepositsViewModel
import com.example.feature.expenses.ExpensesViewModel
import com.example.feature.ledger.LedgerViewModel
import com.example.feature.payments.PaymentsViewModel
import com.example.feature.properties.PropertiesViewModel
import com.example.feature.reminders.RemindersViewModel
import com.example.feature.reports.ReportsViewModel
import com.example.feature.settings.SettingsViewModel
import com.example.feature.tenants.TenantsViewModel

class RentLedgerViewModelFactory(
    private val container: RentLedgerContainer
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(
                portfolioRepository = container.portfolioRepository,
                accountingRepository = container.accountingRepository
            ) as T

            modelClass.isAssignableFrom(PropertiesViewModel::class.java) -> PropertiesViewModel(
                portfolioRepository = container.portfolioRepository,
                tenantRepository = container.tenantRepository
            ) as T

            modelClass.isAssignableFrom(TenantsViewModel::class.java) -> TenantsViewModel(
                tenantRepository = container.tenantRepository,
                portfolioRepository = container.portfolioRepository,
                billingRepository = container.billingRepository,
                paymentRepository = container.paymentRepository,
                accountingRepository = container.accountingRepository
            ) as T

            modelClass.isAssignableFrom(PaymentsViewModel::class.java) -> PaymentsViewModel(
                tenantRepository = container.tenantRepository,
                billingRepository = container.billingRepository,
                paymentRepository = container.paymentRepository
            ) as T

            modelClass.isAssignableFrom(BillingViewModel::class.java) -> BillingViewModel(
                billingRepository = container.billingRepository,
                tenantRepository = container.tenantRepository,
                portfolioRepository = container.portfolioRepository
            ) as T

            modelClass.isAssignableFrom(LedgerViewModel::class.java) -> LedgerViewModel(
                accountingRepository = container.accountingRepository
            ) as T

            modelClass.isAssignableFrom(DepositsViewModel::class.java) -> DepositsViewModel(
                depositRepository = container.depositRepository,
                tenantRepository = container.tenantRepository,
                portfolioRepository = container.portfolioRepository,
                paymentRepository = container.paymentRepository,
                billingRepository = container.billingRepository
            ) as T

            modelClass.isAssignableFrom(ExpensesViewModel::class.java) -> ExpensesViewModel(
                expenseRepository = container.expenseRepository,
                portfolioRepository = container.portfolioRepository,
                paymentRepository = container.paymentRepository
            ) as T

            modelClass.isAssignableFrom(ReportsViewModel::class.java) -> ReportsViewModel(
                portfolioRepository = container.portfolioRepository,
                tenantRepository = container.tenantRepository,
                billingRepository = container.billingRepository,
                paymentRepository = container.paymentRepository,
                depositRepository = container.depositRepository,
                expenseRepository = container.expenseRepository,
                accountingRepository = container.accountingRepository,
                exportEngine = container.exportEngine,
                settingsDataStore = container.settingsDataStore
            ) as T

            modelClass.isAssignableFrom(RemindersViewModel::class.java) -> RemindersViewModel(
                systemRepository = container.systemRepository
            ) as T

            modelClass.isAssignableFrom(BackupViewModel::class.java) -> BackupViewModel(
                backupManager = container.backupManager,
                systemRepositoryProvider = { container.systemRepository },
                onRestoreSuccess = { message -> container.restoreBannerMessage.value = message }
            ) as T

            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(
                settingsDataStore = container.settingsDataStore,
                pinSecurityManager = container.pinSecurityManager,
                portfolioRepository = container.portfolioRepository,
                systemRepository = container.systemRepository,
                onClearAllBusinessData = { container.clearAllBusinessData() }
            ) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
