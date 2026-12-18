package com.example.feature.payments

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.ConfirmationDialog
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.TaskFlowTopBar
import com.example.domain.model.ChargeStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivePaymentScreen(
    preselectedTenantId: String?,
    viewModel: PaymentsViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    onInspectTransaction: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val postedEntryId by viewModel.lastPostedJournalEntryId.collectAsStateWithLifecycle()

    LaunchedEffect(postedEntryId) {
        postedEntryId?.let { id ->
            onInspectTransaction(id)
            viewModel.consumePostedVoucher()
        }
    }

    LaunchedEffect(preselectedTenantId) {
        if (!preselectedTenantId.isNullOrBlank()) {
            viewModel.selectTenant(preselectedTenantId)
        }
    }

    val selectedSummary = state.tenantSummaries.firstOrNull { it.tenant.id == state.selectedTenantId }
        ?: state.tenantSummaries.firstOrNull()
    val openCharges = remember(state.allCharges, selectedSummary) {
        if (selectedSummary == null) emptyList()
        else state.allCharges.filter {
            it.tenantId == selectedSummary.tenant.id &&
                it.status in listOf(ChargeStatus.UNPAID, ChargeStatus.PARTIAL) &&
                it.outstandingPoisha > 0L
        }.sortedBy { it.dueDateIso }
    }

    var tenantMenuOpen by remember { mutableStateOf(false) }
    var amountText by remember(selectedSummary?.tenant?.id, selectedSummary?.outstandingPoisha) {
        mutableStateOf(
            selectedSummary?.outstandingPoisha?.takeIf { it > 0L }
                ?.let { MoneyFormatter.formatAmountOnly(it) } ?: ""
        )
    }
    var selectedMethodCode by remember { mutableStateOf("CASH") }
    var referenceNumber by remember { mutableStateOf("") }
    var txDateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var notes by remember { mutableStateOf("") }
    var reverseTargetId by remember { mutableStateOf<String?>(null) }

    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    val ownerReversalText = stringResource(R.string.owner_reversal_default)
    val parsedPoisha = MoneyFormatter.parseBdtToPoisha(amountText) ?: 0L
    val totalOpenDue = openCharges.sumOf { it.outstandingPoisha }
    val previewAllocated = minOf(parsedPoisha, totalOpenDue)
    val previewAdvance = (parsedPoisha - previewAllocated).coerceAtLeast(0L)

    Scaffold(
        topBar = {
            TaskFlowTopBar(
                title = stringResource(R.string.receive_payment_title),
                subtitle = "${DateUtil.formatDisplayDate(txDateIso)} • ${stringResource(R.string.offline_receipt_subtitle)}",
                onBack = onBack
            )
        },
        bottomBar = {
            if (!state.isLoading && selectedSummary != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Button(
                            onClick = {
                                viewModel.postPayment(
                                    tenantId = selectedSummary.tenant.id,
                                    tenancyId = selectedSummary.activeTenancy?.id,
                                    amountText = amountText,
                                    methodCode = selectedMethodCode,
                                    referenceNumber = referenceNumber,
                                    transactionDateIso = txDateIso,
                                    notes = notes
                                )
                            },
                            enabled = parsedPoisha > 0L,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("post_payment_button")
                        ) {
                            Text(stringResource(R.string.post_payment_generate_receipt))
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            com.example.core.designsystem.LoadingStateView(modifier = Modifier.fillMaxSize().padding(padding))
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

            if (state.tenantSummaries.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Receipt,
                    title = stringResource(R.string.no_tenants_available),
                    description = stringResource(R.string.no_tenants_available_desc),
                    modifier = Modifier.padding(20.dp)
                )
                return@Scaffold
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    ExposedDropdownMenuBox(
                        expanded = tenantMenuOpen,
                        onExpandedChange = { tenantMenuOpen = !tenantMenuOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedSummary?.tenant?.fullName ?: stringResource(R.string.select_tenant),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.select_tenant)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tenantMenuOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = tenantMenuOpen,
                            onDismissRequest = { tenantMenuOpen = false }
                        ) {
                            state.tenantSummaries.forEach { ts ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${ts.tenant.fullName} (${stringResource(R.string.due_amount_label, MoneyFormatter.formatBdt(ts.outstandingPoisha, bengaliNumerals = bengaliNumerals))})")
                                    },
                                    onClick = {
                                        viewModel.selectTenant(ts.tenant.id)
                                        tenantMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (selectedSummary != null) {
                    item {
                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(selectedSummary.tenant.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(selectedSummary.tenant.mobileNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(stringResource(R.string.total_due_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MoneyText(
                                        formatted = MoneyFormatter.formatBdt(totalOpenDue, bengaliNumerals = bengaliNumerals),
                                        color = if (totalOpenDue > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            if (selectedSummary.advanceBalancePoisha > 0L) {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.available_advance),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MoneyText(
                                            formatted = MoneyFormatter.formatBdt(selectedSummary.advanceBalancePoisha, bengaliNumerals = bengaliNumerals),
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    val firstOpenCharge = openCharges.firstOrNull()
                                    if (firstOpenCharge != null) {
                                        val applyAmt = minOf(firstOpenCharge.outstandingPoisha, selectedSummary.advanceBalancePoisha)
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.applyAdvanceToCharge(
                                                    tenantId = selectedSummary.tenant.id,
                                                    chargeId = firstOpenCharge.id,
                                                    amountPoisha = applyAmt
                                                )
                                            },
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.testTag("receive_apply_advance_button")
                                        ) {
                                            Text("${stringResource(R.string.apply_advance)} (${MoneyFormatter.formatBdt(applyAmt, bengaliNumerals = bengaliNumerals)})")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text(stringResource(R.string.amount_received_bdt)) },
                            prefix = { Text("৳ ", style = MonoTextStyles.Large) },
                            textStyle = MonoTextStyles.Large,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                        )
                        if (totalOpenDue > 0L) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = parsedPoisha == totalOpenDue,
                                    onClick = { amountText = MoneyFormatter.formatAmountOnly(totalOpenDue) },
                                    label = { Text("${stringResource(R.string.full_due)} (${MoneyFormatter.formatBdt(totalOpenDue, bengaliNumerals = bengaliNumerals)})") }
                                )
                                openCharges.firstOrNull()?.let { firstCharge ->
                                    if (firstCharge.outstandingPoisha < totalOpenDue) {
                                        FilterChip(
                                            selected = parsedPoisha == firstCharge.outstandingPoisha,
                                            onClick = { amountText = MoneyFormatter.formatAmountOnly(firstCharge.outstandingPoisha) },
                                            label = { Text("${stringResource(R.string.oldest_charge)} (${MoneyFormatter.formatBdt(firstCharge.outstandingPoisha, bengaliNumerals = bengaliNumerals)})") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.paymentMethods.forEach { method ->
                                FilterChip(
                                    selected = selectedMethodCode == method.code,
                                    onClick = { selectedMethodCode = method.code },
                                    label = { Text(LocalizationHelper.paymentMethodDisplayName(method, isBn)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = referenceNumber,
                                onValueChange = { referenceNumber = it },
                                label = { Text(stringResource(R.string.reference_trxid)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = txDateIso,
                                onValueChange = { txDateIso = it },
                                label = { Text(stringResource(R.string.date_yyyy_mm_dd)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(stringResource(R.string.payment_notes)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Text(stringResource(R.string.atomic_double_entry_preview), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        val methodLabel = state.paymentMethods.firstOrNull { it.code == selectedMethodCode }
                            ?.let { LocalizationHelper.paymentMethodDisplayName(it, isBn) }
                            ?: LocalizationHelper.paymentMethodLabel(selectedMethodCode, isBn)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.dr_method_asset, methodLabel), style = MaterialTheme.typography.bodySmall)
                            MoneyText(MoneyFormatter.formatBdt(parsedPoisha, bengaliNumerals = bengaliNumerals), style = MonoTextStyles.Small, color = MaterialTheme.colorScheme.tertiary)
                        }
                        if (previewAllocated > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.cr_tenant_receivables), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(MoneyFormatter.formatBdt(previewAllocated, bengaliNumerals = bengaliNumerals), style = MonoTextStyles.Small)
                            }
                        }
                        if (previewAdvance > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.cr_tenant_advance_liability), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(MoneyFormatter.formatBdt(previewAdvance, bengaliNumerals = bengaliNumerals), style = MonoTextStyles.Small)
                            }
                        }
                    }
                }

                if (openCharges.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.open_charges_fifo), style = MaterialTheme.typography.titleMedium)
                    }
                    item {
                        LedgerCard {
                            var remaining = parsedPoisha
                            openCharges.forEachIndexed { idx, ch ->
                                val alloc = minOf(remaining, ch.outstandingPoisha)
                                remaining -= alloc
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.description, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            stringResource(R.string.due_amount_label, MoneyFormatter.formatBdt(ch.outstandingPoisha, bengaliNumerals = bengaliNumerals)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    MoneyText(
                                        formatted = MoneyFormatter.formatBdt(alloc, bengaliNumerals = bengaliNumerals),
                                        color = if (alloc > 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (idx < openCharges.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                val recentPayments = state.payments.filter { it.tenantId == selectedSummary?.tenant?.id }.take(5)
                if (recentPayments.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.recent_payments), style = MaterialTheme.typography.titleMedium)
                    }
                    item {
                        LedgerCard {
                            recentPayments.forEachIndexed { idx, p ->
                                Surface(
                                    onClick = { onInspectTransaction(p.journalEntryId) },
                                    color = Color.Transparent,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recent_payment_${p.id}")
                                 ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val payStatusLabel = if (p.status == "POSTED") {
                                            stringResource(R.string.status_posted)
                                        } else {
                                            stringResource(R.string.status_reversed)
                                        }
                                        val payMethodLabel = LocalizationHelper.paymentMethodLabel(p.paymentMethodCode, isBn)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${p.receiptNumber} • $payMethodLabel", style = MaterialTheme.typography.titleSmall)
                                            Text("${DateUtil.formatDisplayDate(p.transactionDateIso)} • $payStatusLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            MoneyText(MoneyFormatter.formatBdt(p.totalAmountPoisha, bengaliNumerals = bengaliNumerals))
                                            if (p.status == "POSTED") {
                                                OutlinedButton(onClick = { reverseTargetId = p.id }, shape = MaterialTheme.shapes.small) {
                                                    Text(stringResource(R.string.reverse_action))
                                                }
                                            }
                                        }
                                    }
                                }
                                if (idx < recentPayments.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reverseTargetId?.let { payId ->
        ConfirmationDialog(
            title = stringResource(R.string.reverse_payment_title),
            message = stringResource(R.string.reverse_payment_msg),
            confirmLabel = stringResource(R.string.reverse_action),
            isDestructive = true,
            onConfirm = {
                viewModel.reversePayment(payId, ownerReversalText)
                reverseTargetId = null
            },
            onDismiss = { reverseTargetId = null }
        )
    }
}
