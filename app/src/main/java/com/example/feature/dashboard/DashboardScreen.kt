package com.example.feature.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.LocalLedgerStyle
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.glossyButtonBackground
import com.example.core.designsystem.glossyHeroBackground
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

    val isBengali = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current
    val currentYearMonth = DateUtil.currentYearMonth()
    val periodLabel = if (state.annualMode) {
        val rawYear = state.billingMonth.take(4)
        LocalizationHelper.toDisplayDigits(rawYear, bengaliNumerals)
    } else {
        DateUtil.formatMonthYear(
            billingMonth = state.billingMonth,
            short = true,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals
        )
    }

    var fabExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = fabExpanded) {
        fabExpanded = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.ScreenVertical,
                bottom = 84.dp
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
        ) {
        val currentYear = currentYearMonth.take(4)
        val isBrandNewPortfolio = state.properties.isEmpty() &&
            summary.totalUnits == 0 &&
            summary.recentEntries.isEmpty() &&
            state.selectedPropertyId == null
        item {
            DashboardHeaderFilters(
                state = state,
                periodLabel = periodLabel,
                canGoNextMonth = state.billingMonth < currentYearMonth,
                canGoNextYear = state.billingMonth.take(4) < currentYear,
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onPreviousYear = viewModel::previousYear,
                onNextYear = viewModel::nextYear,
                onAnnualModeChange = viewModel::setAnnualMode,
                onSelectProperty = viewModel::selectProperty
            )
        }

        if (isBrandNewPortfolio) {
            item {
                WelcomeQuickStartCard(onAddProperty = onNavigateToProperties)
            }
        }

        item {
            HeroNoiCard(
                summary = summary,
                periodLabel = periodLabel,
                bengaliNumerals = bengaliNumerals,
                onIncomeClick = onNavigateToCollect,
                onExpenseClick = onNavigateToExpenses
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
            CollectionChartCard(
                chartPoints = summary.chartPoints,
                isBengali = isBengali,
                bengaliNumerals = bengaliNumerals
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_transactions),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onNavigateToLedger,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("dashboard_view_ledger_button")
                ) {
                    Text(
                        text = stringResource(R.string.view_ledger),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (summary.recentEntries.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.Apartment,
                    title = stringResource(R.string.no_financial_activity),
                    description = stringResource(R.string.no_financial_activity_desc),
                    actionLabel = if (isBrandNewPortfolio) null else stringResource(R.string.add_property),
                    onAction = if (isBrandNewPortfolio) null else onNavigateToProperties
                )
            }
        } else {
            item {
                val recentSlice = summary.recentEntries.take(5)
                LedgerCard(
                    contentPadding = PaddingValues(
                        horizontal = AppSpacing.CompactCardPadding,
                        vertical = 4.dp
                    )
                ) {
                    recentSlice.forEachIndexed { idx, item ->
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
                                    .heightIn(min = 48.dp)
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(badgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isExpense) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                            contentDescription = null,
                                            tint = badgeFg,
                                            modifier = Modifier.size(16.dp)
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
                                            text = "${
                                                DateUtil.formatDisplayDate(
                                                    isoDate = item.entry.transactionDateIso,
                                                    pattern = datePattern,
                                                    isBengali = isBengali,
                                                    bengaliNumerals = bengaliNumerals
                                                )
                                            } • ${LocalizationHelper.journalSourceLabel(item.entry.sourceType, isBengali)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                MoneyText(
                                    formatted = MoneyFormatter.formatBdt(
                                        amountPoisha = if (isExpense) -totalAmt else totalAmt,
                                        showSign = isCreditIncome,
                                        bengaliNumerals = bengaliNumerals
                                    ),
                                    style = MonoTextStyles.Small,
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
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (idx < recentSlice.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        }

        // Translucent backdrop scrim when Speed-Dial FAB is expanded
        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { fabExpanded = false }
                    )
                    .testTag("dashboard_fab_scrim")
            )
        }

        DashboardSpeedDialFab(
            expanded = fabExpanded,
            onToggle = { fabExpanded = !fabExpanded },
            onCollectClick = {
                fabExpanded = false
                onNavigateToCollect()
            },
            onExpenseClick = {
                fabExpanded = false
                onNavigateToExpenses()
            },
            onBillingClick = {
                fabExpanded = false
                onNavigateToBilling()
            },
            onDepositsClick = {
                fabExpanded = false
                onNavigateToDeposits()
            },
            onReportsClick = {
                fabExpanded = false
                onNavigateToReports()
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )
    }
}

@Composable
private fun WelcomeQuickStartCard(
    onAddProperty: () -> Unit
) {
    LedgerCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("dashboard_welcome_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Apartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = stringResource(R.string.welcome_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.quick_start_step_1),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.quick_start_step_2),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.quick_start_step_3),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.height(2.dp))
            androidx.compose.material3.Button(
                onClick = onAddProperty,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_welcome_add_property_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.add_property))
            }
        }
    }
}

@Composable
private fun DashboardHeaderFilters(
    state: DashboardUiState,
    periodLabel: String,
    canGoNextMonth: Boolean,
    canGoNextYear: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onAnnualModeChange: (Boolean) -> Unit,
    onSelectProperty: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap)) {
        // Merged single-row Period Picker + Monthly/Annual toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.weight(1.1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = if (state.annualMode) onPreviousYear else onPreviousMonth,
                        modifier = Modifier.testTag("dashboard_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(
                                if (state.annualMode) R.string.previous_year else R.string.previous_month
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("dashboard_month_label")
                    )
                    IconButton(
                        onClick = if (state.annualMode) onNextYear else onNextMonth,
                        enabled = if (state.annualMode) canGoNextYear else canGoNextMonth,
                        modifier = Modifier.testTag("dashboard_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(
                                if (state.annualMode) R.string.next_year else R.string.next_month
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("period_segmented_row")
            ) {
                SegmentedButton(
                    selected = !state.annualMode,
                    onClick = { onAnnualModeChange(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {},
                    modifier = Modifier.testTag("period_monthly_button")
                ) {
                    Text(
                        text = stringResource(R.string.monthly),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SegmentedButton(
                    selected = state.annualMode,
                    onClick = { onAnnualModeChange(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {},
                    modifier = Modifier.testTag("period_annual_button")
                ) {
                    Text(
                        text = stringResource(R.string.annual),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap)
        ) {
            FilterChip(
                selected = state.selectedPropertyId == null,
                onClick = { onSelectProperty(null) },
                label = { Text(stringResource(R.string.all_properties), maxLines = 1) },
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
    val style = LocalLedgerStyle.current
    val heroTextColor = if (style.isClassicIos) style.heroContent else MaterialTheme.colorScheme.onPrimaryContainer
    val tileContainerColor = if (style.isClassicIos) Color.Black.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.24f)
    val tileBorder = if (style.isClassicIos) BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)) else null
    val heroTextShadow = if (style.isClassicIos) {
        Shadow(color = Color.Black.copy(alpha = 0.35f), offset = Offset(0f, -1f), blurRadius = 2f)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (style.isClassicIos) style.heroBottom else MaterialTheme.colorScheme.primaryContainer,
        contentColor = heroTextColor,
        border = if (style.isClassicIos) BorderStroke(0.75.dp, style.heroBorder) else null,
        shadowElevation = if (style.isClassicIos) 4.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .glossyHeroBackground()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${stringResource(R.string.net_operating_income)} • $periodLabel",
                    style = MaterialTheme.typography.labelMedium.copy(shadow = heroTextShadow),
                    color = heroTextColor.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = MoneyFormatter.formatBdt(summary.netOperatingIncomePoisha, bengaliNumerals = bengaliNumerals),
                    style = MaterialTheme.typography.displaySmall.copy(shadow = heroTextShadow),
                    color = heroTextColor,
                    modifier = Modifier.testTag("dashboard_noi_amount")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
            ) {
                Surface(
                    onClick = onIncomeClick,
                    shape = MaterialTheme.shapes.small,
                    color = tileContainerColor,
                    border = tileBorder,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_income_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.total_rent_collection),
                                style = MaterialTheme.typography.labelSmall,
                                color = heroTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.tap_to_collect_hint),
                                tint = heroTextColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(summary.totalRentCollectionPoisha, bengaliNumerals = bengaliNumerals),
                            color = heroTextColor
                        )
                    }
                }
                Surface(
                    onClick = onExpenseClick,
                    shape = MaterialTheme.shapes.small,
                    color = tileContainerColor,
                    border = tileBorder,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_expense_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.total_expenses),
                                style = MaterialTheme.typography.labelSmall,
                                color = heroTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.tap_to_add_expense_hint),
                                tint = heroTextColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(summary.totalExpensesPoisha, bengaliNumerals = bengaliNumerals),
                            color = heroTextColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardSpeedDialFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    onCollectClick: () -> Unit,
    onExpenseClick: () -> Unit,
    onBillingClick: () -> Unit,
    onDepositsClick: () -> Unit,
    onReportsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(),
        label = "fab_rotation"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically { it / 3 } + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + slideOutVertically { it / 3 } + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpeedDialMenuItem(
                    icon = Icons.Filled.Assessment,
                    label = stringResource(R.string.reports_short),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tag = "quick_action_reports",
                    onClick = onReportsClick
                )
                SpeedDialMenuItem(
                    icon = Icons.Filled.VerifiedUser,
                    label = stringResource(R.string.deposits_short),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tag = "quick_action_deposits",
                    onClick = onDepositsClick
                )
                SpeedDialMenuItem(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    label = stringResource(R.string.billing_compact),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    tag = "quick_action_billing",
                    onClick = onBillingClick
                )
                SpeedDialMenuItem(
                    icon = Icons.Filled.RequestQuote,
                    label = stringResource(R.string.expense_short),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    tag = "quick_action_expense",
                    onClick = onExpenseClick
                )
                SpeedDialMenuItem(
                    icon = Icons.Filled.AddCard,
                    label = stringResource(R.string.collect),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    tag = "quick_action_collect",
                    onClick = onCollectClick
                )
            }
        }

        val fabStyle = LocalLedgerStyle.current
        FloatingActionButton(
            onClick = onToggle,
            shape = CircleShape,
            containerColor = if (fabStyle.isClassicIos) fabStyle.buttonGlossBottom else MaterialTheme.colorScheme.primary,
            contentColor = if (fabStyle.isClassicIos) Color.White else MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = if (fabStyle.isClassicIos) 8.dp else 6.dp),
            modifier = Modifier
                .size(56.dp)
                .then(
                    if (fabStyle.isClassicIos) {
                        Modifier.border(1.25.dp, fabStyle.buttonBorder, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .testTag("dashboard_fab_toggle")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (fabStyle.isClassicIos) Modifier.glossyButtonBackground() else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(if (expanded) R.string.close else R.string.quick_actions),
                    modifier = Modifier
                        .size(26.dp)
                        .rotate(rotation)
                )
            }
        }
    }
}

@Composable
private fun SpeedDialMenuItem(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 4.dp, end = 6.dp)
            .testTag(tag)
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 3.dp,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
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
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
        ) {
            val occVal = "${LocalizationHelper.toDisplayDigits(summary.occupiedUnits.toString(), bengaliNumerals)} / ${LocalizationHelper.toDisplayDigits(summary.totalUnits.toString(), bengaliNumerals)}"
            val occSubRaw = stringResource(R.string.dashboard_occupancy_subtitle, summary.totalProperties, summary.vacantUnits)
            KpiMiniCard(
                title = stringResource(R.string.occupancy),
                value = occVal,
                subtitle = LocalizationHelper.toDisplayDigits(occSubRaw, bengaliNumerals),
                icon = Icons.Filled.Apartment,
                accentColor = MaterialTheme.colorScheme.tertiary,
                onClick = onOccupancyClick,
                modifier = Modifier.weight(1f).testTag("kpi_occupancy_card")
            )
            KpiMiniCard(
                title = stringResource(if (annualMode) R.string.annual_rent else R.string.current_month_rent),
                value = MoneyFormatter.formatBdt(summary.currentMonthRentBilledPoisha, bengaliNumerals = bengaliNumerals),
                subtitle = stringResource(R.string.billed_this_period),
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = onBillingClick,
                modifier = Modifier.weight(1f).testTag("kpi_billing_card")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
        ) {
            val allTimeSuffix = stringResource(R.string.all_time_suffix)
            KpiMiniCard(
                title = "${stringResource(R.string.receivables)} $allTimeSuffix",
                value = MoneyFormatter.formatBdt(summary.outstandingReceivablesPoisha, bengaliNumerals = bengaliNumerals),
                subtitle = stringResource(R.string.open_tenant_dues),
                icon = Icons.Filled.Schedule,
                accentColor = MaterialTheme.colorScheme.error,
                valueColor = MaterialTheme.colorScheme.error,
                onClick = onReceivablesClick,
                modifier = Modifier.weight(1f).testTag("kpi_receivables_card")
            )
            KpiMiniCard(
                title = "${stringResource(R.string.deposit_liability)} $allTimeSuffix",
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
    LedgerCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.CompactCardPadding)
    ) {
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
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        MoneyText(
            formatted = value,
            style = MonoTextStyles.Large,
            color = valueColor
        )
        Spacer(Modifier.height(2.dp))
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
private fun CollectionChartCard(
    chartPoints: List<MonthlyChartPoint>,
    isBengali: Boolean,
    bengaliNumerals: Boolean
) {
    val maxVal = max(
        1L,
        chartPoints.maxOfOrNull { max(it.collectedPoisha, it.outstandingPoisha) } ?: 1L
    )
    var selectedMonth by remember { mutableStateOf<String?>(null) }
    val selectedPoint = chartPoints.firstOrNull { it.billingMonth == selectedMonth }

    LedgerCard(contentPadding = PaddingValues(AppSpacing.CompactCardPadding)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.collection_vs_outstanding),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendItem(color = MaterialTheme.colorScheme.tertiary, label = stringResource(R.string.collected_short))
                LegendItem(color = MaterialTheme.colorScheme.error, label = stringResource(R.string.due_short))
            }
        }
        AnimatedVisibility(visible = selectedPoint != null) {
            selectedPoint?.let { pt ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateUtil.formatMonthYear(
                                billingMonth = pt.billingMonth,
                                short = true,
                                isBengali = isBengali,
                                bengaliNumerals = bengaliNumerals
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = MoneyFormatter.formatBdt(pt.collectedPoisha, bengaliNumerals = bengaliNumerals),
                                style = MonoTextStyles.Small,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1
                            )
                            Text(
                                text = MoneyFormatter.formatBdt(pt.outstandingPoisha, bengaliNumerals = bengaliNumerals),
                                style = MonoTextStyles.Small,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            chartPoints.forEach { pt ->
                val isSelected = selectedMonth == pt.billingMonth
                val collectedFraction = (pt.collectedPoisha.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                val dueFraction = (pt.outstandingPoisha.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            else Color.Transparent
                        )
                        .clickable {
                            selectedMonth = if (isSelected) null else pt.billingMonth
                        }
                        .padding(vertical = 2.dp)
                        .testTag("chart_bar_${pt.billingMonth}")
                ) {
                    Row(
                        modifier = Modifier.height(64.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height((64f * if (pt.collectedPoisha == 0L) 0.05f else collectedFraction).dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height((64f * if (pt.outstandingPoisha == 0L) 0.05f else dueFraction).dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = DateUtil.shortMonthLabel(pt.billingMonth, isBengali = isBengali),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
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
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
