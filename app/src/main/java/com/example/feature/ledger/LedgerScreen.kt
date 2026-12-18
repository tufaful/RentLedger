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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.domain.model.Account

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

    if (state.isLoading) {
        LoadingStateView(modifier = modifier.fillMaxSize())
        return
    }

    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val cashAccountIds = remember(state.accounts) {
        state.accounts.filter { it.code in setOf("1010", "1020", "1030", "1031", "1032", "1033") }.map { it.id }.toSet()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Trial balance verification banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.general_ledger),
                    style = MaterialTheme.typography.headlineMedium
                )
                OutlinedButton(
                    onClick = onOpenReports,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("ledger_open_reports_button")
                ) {
                    Text(stringResource(R.string.export_reports))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenCollect,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f).testTag("ledger_collect_button")
                ) {
                    Icon(Icons.Filled.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.collect), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onOpenExpenses,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f).testTag("ledger_expense_button")
                ) {
                    Icon(Icons.Filled.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.add_expense), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            val tb = state.trialBalance
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = if (tb.isBalanced) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (tb.isBalanced) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (tb.isBalanced) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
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

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.tab_journal)) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.tab_accounts)) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(stringResource(R.string.tab_cashbook)) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(stringResource(R.string.tab_trial_balance)) })
        }

        when (selectedTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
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
                if (state.entries.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.MenuBook,
                        title = stringResource(R.string.no_journal_entries),
                        description = stringResource(R.string.no_journal_entries_desc),
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.entries, key = { it.entry.id }) { item ->
                            JournalEntryCard(
                                item = item,
                                accountMap = accountMap,
                                bengaliNumerals = bengaliNumerals,
                                onClick = { onInspectTransaction(item.entry.id) }
                            )
                        }
                    }
                }
            }

            1 -> {
                val tbMap = remember(state.trialBalance) { state.trialBalance.rows.associateBy { it.account.id } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.accounts, key = { it.id }) { acc ->
                        val bal = tbMap[acc.id]?.netBalancePoisha ?: 0L
                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isBn = LocalizationHelper.isCurrentLocaleBengali()
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${acc.code} • ${LocalizationHelper.accountName(acc, isBn)}", style = MaterialTheme.typography.titleMedium)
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
                                MoneyText(MoneyFormatter.formatBdt(bal, bengaliNumerals = bengaliNumerals))
                            }
                        }
                    }
                }
            }

            2 -> {
                val cashLines = remember(state.entries, cashAccountIds) {
                    state.entries.flatMap { j ->
                        j.lines.filter { it.accountId in cashAccountIds }.map { line -> Triple(j.entry, line, accountMap[line.accountId]) }
                    }
                }
                if (cashLines.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.AccountBalance,
                        title = stringResource(R.string.no_cash_movements),
                        description = stringResource(R.string.no_cash_movements_desc),
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("cash_book_list"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(cashLines, key = { it.second.id }) { (entry, line, acc) ->
                            val isInflow = line.debitPoisha > 0L
                            val amt = if (isInflow) line.debitPoisha else -line.creditPoisha
                            LedgerCard(
                                onClick = { onInspectTransaction(entry.id) },
                                modifier = Modifier.testTag("cashbook_row_${line.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isBn = LocalizationHelper.isCurrentLocaleBengali()
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.description, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${DateUtil.formatDisplayDate(entry.transactionDateIso)} • ${acc?.let { LocalizationHelper.accountName(it, isBn) } ?: stringResource(R.string.cash_bank_fallback)}",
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
            }

            3 -> {
                val tb = state.trialBalance
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(tb.rows, key = { it.account.id }) { row ->
                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isBn = LocalizationHelper.isCurrentLocaleBengali()
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${row.account.code} • ${LocalizationHelper.accountName(row.account, isBn)}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${stringResource(R.string.dr_short)} ${MoneyFormatter.formatBdt(row.totalDebitPoisha, bengaliNumerals = bengaliNumerals)} • ${stringResource(R.string.cr_short)} ${MoneyFormatter.formatBdt(row.totalCreditPoisha, bengaliNumerals = bengaliNumerals)}",
                                        style = MonoTextStyles.Small,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MoneyText(MoneyFormatter.formatBdt(row.netBalancePoisha, bengaliNumerals = bengaliNumerals))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalEntryCard(
    item: com.example.domain.model.JournalEntryWithLines,
    accountMap: Map<String, Account>,
    bengaliNumerals: Boolean,
    onClick: () -> Unit
) {
    LedgerCard(
        onClick = onClick,
        modifier = Modifier.testTag("journal_card_${item.entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.entry.description, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${item.entry.entryNumber} • ${DateUtil.formatDisplayDate(item.entry.transactionDateIso)} • ${item.entry.sourceType}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                val isBn = LocalizationHelper.isCurrentLocaleBengali()
                val drCrLabel = if (isDebit) stringResource(R.string.dr_short) else "  ${stringResource(R.string.cr_short)}"
                val accDisplay = acc?.let { LocalizationHelper.accountName(it, isBn) } ?: line.accountId
                Text(
                    text = "$drCrLabel ${acc?.code ?: ""} $accDisplay",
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
