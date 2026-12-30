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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.DatePickerField
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.domain.model.ChargeStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivePaymentScreen(
    preselectedTenantId: String?,
    viewModel: PaymentsViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    onInspectTransaction: (String) -> Unit = {},
    onOpenTenants: () -> Unit = {}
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

    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current
    LaunchedEffect(isBn, bengaliNumerals) {
        viewModel.setLanguagePrefs(isBn, bengaliNumerals)
    }

    var tenantPickerExpanded by remember { mutableStateOf(false) }
    var tenantSearchQuery by remember { mutableStateOf("") }
    val filteredTenantSummaries = remember(state.tenantSummaries, tenantSearchQuery) {
        val q = tenantSearchQuery.trim()
        if (q.isEmpty()) state.tenantSummaries
        else state.tenantSummaries.filter {
            it.tenant.fullName.contains(q, ignoreCase = true) ||
                it.tenant.mobileNumber.contains(q, ignoreCase = true)
        }
    }

    var amountText by remember { mutableStateOf("") }
    var lastAutoFilledTenantId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedSummary?.tenant?.id) {
        val currentId = selectedSummary?.tenant?.id
        if (currentId != null && currentId != lastAutoFilledTenantId) {
            lastAutoFilledTenantId = currentId
            amountText = selectedSummary.outstandingPoisha
                .takeIf { it > 0L }
                ?.let { MoneyFormatter.formatAmountOnly(it) } ?: ""
        }
    }

    var selectedMethodCode by remember { mutableStateOf("CASH") }
    var referenceNumber by remember { mutableStateOf("") }
    var txDateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var notes by remember { mutableStateOf("") }
    var reverseTargetId by remember { mutableStateOf<String?>(null) }
    var reverseReason by remember { mutableStateOf("") }
    var manualAllocationMode by remember { mutableStateOf(false) }
    val manualAllocations = remember(selectedSummary?.tenant?.id) { mutableStateMapOf<String, String>() }

    val ownerReversalText = stringResource(R.string.owner_reversal_default)
    val parsedPoisha = MoneyFormatter.parseBdtToPoisha(amountText) ?: 0L
    val totalOpenDue = openCharges.sumOf { it.outstandingPoisha }
    val explicitAllocMap: Map<String, Long>? = if (manualAllocationMode) {
        openCharges.mapNotNull { ch ->
            val raw = manualAllocations[ch.id].orEmpty().trim()
            if (raw.isEmpty()) null
            else {
                val p = MoneyFormatter.parseBdtToPoisha(raw) ?: 0L
                if (p > 0L) ch.id to minOf(p, ch.outstandingPoisha) else null
            }
        }.toMap().takeIf { it.isNotEmpty() }
    } else null
    val previewAllocated = if (manualAllocationMode && explicitAllocMap != null) {
        minOf(parsedPoisha, explicitAllocMap.values.sum())
    } else {
        minOf(parsedPoisha, totalOpenDue)
    }
    val previewAdvance = (parsedPoisha - previewAllocated).coerceAtLeast(0L)
    val manualOverAllocated = manualAllocationMode && explicitAllocMap != null && explicitAllocMap.values.sum() > parsedPoisha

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
                title = stringResource(R.string.receive_payment_title),
                subtitle = "${DateUtil.formatDisplayDate(txDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)} • ${stringResource(R.string.offline_receipt_subtitle)}",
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
                                    notes = notes,
                                    explicitAllocations = explicitAllocMap
                                )
                            },
                            enabled = parsedPoisha > 0L && !manualOverAllocated,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp)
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
            if (state.tenantSummaries.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Receipt,
                    title = stringResource(R.string.no_tenants_available),
                    description = stringResource(R.string.no_tenants_available_desc),
                    actionLabel = stringResource(R.string.go_to_tenants),
                    onAction = onOpenTenants,
                    modifier = Modifier.padding(20.dp)
                )
                return@Scaffold
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tenantSearchQuery,
                            onValueChange = {
                                tenantSearchQuery = it
                                tenantPickerExpanded = true
                            },
                            label = { Text(stringResource(R.string.select_tenant)) },
                            placeholder = { Text(stringResource(R.string.search_tenant_hint)) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = if (tenantSearchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { tenantSearchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("payment_tenant_search")
                        )
                        if (tenantPickerExpanded || selectedSummary == null) {
                            val countLabel = LocalizationHelper.toDisplayDigits(
                                filteredTenantSummaries.size.toString(),
                                bengaliNumerals
                            )
                            Text(
                                text = stringResource(R.string.matching_tenants_count, countLabel),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LedgerCard {
                                if (filteredTenantSummaries.isEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.no_matching_tenants_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { tenantSearchQuery = "" }) {
                                            Text(stringResource(R.string.clear_search))
                                        }
                                    }
                                } else {
                                    filteredTenantSummaries.take(8).forEachIndexed { idx, ts ->
                                        val isCurrent = ts.tenant.id == selectedSummary?.tenant?.id
                                        Surface(
                                            onClick = {
                                                viewModel.selectTenant(ts.tenant.id)
                                                tenantSearchQuery = ""
                                                tenantPickerExpanded = false
                                            },
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            } else {
                                                Color.Transparent
                                            },
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("pick_tenant_${ts.tenant.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(ts.tenant.fullName, style = MaterialTheme.typography.titleSmall)
                                                    if (ts.tenant.mobileNumber.isNotBlank()) {
                                                        Text(
                                                            ts.tenant.mobileNumber,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                MoneyText(
                                                    formatted = MoneyFormatter.formatBdt(
                                                        ts.outstandingPoisha,
                                                        bengaliNumerals = bengaliNumerals
                                                    ),
                                                    style = MonoTextStyles.Small,
                                                    color = if (ts.outstandingPoisha > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                        if (idx < minOf(filteredTenantSummaries.size, 8) - 1) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        }
                                    }
                                }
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
                                TextButton(
                                    onClick = { tenantPickerExpanded = !tenantPickerExpanded },
                                    modifier = Modifier.testTag("change_payment_tenant_button")
                                ) {
                                    Text(stringResource(R.string.change_tenant))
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
                        OutlinedTextField(
                            value = referenceNumber,
                            onValueChange = { referenceNumber = it },
                            label = { Text(stringResource(R.string.reference_trxid)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        DatePickerField(
                            label = stringResource(R.string.date_yyyy_mm_dd),
                            valueIso = txDateIso,
                            onDateSelected = { txDateIso = it },
                            isBengali = isBn,
                            bengaliNumerals = bengaliNumerals,
                            modifier = Modifier.fillMaxWidth()
                        )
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
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(stringResource(R.string.open_charges_fifo), style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        stringResource(R.string.allocate_specific_bills),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        stringResource(R.string.manual_allocation_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = manualAllocationMode,
                                    onCheckedChange = { manualAllocationMode = it },
                                    modifier = Modifier.testTag("manual_allocation_switch")
                                )
                            }
                        }
                    }
                    item {
                        LedgerCard {
                            var remaining = parsedPoisha
                            openCharges.forEachIndexed { idx, ch ->
                                val fifoAlloc = minOf(remaining, ch.outstandingPoisha)
                                remaining -= fifoAlloc
                                val manualValue = manualAllocations[ch.id].orEmpty()
                                val manualPoisha = MoneyFormatter.parseBdtToPoisha(manualValue) ?: 0L
                                val shownAlloc = if (manualAllocationMode) minOf(manualPoisha, ch.outstandingPoisha) else fifoAlloc
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ch.description, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${DateUtil.formatDisplayDate(ch.dueDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)} • ${stringResource(R.string.due_amount_label, MoneyFormatter.formatBdt(ch.outstandingPoisha, bengaliNumerals = bengaliNumerals))}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        MoneyText(
                                            formatted = MoneyFormatter.formatBdt(shownAlloc, bengaliNumerals = bengaliNumerals),
                                            color = if (shownAlloc > 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (manualAllocationMode) {
                                        val exceedsCharge = manualPoisha > ch.outstandingPoisha
                                        OutlinedTextField(
                                            value = manualValue,
                                            onValueChange = { manualAllocations[ch.id] = it },
                                            label = { Text(stringResource(R.string.amount_bdt_required)) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            isError = exceedsCharge,
                                            supportingText = if (exceedsCharge) {
                                                {
                                                    Text(
                                                        stringResource(
                                                            R.string.manual_alloc_max_hint,
                                                            MoneyFormatter.formatBdt(ch.outstandingPoisha, bengaliNumerals = bengaliNumerals)
                                                        )
                                                    )
                                                }
                                            } else null,
                                            modifier = Modifier.fillMaxWidth().testTag("manual_alloc_${ch.id}")
                                        )
                                    }
                                }
                                if (idx < openCharges.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                            if (manualOverAllocated) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "নির্বাচিত বিলের যোগফল পেমেন্টের পরিমাণের চেয়ে বেশি।"
                                    } else {
                                        "Allocated amounts exceed the payment amount."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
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
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val payStatusLabel = if (p.status == "POSTED") {
                                            stringResource(R.string.status_posted)
                                        } else {
                                            stringResource(R.string.status_reversed)
                                        }
                                        val payMethodLabel = LocalizationHelper.paymentMethodLabel(p.paymentMethodCode, isBn)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${p.receiptNumber} • $payMethodLabel", style = MaterialTheme.typography.titleSmall)
                                                Text("${DateUtil.formatDisplayDate(p.transactionDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)} • $payStatusLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            MoneyText(MoneyFormatter.formatBdt(p.totalAmountPoisha, bengaliNumerals = bengaliNumerals))
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = { onInspectTransaction(p.journalEntryId) },
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier.testTag("share_receipt_${p.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.open_receipt_share))
                                            }
                                            if (p.status == "POSTED") {
                                                TextButton(
                                                    onClick = {
                                                        reverseReason = ""
                                                        reverseTargetId = p.id
                                                    }
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.reverse_action),
                                                        color = MaterialTheme.colorScheme.error
                                                    )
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
        AlertDialog(
            onDismissRequest = { reverseTargetId = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.reverse_payment_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.reverse_payment_msg), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reverseReason,
                        onValueChange = { reverseReason = it },
                        label = { Text(stringResource(R.string.reversal_reason_label)) },
                        placeholder = { Text(ownerReversalText) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reverse_payment_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reversePayment(payId, reverseReason.ifBlank { ownerReversalText })
                        reverseTargetId = null
                    }
                ) {
                    Text(stringResource(R.string.reverse_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseTargetId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
