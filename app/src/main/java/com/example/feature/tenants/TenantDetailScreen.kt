package com.example.feature.tenants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import com.example.core.designsystem.ConfirmationDialog
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.domain.model.ChargeStatus
import com.example.domain.model.Property
import com.example.domain.model.Tenancy
import com.example.domain.model.TenancyStatus
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus

@Composable
fun TenantDetailScreen(
    tenantId: String,
    viewModel: TenantsViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    onCollectPayment: (String) -> Unit,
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

    val summary = state.summaries.firstOrNull { it.tenant.id == tenantId }
    val tenant = summary?.tenant
    val tenancies = state.tenancies.filter { it.tenantId == tenantId }
    val hasActiveTenancy = tenancies.any { it.status == TenancyStatus.ACTIVE }
    val unitsById = state.units.associateBy { it.id }
    val propsById = state.properties.associateBy { it.id }
    val vacantUnits = state.units.filter { it.status == UnitStatus.VACANT }
    val tenantCharges = state.charges.filter { it.tenantId == tenantId && it.status != ChargeStatus.REVERSED }
    val tenantPayments = state.payments.filter { it.tenantId == tenantId }

    var showEditTenant by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showAssignUnitDialog by remember { mutableStateOf(false) }
    var reviseTenancy by remember { mutableStateOf<Tenancy?>(null) }
    var endTenancyTarget by remember { mutableStateOf<Tenancy?>(null) }

    Scaffold(
        topBar = {
            TaskFlowTopBar(
                title = tenant?.fullName ?: stringResource(R.string.tenant_statement_title),
                subtitle = tenant?.mobileNumber,
                onBack = onBack
            )
        }
    ) { padding ->
        if (tenant == null || summary == null) {
            EmptyStateView(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.tenant_not_found),
                description = stringResource(R.string.no_tenants_found_desc),
                modifier = Modifier.padding(padding).padding(20.dp)
            )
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
                    LedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.financial_statement), style = MaterialTheme.typography.titleMedium)
                                if (tenant.address.isNotBlank()) {
                                    Text(tenant.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row {
                                IconButton(onClick = { showEditTenant = true }) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { showArchiveConfirm = true }) {
                                    Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.archive_tenant))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(stringResource(R.string.total_billed_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(MoneyFormatter.formatBdt(summary.totalBilledPoisha, bengaliNumerals = bengaliNumerals))
                            }
                            Column {
                                Text(stringResource(R.string.outstanding), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(
                                    MoneyFormatter.formatBdt(summary.outstandingPoisha, bengaliNumerals = bengaliNumerals),
                                    color = if (summary.outstandingPoisha > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Column {
                                Text(stringResource(R.string.filter_advance), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(
                                    MoneyFormatter.formatBdt(summary.advanceBalancePoisha, bengaliNumerals = bengaliNumerals),
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onCollectPayment(tenantId) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().testTag("tenant_detail_collect_button")
                        ) {
                            Text(stringResource(R.string.collect_payment))
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${stringResource(R.string.tenancy_history)} (${tenancies.size})", style = MaterialTheme.typography.titleMedium)
                        if (!hasActiveTenancy) {
                            FilledTonalButton(
                                onClick = { showAssignUnitDialog = true },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.testTag("assign_tenant_to_unit_button")
                            ) {
                                Icon(Icons.Filled.AddHome, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.assign_to_vacant_unit))
                            }
                        }
                    }
                }

                items(tenancies, key = { it.id }) { tenancy ->
                    val unit = unitsById[tenancy.unitId]
                    val rentTerms by viewModel.observeRentTerms(tenancy.id).collectAsStateWithLifecycle(emptyList())
                    val todayIso = DateUtil.todayIso()
                    val currentRent = (rentTerms.firstOrNull { it.effectiveFromIso <= todayIso } ?: rentTerms.lastOrNull())?.monthlyRentPoisha ?: 0L
                    LedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.unit_display, unit?.unitNumber ?: tenancy.unitId), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = stringResource(
                                        R.string.tenancy_dates_due,
                                        DateUtil.formatDisplayDate(tenancy.startDateIso),
                                        tenancy.endDateIso?.let { DateUtil.formatDisplayDate(it) } ?: stringResource(R.string.ongoing_label),
                                        tenancy.dueDay
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusTag(
                                text = LocalizationHelper.tenancyStatusLabel(tenancy.status),
                                containerColor = if (tenancy.status == TenancyStatus.ACTIVE) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (tenancy.status == TenancyStatus.ACTIVE) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(
                                R.string.current_rent_terms,
                                MoneyFormatter.formatBdt(currentRent, bengaliNumerals = bengaliNumerals),
                                rentTerms.size
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (tenancy.status == TenancyStatus.ACTIVE) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { reviseTenancy = tenancy },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.revise_rent))
                                }
                                OutlinedButton(
                                    onClick = { endTenancyTarget = tenancy },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.end_tenancy))
                                }
                            }
                        }
                    }
                }

                item {
                    Text("${stringResource(R.string.charges_statement)} (${tenantCharges.size})", style = MaterialTheme.typography.titleMedium)
                }

                items(tenantCharges, key = { it.id }) { ch ->
                    LedgerCard(
                        onClick = { onInspectTransaction(ch.journalEntryId) },
                        modifier = Modifier.testTag("tenant_charge_${ch.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.description, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = stringResource(
                                        R.string.charge_due_paid,
                                        DateUtil.formatDisplayDate(ch.dueDateIso),
                                        MoneyFormatter.formatBdt(ch.paidAmountPoisha, bengaliNumerals = bengaliNumerals)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                MoneyText(MoneyFormatter.formatBdt(ch.netAmountPoisha, bengaliNumerals = bengaliNumerals))
                                Text(
                                    text = LocalizationHelper.chargeStatusLabel(ch.status),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ch.outstandingPoisha > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        if (ch.outstandingPoisha > 0L && summary.advanceBalancePoisha > 0L) {
                            Spacer(Modifier.height(8.dp))
                            val applyAmt = minOf(ch.outstandingPoisha, summary.advanceBalancePoisha)
                            OutlinedButton(
                                onClick = { viewModel.applyAdvanceToCharge(tenantId, ch.id, applyAmt) },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text("${stringResource(R.string.apply_advance)} (${MoneyFormatter.formatBdt(applyAmt)})")
                            }
                        }
                    }
                }

                if (tenantPayments.isNotEmpty()) {
                    item {
                        Text(
                            text = "${stringResource(R.string.payment_history)} (${tenantPayments.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(tenantPayments, key = { it.id }) { pay ->
                        LedgerCard(
                            onClick = { onInspectTransaction(pay.journalEntryId) },
                            modifier = Modifier.testTag("tenant_payment_${pay.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val isBn = LocalizationHelper.isCurrentLocaleBengali()
                                    val localizedStatus = if (pay.status == "REVERSED") {
                                        stringResource(R.string.status_reversed)
                                    } else {
                                        stringResource(R.string.status_posted)
                                    }
                                    Text("${pay.receiptNumber} • ${LocalizationHelper.paymentMethodLabel(pay.paymentMethodCode, isBn)}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${DateUtil.formatDisplayDate(pay.transactionDateIso)} • $localizedStatus",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MoneyText(
                                    formatted = MoneyFormatter.formatBdt(
                                        pay.totalAmountPoisha,
                                        showSign = pay.status == "POSTED",
                                        bengaliNumerals = bengaliNumerals
                                    ),
                                    color = if (pay.status == "REVERSED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditTenant && tenant != null) {
        TenantFormDialog(
            initial = tenant,
            onDismiss = { showEditTenant = false },
            onSave = { name, mobile, addr, photo, idType, idNum, emName, emPhone, notes ->
                viewModel.saveTenant(tenant.id, name, mobile, addr, photo, idType, idNum, emName, emPhone, notes)
                showEditTenant = false
            }
        )
    }

    if (showArchiveConfirm && tenant != null) {
        ConfirmationDialog(
            title = stringResource(R.string.archive_tenant_title),
            message = stringResource(R.string.archive_tenant_msg),
            confirmLabel = stringResource(R.string.archive_action),
            onConfirm = {
                viewModel.archiveTenant(tenant.id, true)
                showArchiveConfirm = false
                onBack()
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }

    reviseTenancy?.let { target ->
        var newRent by remember { mutableStateOf("") }
        var effectiveDate by remember { mutableStateOf(DateUtil.todayIso()) }
        val defaultReason = stringResource(R.string.annual_rent_adjustment)
        var reason by remember { mutableStateOf(defaultReason) }
        AlertDialog(
            onDismissRequest = { reviseTenancy = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.create_rent_term_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.create_rent_term_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newRent,
                        onValueChange = { newRent = it },
                        label = { Text(stringResource(R.string.new_monthly_rent_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = effectiveDate,
                        onValueChange = { effectiveDate = it },
                        label = { Text(stringResource(R.string.effective_date_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(stringResource(R.string.reason_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addRentRevision(target.id, newRent, effectiveDate, reason)
                        reviseTenancy = null
                    },
                    enabled = newRent.isNotBlank() && DateUtil.isValidIsoDate(effectiveDate)
                ) {
                    Text(stringResource(R.string.save_term))
                }
            },
            dismissButton = {
                TextButton(onClick = { reviseTenancy = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    endTenancyTarget?.let { target ->
        var endDate by remember { mutableStateOf(DateUtil.todayIso()) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { endTenancyTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.end_terminate_tenancy_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text(stringResource(R.string.end_date_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(stringResource(R.string.reason_settlement_notes)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.endTenancy(target.id, endDate, terminate = true, reason = reason)
                        endTenancyTarget = null
                    },
                    enabled = DateUtil.isValidIsoDate(endDate),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.terminate_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.endTenancy(target.id, endDate, terminate = false, reason = reason)
                        endTenancyTarget = null
                    },
                    enabled = DateUtil.isValidIsoDate(endDate)
                ) {
                    Text(stringResource(R.string.mark_ended_action))
                }
            }
        )
    }

    if (showAssignUnitDialog) {
        AssignVacantUnitDialog(
            vacantUnits = vacantUnits,
            propsById = propsById,
            onDismiss = { showAssignUnitDialog = false },
            onAssign = { unitId, startIso, rentText, depositText, dueDay, agreementNo, notes ->
                viewModel.assignTenantToUnit(
                    unitId = unitId,
                    tenantId = tenantId,
                    startDateIso = startIso,
                    rentText = rentText,
                    depositText = depositText,
                    dueDay = dueDay,
                    agreementNo = agreementNo,
                    notes = notes
                )
                showAssignUnitDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignVacantUnitDialog(
    vacantUnits: List<UnitItem>,
    propsById: Map<String, Property>,
    onDismiss: () -> Unit,
    onAssign: (unitId: String, startIso: String, rentText: String, depositText: String, dueDay: Int, agreementNo: String?, notes: String) -> Unit
) {
    var selectedUnit by remember { mutableStateOf(vacantUnits.firstOrNull()) }
    var unitMenuOpen by remember { mutableStateOf(false) }
    var startDateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var rentText by remember { mutableStateOf(selectedUnit?.let { MoneyFormatter.formatAmountOnly(it.defaultRentPoisha) } ?: "") }
    var depositText by remember { mutableStateOf(selectedUnit?.let { MoneyFormatter.formatAmountOnly(it.defaultRentPoisha * 2L) } ?: "") }
    var dueDayText by remember { mutableStateOf("5") }
    var agreementNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
        title = { Text(stringResource(R.string.assign_to_vacant_unit)) },
        text = {
            if (vacantUnits.isEmpty()) {
                Text(stringResource(R.string.no_vacant_units_msg))
            } else {
                val propFallback = stringResource(R.string.property_fallback)
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposedDropdownMenuBox(expanded = unitMenuOpen, onExpandedChange = { unitMenuOpen = !unitMenuOpen }) {
                        val unitLabel = selectedUnit?.let {
                            "${propsById[it.propertyId]?.name ?: propFallback} • ${stringResource(R.string.unit_display, it.unitNumber)}"
                        } ?: stringResource(R.string.select_vacant_unit)
                        OutlinedTextField(
                            value = unitLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.vacant_unit_required)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = unitMenuOpen, onDismissRequest = { unitMenuOpen = false }) {
                            vacantUnits.forEach { u ->
                                val pName = propsById[u.propertyId]?.name ?: propFallback
                                DropdownMenuItem(
                                    text = { Text("$pName • ${stringResource(R.string.unit_display, u.unitNumber)} (${MoneyFormatter.formatBdt(u.defaultRentPoisha)})") },
                                    onClick = {
                                        selectedUnit = u
                                        rentText = MoneyFormatter.formatAmountOnly(u.defaultRentPoisha)
                                        depositText = MoneyFormatter.formatAmountOnly(u.defaultRentPoisha * 2L)
                                        unitMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = rentText,
                        onValueChange = { rentText = it },
                        label = { Text(stringResource(R.string.monthly_rent_required)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it },
                        label = { Text(stringResource(R.string.required_deposit_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startDateIso,
                            onValueChange = { startDateIso = it },
                            label = { Text(stringResource(R.string.start_short_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = dueDayText,
                            onValueChange = { dueDayText = it },
                            label = { Text(stringResource(R.string.due_day_short)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedTextField(
                        value = agreementNo,
                        onValueChange = { agreementNo = it },
                        label = { Text(stringResource(R.string.agreement_ref_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.agreement_terms_label)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (vacantUnits.isNotEmpty()) {
                Button(
                    onClick = {
                        selectedUnit?.let { u ->
                            onAssign(
                                u.id,
                                startDateIso,
                                rentText,
                                depositText,
                                (MoneyFormatter.toAsciiDigits(dueDayText.trim()).toIntOrNull() ?: 5).coerceIn(1, 28),
                                agreementNo,
                                notes
                            )
                        }
                    },
                    enabled = selectedUnit != null && DateUtil.isValidIsoDate(startDateIso),
                    modifier = Modifier.testTag("confirm_assign_vacant_unit")
                ) {
                    Text(stringResource(R.string.start_tenancy))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close_label)) }
        }
    )
}
