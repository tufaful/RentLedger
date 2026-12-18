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
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.domain.model.Charge
import com.example.domain.model.DepositAccount
import com.example.domain.model.TenancyStatus

private enum class DepositActionType { RECEIVE, APPLY_CHARGE, DEDUCT, REFUND }

@Composable
fun SecurityDepositScreen(
    viewModel: DepositsViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    onInspectTransaction: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val postedEntryId by viewModel.lastPostedJournalEntryId.collectAsStateWithLifecycle()
    var activeAction by remember { mutableStateOf<Pair<DepositAccount, DepositActionType>?>(null) }

    LaunchedEffect(postedEntryId) {
        postedEntryId?.let { id ->
            onInspectTransaction(id)
            viewModel.consumePostedVoucher()
        }
    }

    val tenancyMap = remember(state.tenancies) { state.tenancies.associateBy { it.id } }
    val tenantMap = remember(state.tenants) { state.tenants.associateBy { it.id } }
    val unitMap = remember(state.units) { state.units.associateBy { it.id } }

    val totalHeld = state.deposits.sumOf { it.heldBalancePoisha }
    val totalRequired = state.deposits.sumOf { it.requiredAmountPoisha }

    Scaffold(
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
            if (state.errorMessage != null || state.statusMessage != null) {
                Snackbar(
                    action = { TextButton(onClick = viewModel::clearMessages) { Text(stringResource(R.string.ok_label)) } },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(state.errorMessage ?: state.statusMessage ?: "")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.total_deposit_liability_title), style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = MoneyFormatter.formatBdt(totalHeld, bengaliNumerals = bengaliNumerals),
                                style = MaterialTheme.typography.displaySmall,
                                modifier = Modifier.testTag("total_deposit_liability")
                            )
                            Text(
                                text = stringResource(R.string.deposit_liability_note),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                if (state.deposits.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.VerifiedUser,
                            title = stringResource(R.string.no_deposit_accounts),
                            description = stringResource(R.string.no_deposit_accounts_desc)
                        )
                    }
                } else {
                    items(state.deposits, key = { it.id }) { acc ->
                        val tenancy = tenancyMap[acc.tenancyId]
                        val tenant = tenantMap[acc.tenantId]
                        val unit = tenancy?.let { unitMap[it.unitId] }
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
                                    val statusDisplay = tenancy?.status?.let { LocalizationHelper.tenancyStatusLabel(it) } ?: ""
                                    Text(
                                        "$unitDisplay • $statusDisplay",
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { activeAction = acc to DepositActionType.RECEIVE },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.receive_deposit))
                                }
                                OutlinedButton(
                                    onClick = { activeAction = acc to DepositActionType.DEDUCT },
                                    enabled = acc.heldBalancePoisha > 0L,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.deduct_deposit))
                                }
                                OutlinedButton(
                                    onClick = { activeAction = acc to DepositActionType.REFUND },
                                    enabled = acc.heldBalancePoisha > 0L,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.refund_deposit))
                                }
                            }
                            if (acc.heldBalancePoisha > 0L && tenantCharges.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { activeAction = acc to DepositActionType.APPLY_CHARGE },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${stringResource(R.string.apply_to_open_charge)} (${tenantCharges.size})")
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
                                            Text("${LocalizationHelper.depositTxLabel(tx.transactionType)} • ${LocalizationHelper.paymentMethodLabel(tx.paymentMethodCode, isBn)}", style = MaterialTheme.typography.titleSmall)
                                            Text("${DateUtil.formatDisplayDate(tx.transactionDateIso)} • ${tx.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            onDismiss = { activeAction = null },
            onSubmit = { amountText, methodCode, chargeId, dateIso, desc ->
                when (actionType) {
                    DepositActionType.RECEIVE -> viewModel.receiveDeposit(acc.tenancyId, amountText, methodCode, dateIso, desc)
                    DepositActionType.APPLY_CHARGE -> if (chargeId != null) viewModel.applyToCharge(acc.tenancyId, chargeId, amountText, dateIso, desc)
                    DepositActionType.DEDUCT -> viewModel.deductDeposit(acc.tenancyId, amountText, dateIso, desc)
                    DepositActionType.REFUND -> {
                        val full = (MoneyFormatter.parseBdtToPoisha(amountText) ?: 0L) == acc.heldBalancePoisha
                        viewModel.refundDeposit(acc.tenancyId, amountText, methodCode, dateIso, full, desc)
                    }
                }
                activeAction = null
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
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${stringResource(R.string.currently_held_label)}: ${MoneyFormatter.formatBdt(account.heldBalancePoisha)}", style = MaterialTheme.typography.bodySmall)
                if (actionType == DepositActionType.APPLY_CHARGE) {
                    ExposedDropdownMenuBox(expanded = chargeOpen, onExpandedChange = { chargeOpen = !chargeOpen }) {
                        OutlinedTextField(
                            value = selectedCharge?.let { "${it.description} (${MoneyFormatter.formatBdt(it.outstandingPoisha)})" } ?: stringResource(R.string.select_charge),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.target_charge_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = chargeOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = chargeOpen, onDismissRequest = { chargeOpen = false }) {
                            openCharges.forEach { ch ->
                                DropdownMenuItem(
                                    text = { Text("${ch.description} (${MoneyFormatter.formatBdt(ch.outstandingPoisha)})") },
                                    onClick = { selectedCharge = ch; chargeOpen = false }
                                )
                            }
                        }
                    }
                }
                if (actionType == DepositActionType.RECEIVE || actionType == DepositActionType.REFUND) {
                    val isBn = LocalizationHelper.isCurrentLocaleBengali()
                    ExposedDropdownMenuBox(expanded = methodOpen, onExpandedChange = { methodOpen = !methodOpen }) {
                        OutlinedTextField(
                            value = LocalizationHelper.paymentMethodLabel(methodCode, isBn),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.payment_method)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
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
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = { Text(stringResource(R.string.date_yyyy_mm_dd)) },
                    singleLine = true,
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
