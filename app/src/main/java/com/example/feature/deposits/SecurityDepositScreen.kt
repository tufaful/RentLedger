package com.example.feature.deposits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.DatePickerField
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.domain.model.Charge
import com.example.domain.model.DepositAccount
import com.example.domain.model.TenancyStatus

private enum class DepositActionType { RECEIVE, APPLY_CHARGE, DEDUCT, REFUND }
private enum class DepositStatusFilter { ALL, ACTIVE, ENDED }

@Composable
fun SecurityDepositScreen(
    viewModel: DepositsViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    onInspectTransaction: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val postedEntryId by viewModel.lastPostedJournalEntryId.collectAsStateWithLifecycle()
    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current
    var activeAction by remember { mutableStateOf<Pair<DepositAccount, DepositActionType>?>(null) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(DepositStatusFilter.ALL) }

    LaunchedEffect(isBn, bengaliNumerals) {
        viewModel.setLanguagePrefs(isBn, bengaliNumerals)
    }

    LaunchedEffect(postedEntryId) {
        postedEntryId?.let { id ->
            onInspectTransaction(id)
            viewModel.consumePostedVoucher()
        }
    }

    val tenancyMap = remember(state.tenancies) { state.tenancies.associateBy { it.id } }
    val tenantMap = remember(state.tenants) { state.tenants.associateBy { it.id } }
    val propertyMap = remember(state.properties) { state.properties.associateBy { it.id } }
    val unitMap = remember(state.units) { state.units.associateBy { it.id } }

    val totalHeld = state.deposits.sumOf { it.heldBalancePoisha }
    val totalRequired = state.deposits.sumOf { it.requiredAmountPoisha }
    val filteredDeposits = remember(state.deposits, tenancyMap, tenantMap, propertyMap, unitMap, searchQuery, statusFilter) {
        val q = searchQuery.trim()
        state.deposits.filter { acc ->
            val tenancy = tenancyMap[acc.tenancyId]
            val isClosed = tenancy?.status == TenancyStatus.ENDED || tenancy?.status == TenancyStatus.TERMINATED
            val matchesStatus = when (statusFilter) {
                DepositStatusFilter.ALL -> true
                DepositStatusFilter.ACTIVE -> !isClosed
                DepositStatusFilter.ENDED -> isClosed
            }
            if (!matchesStatus) return@filter false
            if (q.isEmpty()) return@filter true
            val tenantName = tenantMap[acc.tenantId]?.fullName.orEmpty()
            val unit = tenancy?.let { unitMap[it.unitId] }
            val unitNumber = unit?.unitNumber.orEmpty()
            val propName = unit?.let { propertyMap[it.propertyId]?.name }.orEmpty()
            tenantName.contains(q, ignoreCase = true) ||
                unitNumber.contains(q, ignoreCase = true) ||
                propName.contains(q, ignoreCase = true)
        }
    }

    Scaffold(
        containerColor = ledgerScaffoldContainerColor(),
        snackbarHost = {
            if (state.errorMessage != null || state.statusMessage != null) {
                val isBnMsg = LocalizationHelper.isCurrentLocaleBengali()
                Snackbar(
                    action = { TextButton(onClick = viewModel::clearMessages) { Text(stringResource(R.string.ok_label)) } },
                    modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 12.dp)
                ) {
                    val displayMsg = state.errorMessage?.let {
                        com.example.core.common.ErrorMessageFormatter.format(it, isBnMsg, bengaliNumerals)
                    } ?: state.statusMessage ?: ""
                    Text(displayMsg)
                }
            }
        },
        topBar = {
            TaskFlowTopBar(
                title = stringResource(R.string.security_deposits),
                subtitle = stringResource(R.string.deposit_liability_note),
                onBack = onBack
            )
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingStateView(modifier = Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.total_deposit_liability_title), style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = MoneyFormatter.formatBdt(totalHeld, bengaliNumerals = bengaliNumerals),
                                style = MaterialTheme.typography.displaySmall,
                                modifier = Modifier.testTag("total_deposit_liability")
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.total_required_deposit),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                MoneyText(
                                    formatted = MoneyFormatter.formatBdt(totalRequired, bengaliNumerals = bengaliNumerals),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = stringResource(R.string.deposit_liability_note),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                if (state.deposits.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.search_deposits_hint)) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                trailingIcon = if (searchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("search_deposits_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = statusFilter == DepositStatusFilter.ALL,
                                    onClick = { statusFilter = DepositStatusFilter.ALL },
                                    label = { Text(stringResource(R.string.filter_all)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                                FilterChip(
                                    selected = statusFilter == DepositStatusFilter.ACTIVE,
                                    onClick = { statusFilter = DepositStatusFilter.ACTIVE },
                                    label = { Text(stringResource(R.string.status_active)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                                FilterChip(
                                    selected = statusFilter == DepositStatusFilter.ENDED,
                                    onClick = { statusFilter = DepositStatusFilter.ENDED },
                                    label = { Text(stringResource(R.string.status_ended)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                if (filteredDeposits.isEmpty()) {
                    item {
                        val hasFilter = searchQuery.isNotBlank() || statusFilter != DepositStatusFilter.ALL
                        if (state.deposits.isNotEmpty() && hasFilter) {
                            EmptyStateView(
                                icon = Icons.Filled.Search,
                                title = stringResource(R.string.no_matching_results),
                                description = stringResource(R.string.no_matching_deposits_desc),
                                actionLabel = stringResource(R.string.reset_filters),
                                onAction = {
                                    searchQuery = ""
                                    statusFilter = DepositStatusFilter.ALL
                                }
                            )
                        } else {
                            EmptyStateView(
                                icon = Icons.Filled.VerifiedUser,
                                title = stringResource(R.string.no_deposit_accounts),
                                description = stringResource(R.string.no_deposit_accounts_desc)
                            )
                        }
                    }
                } else {
                    items(filteredDeposits, key = { it.id }) { acc ->
                        val tenancy = tenancyMap[acc.tenancyId]
                        val tenant = tenantMap[acc.tenantId]
                        val unit = tenancy?.let { unitMap[it.unitId] }
                        val propName = unit?.let { propertyMap[it.propertyId]?.name }
                        val tenantCharges = state.openCharges.filter { it.tenancyId == acc.tenancyId }

                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tenant?.fullName ?: stringResource(R.string.tenant_fallback), style = MaterialTheme.typography.titleMedium)
                                    val unitDisplay = unit?.unitNumber?.let { stringResource(R.string.unit_display, it) } ?: stringResource(R.string.unit_fallback)
                                    val propPart = propName?.let { "$it • " } ?: ""
                                    val statusDisplay = tenancy?.status?.let { LocalizationHelper.tenancyStatusLabel(it) } ?: ""
                                    Text(
                                        "$propPart$unitDisplay • $statusDisplay",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val isClosed = tenancy?.status == TenancyStatus.ENDED || tenancy?.status == TenancyStatus.TERMINATED
                                val statusText = when {
                                    isClosed && acc.heldBalancePoisha == 0L -> stringResource(R.string.status_settled)
                                    isClosed || acc.heldBalancePoisha >= acc.requiredAmountPoisha -> stringResource(R.string.status_held)
                                    else -> stringResource(R.string.status_shortfall)
                                }
                                val isPositiveTag = isClosed || acc.heldBalancePoisha >= acc.requiredAmountPoisha
                                StatusTag(
                                    text = statusText,
                                    containerColor = if (isPositiveTag) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (isPositiveTag) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(stringResource(R.string.held_balance), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MoneyText(MoneyFormatter.formatBdt(acc.heldBalancePoisha, bengaliNumerals = bengaliNumerals))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(stringResource(R.string.required_amount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MoneyText(MoneyFormatter.formatBdt(acc.requiredAmountPoisha, bengaliNumerals = bengaliNumerals))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        dialogError = null
                                        activeAction = acc to DepositActionType.RECEIVE
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.receive_deposit), maxLines = 1)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            dialogError = null
                                            activeAction = acc to DepositActionType.DEDUCT
                                        },
                                        enabled = acc.heldBalancePoisha > 0L,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.deduct_deposit), maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            dialogError = null
                                            activeAction = acc to DepositActionType.REFUND
                                        },
                                        enabled = acc.heldBalancePoisha > 0L,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.refund_deposit), maxLines = 1)
                                    }
                                }
                            }
                            if (acc.heldBalancePoisha > 0L && tenantCharges.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                val countLabel = LocalizationHelper.toDisplayDigits(tenantCharges.size.toString(), bengaliNumerals)
                                OutlinedButton(
                                    onClick = {
                                        dialogError = null
                                        activeAction = acc to DepositActionType.APPLY_CHARGE
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${stringResource(R.string.apply_to_open_charge)} ($countLabel)")
                                }
                            }
                        }
                    }
                }

                if (state.transactions.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.deposit_history_title), style = MaterialTheme.typography.titleMedium)
                    }
                    item {
                        LedgerCard {
                            state.transactions.take(15).forEachIndexed { idx, tx ->
                                Surface(
                                    onClick = { onInspectTransaction(tx.journalEntryId) },
                                    color = Color.Transparent,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("deposit_tx_${tx.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val isBn = LocalizationHelper.isCurrentLocaleBengali()
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${LocalizationHelper.depositTxLabel(tx.transactionType, isBn)} • ${LocalizationHelper.paymentMethodLabel(tx.paymentMethodCode, isBn)}", style = MaterialTheme.typography.titleSmall)
                                            Text("${DateUtil.formatDisplayDate(tx.transactionDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)} • ${tx.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        MoneyText(MoneyFormatter.formatBdt(tx.amountPoisha, bengaliNumerals = bengaliNumerals), style = MonoTextStyles.Small)
                                    }
                                }
                                if (idx < state.transactions.take(15).lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeAction?.let { (acc, actionType) ->
        DepositActionDialog(
            account = acc,
            actionType = actionType,
            paymentMethodCodes = state.paymentMethods.map { it.code }.ifEmpty { listOf("CASH", "BANK", "BKASH") },
            openCharges = state.openCharges.filter { it.tenancyId == acc.tenancyId },
            isBn = isBn,
            bengaliNumerals = bengaliNumerals,
            inlineError = dialogError,
            onDismiss = {
                dialogError = null
                activeAction = null
            },
            onSubmit = { amountText, methodCode, chargeId, dateIso, desc ->
                dialogError = null
                val callback: (Boolean, String?) -> Unit = { ok, err ->
                    if (ok) {
                        activeAction = null
                    } else {
                        dialogError = com.example.core.common.ErrorMessageFormatter.format(err, isBn, bengaliNumerals)
                    }
                }
                when (actionType) {
                    DepositActionType.RECEIVE -> viewModel.receiveDeposit(acc.tenancyId, amountText, methodCode, dateIso, desc, callback)
                    DepositActionType.APPLY_CHARGE -> if (chargeId != null) viewModel.applyToCharge(acc.tenancyId, chargeId, amountText, dateIso, desc, callback)
                    DepositActionType.DEDUCT -> viewModel.deductDeposit(acc.tenancyId, amountText, dateIso, desc, callback)
                    DepositActionType.REFUND -> {
                        val full = (MoneyFormatter.parseBdtToPoisha(amountText) ?: 0L) == acc.heldBalancePoisha
                        viewModel.refundDeposit(acc.tenancyId, amountText, methodCode, dateIso, full, desc, callback)
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepositActionDialog(
    account: DepositAccount,
    actionType: DepositActionType,
    paymentMethodCodes: List<String>,
    openCharges: List<Charge>,
    isBn: Boolean,
    bengaliNumerals: Boolean,
    inlineError: String?,
    onDismiss: () -> Unit,
    onSubmit: (amountText: String, methodCode: String, chargeId: String?, dateIso: String, desc: String) -> Unit
) {
    val defaultAmount = when (actionType) {
        DepositActionType.RECEIVE -> (account.requiredAmountPoisha - account.heldBalancePoisha).takeIf { it > 0L }
            ?.let { MoneyFormatter.formatAmountOnly(it) } ?: ""
        DepositActionType.REFUND -> MoneyFormatter.formatAmountOnly(account.heldBalancePoisha)
        DepositActionType.APPLY_CHARGE -> openCharges.firstOrNull()?.let {
            MoneyFormatter.formatAmountOnly(minOf(account.heldBalancePoisha, it.outstandingPoisha))
        } ?: ""
        DepositActionType.DEDUCT -> ""
    }
    var amount by remember { mutableStateOf(defaultAmount) }
    var methodCode by remember { mutableStateOf(paymentMethodCodes.firstOrNull() ?: "CASH") }
    var methodOpen by remember { mutableStateOf(false) }
    var selectedCharge by remember { mutableStateOf(openCharges.firstOrNull()) }
    var chargeOpen by remember { mutableStateOf(false) }
    var dateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    val title = when (actionType) {
        DepositActionType.RECEIVE -> stringResource(R.string.receive_deposit_title)
        DepositActionType.APPLY_CHARGE -> stringResource(R.string.apply_deposit_charge_title)
        DepositActionType.DEDUCT -> stringResource(R.string.deduct_deposit_title)
        DepositActionType.REFUND -> stringResource(R.string.refund_deposit_title)
    }
    var description by remember { mutableStateOf(title) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${stringResource(R.string.currently_held_label)}: ${MoneyFormatter.formatBdt(account.heldBalancePoisha, bengaliNumerals = bengaliNumerals)}", style = MaterialTheme.typography.bodySmall)
                if (inlineError != null) {
                    Text(inlineError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (actionType == DepositActionType.APPLY_CHARGE) {
                    ExposedDropdownMenuBox(expanded = chargeOpen, onExpandedChange = { chargeOpen = !chargeOpen }) {
                        OutlinedTextField(
                            value = selectedCharge?.let { "${it.description} (${MoneyFormatter.formatBdt(it.outstandingPoisha, bengaliNumerals = bengaliNumerals)})" } ?: stringResource(R.string.select_charge),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.target_charge_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = chargeOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = chargeOpen, onDismissRequest = { chargeOpen = false }) {
                            openCharges.forEach { ch ->
                                DropdownMenuItem(
                                    text = { Text("${ch.description} (${MoneyFormatter.formatBdt(ch.outstandingPoisha, bengaliNumerals = bengaliNumerals)})") },
                                    onClick = { selectedCharge = ch; chargeOpen = false }
                                )
                            }
                        }
                    }
                }
                if (actionType == DepositActionType.RECEIVE || actionType == DepositActionType.REFUND) {
                    ExposedDropdownMenuBox(expanded = methodOpen, onExpandedChange = { methodOpen = !methodOpen }) {
                        OutlinedTextField(
                            value = LocalizationHelper.paymentMethodLabel(methodCode, isBn),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.payment_method)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = methodOpen, onDismissRequest = { methodOpen = false }) {
                            paymentMethodCodes.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(LocalizationHelper.paymentMethodLabel(m, isBn)) },
                                    onClick = { methodCode = m; methodOpen = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.amount_bdt_required)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = stringResource(R.string.date_yyyy_mm_dd),
                    valueIso = dateIso,
                    onDateSelected = { dateIso = it },
                    isBengali = isBn,
                    bengaliNumerals = bengaliNumerals,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amount, methodCode, selectedCharge?.id, dateIso, description) },
                enabled = (MoneyFormatter.parseBdtToPoisha(amount) ?: 0L) > 0L
            ) {
                Text(stringResource(R.string.confirm_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
