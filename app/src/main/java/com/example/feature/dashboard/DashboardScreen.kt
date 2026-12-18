package com.example.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.domain.model.DashboardSummary
import com.example.domain.model.MonthlyChartPoint
import kotlin.math.max

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    bengaliNumerals: Boolean,
    onNavigateToLedger: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTenants: () -> Unit,
    onNavigateToCollect: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToBilling: () -> Unit,
    onNavigateToDeposits: () -> Unit,
    onNavigateToReports: () -> Unit,
    onInspectTransaction: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        LoadingStateView(modifier = modifier.fillMaxSize())
        return
    }

    val summary = state.summary ?: return

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DashboardHeaderFilters(
                state = state,
                onAnnualModeChange = viewModel::setAnnualMode,
                onSelectProperty = viewModel::selectProperty
            )
        }

        item {
            HeroNoiCard(
                summary = summary,
                periodLabel = if (state.annualMode) {
                    DateUtil.formatMonthYear(state.billingMonth, short = true).split(" ").lastOrNull() ?: state.billingMonth.take(4)
                } else {
                    DateUtil.formatMonthYear(state.billingMonth, short = true)
                },
                bengaliNumerals = bengaliNumerals,
                onIncomeClick = onNavigateToCollect,
                onExpenseClick = onNavigateToExpenses
            )
        }

        item {
            QuickActionsStrip(
                onCollectClick = onNavigateToCollect,
                onExpenseClick = onNavigateToExpenses,
                onBillingClick = onNavigateToBilling,
                onDepositsClick = onNavigateToDeposits,
                onReportsClick = onNavigateToReports
            )
        }

        item {
            CompactMetricGrid(
                summary = summary,
                annualMode = state.annualMode,
                bengaliNumerals = bengaliNumerals,
                onOccupancyClick = onNavigateToProperties,
                onBillingClick = onNavigateToBilling,
                onReceivablesClick = onNavigateToTenants,
                onDepositsClick = onNavigateToDeposits
            )
        }

        item {
            CollectionChartCard(chartPoints = summary.chartPoints)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.recent_transactions),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (summary.recentEntries.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.tap_for_details),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onNavigateToLedger,
                    modifier = Modifier.testTag("dashboard_view_ledger_button")
                ) {
                    Text(stringResource(R.string.view_ledger))
                }
            }
        }

        if (summary.recentEntries.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.Apartment,
                    title = stringResource(R.string.no_financial_activity),
                    description = stringResource(R.string.no_financial_activity_desc),
                    actionLabel = stringResource(R.string.add_property),
                    onAction = onNavigateToProperties
                )
            }
        } else {
            item {
                LedgerCard {
                    summary.recentEntries.take(6).forEachIndexed { idx, item ->
                        val totalAmt = item.lines.sumOf { it.debitPoisha }
                        val isCreditIncome = item.entry.sourceType in listOf("PAYMENT", "DEPOSIT_RECEIVE")
                        val isExpense = item.entry.sourceType in listOf("EXPENSE", "DEPOSIT_REFUND")
                        Surface(
                            onClick = { onInspectTransaction(item.entry.id) },
                            color = Color.Transparent,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recent_tx_${item.entry.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val badgeBg = when {
                                        isCreditIncome -> MaterialTheme.colorScheme.tertiaryContainer
                                        isExpense -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    }
                                    val badgeFg = when {
                                        isCreditIncome -> MaterialTheme.colorScheme.onTertiaryContainer
                                        isExpense -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(badgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isExpense) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                            contentDescription = null,
                                            tint = badgeFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.entry.description,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${DateUtil.formatDisplayDate(item.entry.transactionDateIso)} • ${item.entry.entryNumber}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                MoneyText(
                                    formatted = MoneyFormatter.formatBdt(
                                        amountPoisha = if (isExpense) -totalAmt else totalAmt,
                                        showSign = isCreditIncome,
                                        bengaliNumerals = bengaliNumerals
                                    ),
                                    color = when {
                                        isCreditIncome -> MaterialTheme.colorScheme.tertiary
                                        isExpense -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.transaction_details),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < summary.recentEntries.take(6).lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeaderFilters(
    state: DashboardUiState,
    onAnnualModeChange: (Boolean) -> Unit,
    onSelectProperty: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.portfolio_overview),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.testTag("period_segmented_row")) {
                SegmentedButton(
                    selected = !state.annualMode,
                    onClick = { onAnnualModeChange(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("period_monthly_button")
                ) {
                    Text(stringResource(R.string.monthly), style = MaterialTheme.typography.labelSmall)
                }
                SegmentedButton(
                    selected = state.annualMode,
                    onClick = { onAnnualModeChange(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("period_annual_button")
                ) {
                    Text(stringResource(R.string.annual), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = state.selectedPropertyId == null,
                onClick = { onSelectProperty(null) },
                label = { Text(stringResource(R.string.all_properties)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("filter_all_properties")
            )
            state.properties.forEach { prop ->
                FilterChip(
                    selected = state.selectedPropertyId == prop.id,
                    onClick = { onSelectProperty(prop.id) },
                    label = { Text(prop.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("filter_property_${prop.id}")
                )
            }
        }
    }
}

@Composable
private fun HeroNoiCard(
    summary: DashboardSummary,
    periodLabel: String,
    bengaliNumerals: Boolean,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.net_operating_income)} • $periodLabel",
                    style = MaterialTheme.typography.labelMedium
                )
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = "BDT ৳",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = MoneyFormatter.formatBdt(summary.netOperatingIncomePoisha, bengaliNumerals = bengaliNumerals),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.testTag("dashboard_noi_amount")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onIncomeClick,
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_income_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.total_rent_collection),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(summary.totalRentCollectionPoisha, bengaliNumerals = bengaliNumerals),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Surface(
                    onClick = onExpenseClick,
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_expense_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.total_expenses),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(summary.totalExpensesPoisha, bengaliNumerals = bengaliNumerals),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionsStrip(
    onCollectClick: () -> Unit,
    onExpenseClick: () -> Unit,
    onBillingClick: () -> Unit,
    onDepositsClick: () -> Unit,
    onReportsClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.quick_actions),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionChipCard(
                icon = Icons.Filled.AddCard,
                label = stringResource(R.string.collect),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                tag = "quick_action_collect",
                onClick = onCollectClick
            )
            QuickActionChipCard(
                icon = Icons.Filled.RequestQuote,
                label = stringResource(R.string.add_expense),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                tag = "quick_action_expense",
                onClick = onExpenseClick
            )
            QuickActionChipCard(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                label = stringResource(R.string.billing_short),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                tag = "quick_action_billing",
                onClick = onBillingClick
            )
            QuickActionChipCard(
                icon = Icons.Filled.VerifiedUser,
                label = stringResource(R.string.deposits_short),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tag = "quick_action_deposits",
                onClick = onDepositsClick
            )
            QuickActionChipCard(
                icon = Icons.Filled.Assessment,
                label = stringResource(R.string.reports_short),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tag = "quick_action_reports",
                onClick = onReportsClick
            )
        }
    }
}

@Composable
private fun QuickActionChipCard(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactMetricGrid(
    summary: DashboardSummary,
    annualMode: Boolean,
    bengaliNumerals: Boolean,
    onOccupancyClick: () -> Unit,
    onBillingClick: () -> Unit,
    onReceivablesClick: () -> Unit,
    onDepositsClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiMiniCard(
                title = stringResource(R.string.occupancy),
                value = "${summary.occupiedUnits} / ${summary.totalUnits}",
                subtitle = stringResource(R.string.dashboard_occupancy_subtitle, summary.totalProperties, summary.vacantUnits),
                icon = Icons.Filled.Apartment,
                accentColor = MaterialTheme.colorScheme.tertiary,
                onClick = onOccupancyClick,
                modifier = Modifier.weight(1f).testTag("kpi_occupancy_card")
            )
            KpiMiniCard(
                title = stringResource(if (annualMode) R.string.annual_rent else R.string.current_month_rent),
                value = MoneyFormatter.formatBdt(summary.currentMonthRentBilledPoisha, bengaliNumerals = bengaliNumerals),
                subtitle = stringResource(R.string.billed_this_period),
                icon = Icons.Filled.ReceiptLong,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = onBillingClick,
                modifier = Modifier.weight(1f).testTag("kpi_billing_card")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiMiniCard(
                title = stringResource(R.string.receivables),
                value = MoneyFormatter.formatBdt(summary.outstandingReceivablesPoisha, bengaliNumerals = bengaliNumerals),
                subtitle = stringResource(R.string.open_tenant_dues),
                icon = Icons.Filled.Schedule,
                accentColor = MaterialTheme.colorScheme.error,
                valueColor = MaterialTheme.colorScheme.error,
                onClick = onReceivablesClick,
                modifier = Modifier.weight(1f).testTag("kpi_receivables_card")
            )
            KpiMiniCard(
                title = stringResource(R.string.deposit_liability),
                value = MoneyFormatter.formatBdt(summary.securityDepositLiabilityPoisha, bengaliNumerals = bengaliNumerals),
                subtitle = stringResource(R.string.held_as_liability),
                icon = Icons.Filled.VerifiedUser,
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onDepositsClick,
                modifier = Modifier.weight(1f).testTag("kpi_deposits_card")
            )
        }
    }
}

@Composable
private fun KpiMiniCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LedgerCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        MoneyText(
            formatted = value,
            style = MonoTextStyles.Large,
            color = valueColor
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CollectionChartCard(chartPoints: List<MonthlyChartPoint>) {
    val maxVal = max(
        1L,
        chartPoints.maxOfOrNull { max(it.collectedPoisha, it.outstandingPoisha) } ?: 1L
    )
    LedgerCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.collection_vs_outstanding),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.last_6_billing_months),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendItem(color = MaterialTheme.colorScheme.tertiary, label = stringResource(R.string.collected_short))
                LegendItem(color = MaterialTheme.colorScheme.error, label = stringResource(R.string.due_short))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            chartPoints.forEach { pt ->
                val collectedFraction = (pt.collectedPoisha.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                val dueFraction = (pt.outstandingPoisha.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.height(84.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height((84f * if (pt.collectedPoisha == 0L) 0.04f else collectedFraction).dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height((84f * if (pt.outstandingPoisha == 0L) 0.04f else dueFraction).dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = DateUtil.shortMonthLabel(pt.billingMonth),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
