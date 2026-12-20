package com.example.feature.ledger

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.domain.model.Account
import com.example.domain.model.JournalEntryWithLines

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    viewModel: LedgerViewModel,
    bengaliNumerals: Boolean,
    onOpenReports: () -> Unit,
    onOpenCollect: () -> Unit,
    onOpenExpenses: () -> Unit,
    onInspectTransaction: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current

    if (state.isLoading) {
        LoadingStateView(modifier = modifier.fillMaxSize())
        return
    }

    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val cashAccountIds = remember(state.accounts) {
        state.accounts.filter { it.code in setOf("1010", "1020", "1030", "1031", "1032", "1033") }.map { it.id }.toSet()
    }
    val hasActiveFilter = state.searchQuery.isNotBlank() ||
        state.selectedMonth != null ||
        state.selectedFilter != LedgerSourceFilter.ALL

    val cashLines = remember(state.entries, cashAccountIds) {
        state.entries.flatMap { j ->
            j.lines.filter { it.accountId in cashAccountIds }.map { line ->
                Triple(j.entry, line, accountMap[line.accountId])
            }
        }
    }
    val tbMap = remember(state.trialBalance) {
        state.trialBalance.rows.associateBy { it.account.id }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (selectedTab == 2) "cash_book_list" else "ledger_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Scrollable header + compact Trial Balance banner (frees viewport space for entries)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.general_ledger),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenReports,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("ledger_open_reports_button")
                    ) {
                        Text(stringResource(R.string.export_reports), maxLines = 1)
                    }
                }

                val tb = state.trialBalance
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = if (tb.isBalanced) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (tb.isBalanced) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (tb.isBalanced) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (tb.isBalanced) stringResource(R.string.trial_balance_verified) else stringResource(R.string.trial_balance_mismatch),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (tb.isBalanced) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "${stringResource(R.string.dr_short)} ${MoneyFormatter.formatBdt(tb.totalDebitPoisha, bengaliNumerals = bengaliNumerals)}  |  ${stringResource(R.string.cr_short)} ${MoneyFormatter.formatBdt(tb.totalCreditPoisha, bengaliNumerals = bengaliNumerals)}",
                                style = MonoTextStyles.Small,
                                color = if (tb.isBalanced) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        // Scrollable tabs prevent Bengali labels from wrapping or truncating awkwardly
        item {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 20.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.tab_journal), maxLines = 1) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.tab_accounts), maxLines = 1) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(stringResource(R.string.tab_cashbook), maxLines = 1) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text(stringResource(R.string.tab_trial_balance), maxLines = 1) }
                )
            }
        }

        // Search & Month filter bar for Journal and Cash Book tabs
        if (selectedTab == 0 || selectedTab == 2) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text(stringResource(R.string.search_ledger_hint)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (state.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ledger_search_input")
                    )

                    LedgerMonthFilterBar(
                        selectedMonth = state.selectedMonth,
                        isBn = isBn,
                        bengaliNumerals = bengaliNumerals,
                        onMonthChange = viewModel::setSelectedMonth
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = AppSpacing.ScreenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LedgerSourceFilter.entries.forEach { filter ->
                            val filterLabel = when (filter) {
                                LedgerSourceFilter.ALL -> stringResource(R.string.filter_all)
                                LedgerSourceFilter.CHARGE -> stringResource(R.string.filter_charges)
                                LedgerSourceFilter.PAYMENT -> stringResource(R.string.filter_payments)
                                LedgerSourceFilter.DEPOSIT -> stringResource(R.string.filter_deposits)
                                LedgerSourceFilter.EXPENSE -> stringResource(R.string.filter_expenses)
                                LedgerSourceFilter.REVERSAL -> stringResource(R.string.filter_reversals)
                            }
                            FilterChip(
                                selected = state.selectedFilter == filter,
                                onClick = { viewModel.setFilter(filter) },
                                label = { Text(filterLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
                if (state.entries.isEmpty()) {
                    item {
                        BoxedEmptyState(
                            hasActiveFilter = state.totalEntryCount > 0 && hasActiveFilter,
                            icon = if (hasActiveFilter) Icons.Filled.Search else Icons.AutoMirrored.Filled.MenuBook,
                            emptyTitle = stringResource(R.string.no_journal_entries),
                            emptyDesc = stringResource(R.string.no_journal_entries_desc),
                            filteredDesc = stringResource(R.string.no_matching_ledger_desc),
                            onReset = viewModel::resetFilters
                        )
                    }
                } else {
                    items(state.entries, key = { it.entry.id }) { item ->
                        JournalEntryCard(
                            item = item,
                            accountMap = accountMap,
                            isBn = isBn,
                            datePattern = datePattern,
                            bengaliNumerals = bengaliNumerals,
                            onClick = { onInspectTransaction(item.entry.id) },
                            modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal)
                        )
                    }
                }
            }

            1 -> {
                items(state.accounts, key = { it.id }) { acc ->
                    val bal = tbMap[acc.id]?.netBalancePoisha ?: 0L
                    LedgerCard(modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = LocalizationHelper.accountName(acc, isBn),
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusTag(
                                        text = acc.code,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    stringResource(
                                        R.string.normal_balance_info,
                                        LocalizationHelper.accountTypeLabel(acc.accountType),
                                        LocalizationHelper.normalBalanceLabel(acc.normalBalance)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            MoneyText(MoneyFormatter.formatBdt(bal, bengaliNumerals = bengaliNumerals))
                        }
                    }
                }
            }

            2 -> {
                if (cashLines.isEmpty()) {
                    item {
                        BoxedEmptyState(
                            hasActiveFilter = state.totalEntryCount > 0 && hasActiveFilter,
                            icon = if (hasActiveFilter) Icons.Filled.Search else Icons.Filled.AccountBalance,
                            emptyTitle = stringResource(R.string.no_cash_movements),
                            emptyDesc = stringResource(R.string.no_cash_movements_desc),
                            filteredDesc = stringResource(R.string.no_matching_ledger_desc),
                            onReset = viewModel::resetFilters
                        )
                    }
                } else {
                    items(cashLines, key = { it.second.id }) { (entry, line, acc) ->
                        val isInflow = line.debitPoisha > 0L
                        val amt = if (isInflow) line.debitPoisha else -line.creditPoisha
                        LedgerCard(
                            onClick = { onInspectTransaction(entry.id) },
                            modifier = Modifier
                                .padding(horizontal = AppSpacing.ScreenHorizontal)
                                .testTag("cashbook_row_${line.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        entry.description,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val accLabel = acc?.let {
                                        "${LocalizationHelper.accountName(it, isBn)} (${it.code})"
                                    } ?: stringResource(R.string.cash_bank_fallback)
                                    Text(
                                        "${DateUtil.formatDisplayDate(entry.transactionDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)} • $accLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                MoneyText(
                                    formatted = MoneyFormatter.formatBdt(amt, showSign = true, bengaliNumerals = bengaliNumerals),
                                    color = if (isInflow) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            3 -> {
                val tb = state.trialBalance
                items(tb.rows, key = { it.account.id }) { row ->
                    LedgerCard(modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = LocalizationHelper.accountName(row.account, isBn),
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusTag(
                                        text = row.account.code,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${stringResource(R.string.dr_short)} ${MoneyFormatter.formatBdt(row.totalDebitPoisha, bengaliNumerals = bengaliNumerals)} • ${stringResource(R.string.cr_short)} ${MoneyFormatter.formatBdt(row.totalCreditPoisha, bengaliNumerals = bengaliNumerals)}",
                                    style = MonoTextStyles.Small,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            MoneyText(MoneyFormatter.formatBdt(row.netBalancePoisha, bengaliNumerals = bengaliNumerals))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerMonthFilterBar(
    selectedMonth: String?,
    isBn: Boolean,
    bengaliNumerals: Boolean,
    onMonthChange: (String?) -> Unit
) {
    val currentMonth = DateUtil.currentYearMonth()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedMonth == null,
            onClick = { onMonthChange(null) },
            label = { Text(stringResource(R.string.all_months), maxLines = 1) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
            )
        )
        Surface(
            shape = MaterialTheme.shapes.small,
            color = if (selectedMonth != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val base = selectedMonth ?: currentMonth
                        onMonthChange(DateUtil.previousBillingMonth(base, 1))
                    },
                    modifier = Modifier.testTag("ledger_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.previous_month)
                    )
                }
                val displayMonth = selectedMonth?.let {
                    DateUtil.formatMonthYear(it, short = true, isBengali = isBn, bengaliNumerals = bengaliNumerals)
                } ?: DateUtil.formatMonthYear(currentMonth, short = true, isBengali = isBn, bengaliNumerals = bengaliNumerals)
                TextButton(onClick = { onMonthChange(selectedMonth ?: currentMonth) }) {
                    Text(
                        text = displayMonth,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = {
                        val base = selectedMonth ?: currentMonth
                        onMonthChange(DateUtil.nextBillingMonth(base, 1))
                    },
                    enabled = selectedMonth != null && selectedMonth < currentMonth,
                    modifier = Modifier.testTag("ledger_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.next_month)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxedEmptyState(
    hasActiveFilter: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyTitle: String,
    emptyDesc: String,
    filteredDesc: String,
    onReset: () -> Unit
) {
    EmptyStateView(
        icon = icon,
        title = if (hasActiveFilter) stringResource(R.string.no_matching_results) else emptyTitle,
        description = if (hasActiveFilter) filteredDesc else emptyDesc,
        actionLabel = if (hasActiveFilter) stringResource(R.string.reset_filters) else null,
        onAction = if (hasActiveFilter) onReset else null,
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp)
    )
}

@Composable
private fun JournalEntryCard(
    item: JournalEntryWithLines,
    accountMap: Map<String, Account>,
    isBn: Boolean,
    datePattern: String,
    bengaliNumerals: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LedgerCard(
        onClick = onClick,
        modifier = modifier.testTag("journal_card_${item.entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.entry.description, style = MaterialTheme.typography.titleMedium)
                val friendlySource = LocalizationHelper.journalSourceLabel(item.entry.sourceType, isBn)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$friendlySource • ${DateUtil.formatDisplayDate(item.entry.transactionDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = item.entry.entryNumber,
                        style = MonoTextStyles.Small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (item.entry.isReversed || item.entry.reversalOfEntryId != null) {
                StatusTag(
                    text = if (item.entry.isReversed) stringResource(R.string.status_reversed) else stringResource(R.string.status_reversal),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        item.lines.forEach { line ->
            val acc = accountMap[line.accountId]
            val isDebit = line.debitPoisha > 0L
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val drCrLabel = if (isDebit) stringResource(R.string.dr_short) else stringResource(R.string.cr_short)
                val accDisplay = acc?.let { LocalizationHelper.accountName(it, isBn) } ?: line.accountId
                val codeSuffix = acc?.code?.let { " ($it)" } ?: ""
                Text(
                    text = "$accDisplay$codeSuffix • $drCrLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDebit) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                MoneyText(
                    formatted = MoneyFormatter.formatBdt(
                        if (isDebit) line.debitPoisha else line.creditPoisha,
                        bengaliNumerals = bengaliNumerals
                    ),
                    style = MonoTextStyles.Small,
                    color = if (isDebit) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
