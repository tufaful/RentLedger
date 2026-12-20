package com.example.data.repository

import com.example.core.common.DateUtil
import com.example.core.database.RentLedgerDatabase
import com.example.data.mapper.toDomain
import com.example.domain.accounting.AccountingEngine
import com.example.domain.model.Account
import com.example.domain.model.ChargeType
import com.example.domain.model.DashboardSummary
import com.example.domain.model.JournalEntryWithLines
import com.example.domain.model.MonthlyChartPoint
import com.example.domain.model.TrialBalanceReport
import com.example.domain.repository.AccountingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class AccountingRepositoryImpl(
    private val db: RentLedgerDatabase
) : AccountingRepository {

    private val accountingDao = db.accountingDao()
    private val propertyDao = db.propertyUnitDao()
    private val billingDao = db.billingDao()
    private val paymentDao = db.paymentDepositDao()
    private val tenancyDao = db.tenantTenancyDao()

    override fun observeAccounts(): Flow<List<Account>> =
        accountingDao.observeAccounts().map { list -> list.map { it.toDomain() } }

    override fun observeJournalEntriesWithLines(): Flow<List<JournalEntryWithLines>> {
        return combine(
            accountingDao.observeJournalEntries(),
            accountingDao.observeAllJournalLines()
        ) { entries, lines ->
            val linesByEntry = lines.groupBy { it.journalEntryId }
            entries.map { entry ->
                JournalEntryWithLines(
                    entry = entry.toDomain(),
                    lines = linesByEntry[entry.id].orEmpty().map { it.toDomain() }
                )
            }
        }
    }

    override fun observeTrialBalance(): Flow<TrialBalanceReport> {
        return combine(
            accountingDao.observeAccounts(),
            accountingDao.observeAllJournalLines()
        ) { accounts, lines ->
            AccountingEngine.computeTrialBalance(
                accounts = accounts.map { it.toDomain() },
                allLines = lines.map { it.toDomain() }
            )
        }
    }

    override fun observeDashboardSummary(
        selectedPropertyId: String?,
        billingMonth: String,
        annualMode: Boolean
    ): Flow<DashboardSummary> {
        val corePortfolioFlow = combine(
            propertyDao.observeActiveProperties(),
            propertyDao.observeAllUnits(),
            tenancyDao.observeAllTenancies(),
            billingDao.observeAllCharges()
        ) { properties, units, tenancies, charges ->
            QuadPortfolio(properties, units, tenancies, charges)
        }

        val financialFlow = combine(
            paymentDao.observeAllDeposits(),
            accountingDao.observeAllExpenses(),
            accountingDao.observeAccounts(),
            observeJournalEntriesWithLines(),
            paymentDao.observeAllPayments()
        ) { deposits, expenses, accounts, entries, payments ->
            PentaFinancial(deposits, expenses, accounts, entries, payments)
        }

        return combine(corePortfolioFlow, financialFlow) { portfolio, financial ->
            val activeProps = if (selectedPropertyId == null) {
                portfolio.properties
            } else {
                portfolio.properties.filter { it.id == selectedPropertyId }
            }

            val relevantUnits = portfolio.units.filter { unit ->
                unit.status != "ARCHIVED" &&
                    (selectedPropertyId == null || unit.propertyId == selectedPropertyId)
            }
            val occupiedCount = relevantUnits.count { it.status == "OCCUPIED" }
            val vacantCount = relevantUnits.count { it.status == "VACANT" }
            val maintenanceCount = relevantUnits.count { it.status == "MAINTENANCE" }

            val periodPrefix = if (annualMode) billingMonth.take(4) else billingMonth

            val validCharges = portfolio.charges.filter { ch ->
                ch.status != "REVERSED" &&
                    (selectedPropertyId == null || ch.propertyId == selectedPropertyId)
            }
            val periodCharges = validCharges.filter { it.billingMonth.startsWith(periodPrefix) }
            val currentMonthRentBilled = periodCharges
                .filter { it.chargeType == ChargeType.RENT.name }
                .sumOf { it.netAmountPoisha }
            val periodCollected = periodCharges.sumOf { it.paidAmountPoisha }
            val totalOutstanding = validCharges.sumOf {
                (it.netAmountPoisha - it.paidAmountPoisha).coerceAtLeast(0L)
            }

            val unitTenancyIds = portfolio.tenancies
                .filter { t -> relevantUnits.any { u -> u.id == t.unitId } }
                .map { it.id }
                .toSet()

            val cashCollected = financial.payments
                .filter { p ->
                    p.status != "REVERSED" &&
                        p.transactionDateIso.startsWith(periodPrefix) &&
                        (selectedPropertyId == null || (p.tenancyId != null && p.tenancyId in unitTenancyIds))
                }
                .sumOf { it.totalAmountPoisha }

            val securityDepositHeld = financial.deposits
                .filter { selectedPropertyId == null || it.tenancyId in unitTenancyIds }
                .sumOf { it.heldBalancePoisha }

            val periodExpenses = financial.expenses
                .filter { exp ->
                    exp.status == "POSTED" &&
                        exp.expenseDateIso.startsWith(periodPrefix) &&
                        (selectedPropertyId == null || exp.propertyId == selectedPropertyId)
                }
                .sumOf { it.amountPoisha }

            val advAcc = financial.accounts.firstOrNull {
                it.code == AccountingEngine.AccountCodes.TENANT_ADVANCE_LIABILITY
            }
            val advBalance = if (advAcc != null) {
                val advLines = financial.entries.flatMap { it.lines }
                    .filter {
                        it.accountId == advAcc.id &&
                            (selectedPropertyId == null || it.propertyId == selectedPropertyId)
                    }
                AccountingEngine.computeAccountBalance(advAcc.toDomain(), advLines).coerceAtLeast(0L)
            } else 0L

            val chartMonths = DateUtil.lastNMonths(billingMonth, 6)
            val chartPoints = chartMonths.map { month ->
                val mCharges = validCharges.filter { it.billingMonth == month }
                MonthlyChartPoint(
                    billingMonth = month,
                    collectedPoisha = mCharges.sumOf { it.paidAmountPoisha },
                    outstandingPoisha = mCharges.sumOf { (it.netAmountPoisha - it.paidAmountPoisha).coerceAtLeast(0L) }
                )
            }

            val filteredEntries = if (selectedPropertyId == null) {
                financial.entries.take(10)
            } else {
                financial.entries.filter { entry ->
                    entry.lines.any { it.propertyId == selectedPropertyId }
                }.take(10)
            }

            DashboardSummary(
                totalProperties = activeProps.size,
                totalUnits = relevantUnits.size,
                occupiedUnits = occupiedCount,
                vacantUnits = vacantCount,
                maintenanceUnits = maintenanceCount,
                currentMonthRentBilledPoisha = currentMonthRentBilled,
                totalRentCollectionPoisha = cashCollected,
                outstandingReceivablesPoisha = totalOutstanding,
                securityDepositLiabilityPoisha = securityDepositHeld,
                tenantAdvanceLiabilityPoisha = advBalance,
                totalExpensesPoisha = periodExpenses,
                netOperatingIncomePoisha = cashCollected - periodExpenses,
                chartPoints = chartPoints,
                recentEntries = filteredEntries,
                totalCashCollectedPoisha = cashCollected
            )
        }
    }

    private data class QuadPortfolio(
        val properties: List<com.example.core.database.entity.PropertyEntity>,
        val units: List<com.example.core.database.entity.UnitEntity>,
        val tenancies: List<com.example.core.database.entity.TenancyEntity>,
        val charges: List<com.example.core.database.entity.ChargeEntity>
    )

    private data class PentaFinancial(
        val deposits: List<com.example.core.database.entity.DepositEntity>,
        val expenses: List<com.example.core.database.entity.ExpenseEntity>,
        val accounts: List<com.example.core.database.entity.AccountEntity>,
        val entries: List<JournalEntryWithLines>,
        val payments: List<com.example.core.database.entity.PaymentEntity>
    )
}
