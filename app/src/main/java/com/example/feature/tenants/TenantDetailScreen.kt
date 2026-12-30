package com.example.feature.tenants

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.AttachmentPreviewDialog
import com.example.core.designsystem.ConfirmationDialog
import com.example.core.designsystem.DatePickerField
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.domain.model.ChargeStatus
import com.example.domain.model.JournalEntryWithLines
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
    val context = LocalContext.current
    val isBengali = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current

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
    val tenantChargeIds = remember(tenantCharges) { tenantCharges.map { it.id }.toSet() }
    val tenantAdvanceApps = remember(state.activeAdvanceEntries, tenantChargeIds) {
        state.activeAdvanceEntries.filter { it.entry.sourceId in tenantChargeIds }
    }
    val tenantPayments = state.payments.filter { it.tenantId == tenantId }

    var showEditTenant by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showAssignUnitDialog by remember { mutableStateOf(false) }
    var previewPhotoUri by remember { mutableStateOf<String?>(null) }
    var editTenancyTarget by remember { mutableStateOf<Tenancy?>(null) }
    var reviseTenancy by remember { mutableStateOf<Tenancy?>(null) }
    var endTenancyTarget by remember { mutableStateOf<Tenancy?>(null) }
    var reverseAdvanceTarget by remember { mutableStateOf<JournalEntryWithLines?>(null) }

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
                title = tenant?.fullName ?: stringResource(R.string.tenant_statement_title),
                subtitle = tenant?.mobileNumber,
                onBack = onBack
            )
        }
    ) { padding ->
        if (summary == null || tenant == null) {
            EmptyStateView(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.tenant_not_found),
                description = stringResource(R.string.no_tenants_found_desc),
                modifier = Modifier.padding(padding).padding(AppSpacing.ScreenHorizontal)
            )
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
            ) {
                item {
                    LedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!tenant.photoUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = Uri.parse(tenant.photoUri),
                                        contentDescription = stringResource(R.string.view_photo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { previewPhotoUri = tenant.photoUri }
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.financial_statement), style = MaterialTheme.typography.titleMedium)
                                    if (tenant.address.isNotBlank()) {
                                        Text(tenant.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!tenant.photoUri.isNullOrBlank()) {
                                        Text(
                                            text = stringResource(R.string.view_photo),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.clickable { previewPhotoUri = tenant.photoUri }
                                        )
                                    }
                                }
                            }
                            Row {
                                if (tenant.mobileNumber.isNotBlank()) {
                                    IconButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${tenant.mobileNumber.trim()}")))
                                        }
                                    }) {
                                        Icon(Icons.Filled.Call, contentDescription = stringResource(R.string.call_tenant), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${tenant.mobileNumber.trim()}")))
                                        }
                                    }) {
                                        Icon(Icons.Filled.Sms, contentDescription = stringResource(R.string.sms_tenant), tint = MaterialTheme.colorScheme.secondary)
                                    }
                                }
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
                        val countLabel = LocalizationHelper.toDisplayDigits(tenancies.size.toString(), bengaliNumerals)
                        Text("${stringResource(R.string.tenancy_history)} ($countLabel)", style = MaterialTheme.typography.titleMedium)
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
                                val datesRaw = stringResource(
                                    R.string.tenancy_dates_due,
                                    DateUtil.formatDisplayDate(tenancy.startDateIso, pattern = datePattern, isBengali = isBengali, bengaliNumerals = bengaliNumerals),
                                    tenancy.endDateIso?.let {
                                        DateUtil.formatDisplayDate(it, pattern = datePattern, isBengali = isBengali, bengaliNumerals = bengaliNumerals)
                                    } ?: stringResource(R.string.ongoing_label),
                                    tenancy.dueDay
                                )
                                Text(
                                    text = LocalizationHelper.toDisplayDigits(datesRaw, bengaliNumerals),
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
                        val rentTermsRaw = stringResource(
                            R.string.current_rent_terms,
                            MoneyFormatter.formatBdt(currentRent, bengaliNumerals = bengaliNumerals),
                            rentTerms.size
                        )
                        Text(
                            text = LocalizationHelper.toDisplayDigits(rentTermsRaw, bengaliNumerals),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (tenancy.status == TenancyStatus.ACTIVE) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { editTenancyTarget = tenancy },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.edit_tenancy), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { reviseTenancy = tenancy },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.revise_rent), maxLines = 1)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { endTenancyTarget = tenancy },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.end_tenancy))
                            }
                        }
                    }
                }

                item {
                    val countLabel = LocalizationHelper.toDisplayDigits(tenantCharges.size.toString(), bengaliNumerals)
                    Text("${stringResource(R.string.charges_statement)} ($countLabel)", style = MaterialTheme.typography.titleMedium)
                }

                items(tenantCharges, key = { it.id }) { ch ->
                    val linkedAdvApps = tenantAdvanceApps.filter { it.entry.sourceId == ch.id }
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
                                        DateUtil.formatDisplayDate(ch.dueDateIso, pattern = datePattern, isBengali = isBengali, bengaliNumerals = bengaliNumerals),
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
                                Text("${stringResource(R.string.apply_advance)} (${MoneyFormatter.formatBdt(applyAmt, bengaliNumerals = bengaliNumerals)})")
                            }
                        }
                        linkedAdvApps.forEach { advEntry ->
                            val amt = advEntry.lines.sumOf { it.debitPoisha }
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = { reverseAdvanceTarget = advEntry },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("${stringResource(R.string.reverse_advance_action)} (${MoneyFormatter.formatBdt(amt, bengaliNumerals = bengaliNumerals)})")
                            }
                        }
                    }
                }

                if (tenantPayments.isNotEmpty()) {
                    item {
                        val countLabel = LocalizationHelper.toDisplayDigits(tenantPayments.size.toString(), bengaliNumerals)
                        Text(
                            text = "${stringResource(R.string.payment_history)} ($countLabel)",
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
                                    val localizedStatus = if (pay.status == "REVERSED") {
                                        stringResource(R.string.status_reversed)
                                    } else {
                                        stringResource(R.string.status_posted)
                                    }
                                    Text("${pay.receiptNumber} • ${LocalizationHelper.paymentMethodLabel(pay.paymentMethodCode, isBengali)}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${DateUtil.formatDisplayDate(pay.transactionDateIso, pattern = datePattern, isBengali = isBengali, bengaliNumerals = bengaliNumerals)} • $localizedStatus",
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

    previewPhotoUri?.let { uri ->
        if (tenant != null) {
            AttachmentPreviewDialog(
                title = tenant.fullName,
                uriString = uri,
                onDismiss = { previewPhotoUri = null }
            )
        }
    }

    if (showEditTenant && tenant != null) {
        TenantFormDialog(
            initial = tenant,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showEditTenant = false },
            onSave = { name, mobile, addr, photo, idType, idNum, emName, emPhone, notes, onResult ->
                viewModel.saveTenant(tenant.id, name, mobile, addr, photo, idType, idNum, emName, emPhone, notes) { ok, err ->
                    if (ok) showEditTenant = false
                    onResult(ok, err)
                }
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

    editTenancyTarget?.let { target ->
        var endDate by remember { mutableStateOf(target.endDateIso ?: "") }
        var dueDay by remember { mutableStateOf(target.dueDay.toString()) }
        var agreementNo by remember { mutableStateOf(target.agreementNumber ?: "") }
        var notes by remember { mutableStateOf(target.agreementNotes) }
        var inlineError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editTenancyTarget = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.edit_tenancy)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DatePickerField(
                        label = stringResource(R.string.end_date_optional_label),
                        valueIso = endDate,
                        onDateSelected = { endDate = it; inlineError = null },
                        isBengali = isBengali,
                        bengaliNumerals = bengaliNumerals,
                        allowBlank = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { dueDay = it },
                        label = { Text(stringResource(R.string.due_day_short)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    if (inlineError != null) {
                        Text(inlineError ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val dayInt = (MoneyFormatter.toAsciiDigits(dueDay.trim()).toIntOrNull() ?: target.dueDay).coerceIn(1, 28)
                    viewModel.updateTenancyDetails(target.id, endDate.ifBlank { null }, dayInt, agreementNo, notes) { ok, err ->
                        if (ok) editTenancyTarget = null else inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                    }
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editTenancyTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    reverseAdvanceTarget?.let { advEntry ->
        var reason by remember { mutableStateOf("") }
        var inlineError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { reverseAdvanceTarget = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.reverse_advance_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.reverse_advance_msg), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; inlineError = null },
                        label = { Text(stringResource(R.string.reversal_reason_label)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (inlineError != null) {
                        Text(inlineError ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reverseAdvanceApplication(advEntry.entry.id, reason.ifBlank { "Correction" }) { ok, err ->
                            if (ok) reverseAdvanceTarget = null else inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.reverse_advance_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseAdvanceTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    reviseTenancy?.let { target ->
        var newRent by remember { mutableStateOf("") }
        var effectiveDate by remember { mutableStateOf(DateUtil.todayIso()) }
        val defaultReason = stringResource(R.string.annual_rent_adjustment)
        var reason by remember { mutableStateOf(defaultReason) }
        var inlineError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { reviseTenancy = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.create_rent_term_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.create_rent_term_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newRent,
                        onValueChange = { newRent = it; inlineError = null },
                        label = { Text(stringResource(R.string.new_monthly_rent_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DatePickerField(
                        label = stringResource(R.string.effective_date_label),
                        valueIso = effectiveDate,
                        onDateSelected = { effectiveDate = it; inlineError = null },
                        isBengali = isBengali,
                        bengaliNumerals = bengaliNumerals,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(stringResource(R.string.reason_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (inlineError != null) {
                        Text(inlineError ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addRentRevision(target.id, newRent, effectiveDate, reason) { ok, err ->
                            if (ok) reviseTenancy = null else inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                        }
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
        var inlineError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { endTenancyTarget = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.end_terminate_tenancy_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val heldDepositPoisha = summary?.securityDepositHeldPoisha ?: 0L
                    if (heldDepositPoisha > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(
                                        R.string.end_tenancy_unsettled_deposit_warning,
                                        MoneyFormatter.formatBdt(heldDepositPoisha, bengaliNumerals = bengaliNumerals)
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    val outstandingPoisha = summary?.outstandingPoisha ?: 0L
                    if (outstandingPoisha > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(
                                        R.string.end_tenancy_unsettled_due_warning,
                                        MoneyFormatter.formatBdt(outstandingPoisha, bengaliNumerals = bengaliNumerals)
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    DatePickerField(
                        label = stringResource(R.string.end_date_label),
                        valueIso = endDate,
                        onDateSelected = { endDate = it; inlineError = null },
                        isBengali = isBengali,
                        bengaliNumerals = bengaliNumerals,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(stringResource(R.string.reason_settlement_notes)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (inlineError != null) {
                        Text(inlineError ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.endTenancy(target.id, endDate, terminate = true, reason = reason) { ok, err ->
                            if (ok) endTenancyTarget = null else inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                        }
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
                        viewModel.endTenancy(target.id, endDate, terminate = false, reason = reason) { ok, err ->
                            if (ok) endTenancyTarget = null else inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                        }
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
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showAssignUnitDialog = false },
            onAssign = { unitId, startIso, rentText, depositText, dueDay, agreementNo, notes, onResult ->
                viewModel.assignTenantToUnit(
                    unitId = unitId,
                    tenantId = tenantId,
                    startDateIso = startIso,
                    rentText = rentText,
                    depositText = depositText,
                    dueDay = dueDay,
                    agreementNo = agreementNo,
                    notes = notes
                ) { ok, err ->
                    if (ok) showAssignUnitDialog = false
                    onResult(ok, err)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignVacantUnitDialog(
    vacantUnits: List<UnitItem>,
    propsById: Map<String, Property>,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onAssign: (
        unitId: String,
        startIso: String,
        rentText: String,
        depositText: String,
        dueDay: Int,
        agreementNo: String?,
        notes: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    var selectedUnit by remember { mutableStateOf(vacantUnits.firstOrNull()) }
    var unitMenuOpen by remember { mutableStateOf(false) }
    var startDateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var rentText by remember { mutableStateOf(selectedUnit?.let { MoneyFormatter.formatAmountOnly(it.defaultRentPoisha) } ?: "") }
    var depositText by remember { mutableStateOf(selectedUnit?.let { MoneyFormatter.formatAmountOnly(it.defaultRentPoisha * 2L) } ?: "") }
    var dueDayText by remember { mutableStateOf("5") }
    var agreementNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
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
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = unitMenuOpen, onDismissRequest = { unitMenuOpen = false }) {
                            vacantUnits.forEach { u ->
                                val pName = propsById[u.propertyId]?.name ?: propFallback
                                DropdownMenuItem(
                                    text = {
                                        Text("$pName • ${stringResource(R.string.unit_display, u.unitNumber)} (${MoneyFormatter.formatBdt(u.defaultRentPoisha, bengaliNumerals = bengaliNumerals)})")
                                    },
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
                        onValueChange = { rentText = it; inlineError = null },
                        label = { Text(stringResource(R.string.monthly_rent_required)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it; inlineError = null },
                        label = { Text(stringResource(R.string.required_deposit_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerField(
                            label = stringResource(R.string.start_short_label),
                            valueIso = startDateIso,
                            onDateSelected = { startDateIso = it; inlineError = null },
                            isBengali = isBengali,
                            bengaliNumerals = bengaliNumerals,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = dueDayText,
                            onValueChange = { dueDayText = it },
                            label = { Text(stringResource(R.string.due_day_short)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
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
                    if (inlineError != null) {
                        Text(inlineError ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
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
                            ) { ok, err ->
                                if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                            }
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
