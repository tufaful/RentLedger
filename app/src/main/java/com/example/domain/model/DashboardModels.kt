package com.example.domain.model

data class MonthlyChartPoint(
    val billingMonth: String,
    val collectedPoisha: Long,
    val outstandingPoisha: Long
)

data class AccountBalanceRow(
    val account: Account,
    val totalDebitPoisha: Long,
    val totalCreditPoisha: Long,
    val netBalancePoisha: Long
)

data class TrialBalanceReport(
    val rows: List<AccountBalanceRow>,
    val totalDebitPoisha: Long,
    val totalCreditPoisha: Long
) {
    val isBalanced: Boolean get() = totalDebitPoisha == totalCreditPoisha
}

data class DashboardSummary(
    val totalProperties: Int,
    val totalUnits: Int,
    val occupiedUnits: Int,
    val vacantUnits: Int,
    val maintenanceUnits: Int,
    val currentMonthRentBilledPoisha: Long,
    val totalRentCollectionPoisha: Long,
    val outstandingReceivablesPoisha: Long,
    val securityDepositLiabilityPoisha: Long,
    val tenantAdvanceLiabilityPoisha: Long,
    val totalExpensesPoisha: Long,
    val netOperatingIncomePoisha: Long,
    val chartPoints: List<MonthlyChartPoint>,
    val recentEntries: List<JournalEntryWithLines>,
    val totalCashCollectedPoisha: Long = totalRentCollectionPoisha
)

data class TenantFinancialSummary(
    val tenant: Tenant,
    val activeTenancy: Tenancy?,
    val totalBilledPoisha: Long,
    val totalPaidPoisha: Long,
    val outstandingPoisha: Long,
    val advanceBalancePoisha: Long,
    val securityDepositHeldPoisha: Long
)

data class PropertyFinancialSummary(
    val property: Property,
    val totalUnits: Int,
    val occupiedUnits: Int,
    val vacantUnits: Int,
    val billedPoisha: Long,
    val collectedPoisha: Long,
    val outstandingPoisha: Long,
    val expensesPoisha: Long,
    val netIncomePoisha: Long
)
