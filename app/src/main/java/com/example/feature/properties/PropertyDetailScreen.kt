package com.example.feature.properties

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.domain.model.Tenant
import com.example.domain.model.UnitItem
import com.example.domain.model.UnitStatus

@Composable
fun PropertyDetailScreen(
    propertyId: String,
    viewModel: PropertiesViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    onOpenTenant: (String) -> Unit,
    onOpenReports: () -> Unit,
    onOpenExpenses: (String) -> Unit,
    onOpenBilling: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isBengali = LocalizationHelper.isCurrentLocaleBengali()
    val summary = state.summaries.firstOrNull { it.property.id == propertyId }
    val property = summary?.property ?: state.archivedProperties.firstOrNull { it.id == propertyId }
    val units = state.allUnits.filter { it.propertyId == propertyId && it.status != UnitStatus.ARCHIVED }
    val tenanciesByUnit = state.activeTenancies.associateBy { it.unitId }
    val tenantsById = state.tenants.associateBy { it.id }

    var showEditProperty by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var previewPhotoUri by remember { mutableStateOf<String?>(null) }
    var editingUnit by remember { mutableStateOf<UnitItem?>(null) }
    var archiveUnitTarget by remember { mutableStateOf<UnitItem?>(null) }
    var showAddUnit by remember { mutableStateOf(false) }
    var assignUnit by remember { mutableStateOf<UnitItem?>(null) }

    Scaffold(
        containerColor = ledgerScaffoldContainerColor(),
        snackbarHost = {
            if (state.errorMessage != null || state.statusMessage != null) {
                val isBnMsg = LocalizationHelper.isCurrentLocaleBengali()
                Snackbar(
                    action = { TextButton(onClick = viewModel::clearError) { Text(stringResource(R.string.ok_label)) } },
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
                title = property?.name ?: stringResource(R.string.property_fallback),
                subtitle = property?.address,
                onBack = onBack
            )
        }
    ) { padding ->
        if (property == null) {
            EmptyStateView(
                icon = Icons.Filled.MeetingRoom,
                title = stringResource(R.string.property_not_found),
                description = stringResource(R.string.no_properties_desc),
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!property.imageUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = Uri.parse(property.imageUri),
                                        contentDescription = stringResource(R.string.view_photo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable { previewPhotoUri = property.imageUri }
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        LocalizationHelper.propertyTypeLabel(property.propertyType),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (property.description.isNotBlank()) {
                                        Text(
                                            property.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!property.imageUri.isNullOrBlank()) {
                                        Text(
                                            text = stringResource(R.string.view_photo),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.clickable { previewPhotoUri = property.imageUri }
                                        )
                                    }
                                }
                            }
                            Row {
                                IconButton(onClick = { showEditProperty = true }, modifier = Modifier.testTag("edit_property_button")) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_property))
                                }
                                IconButton(onClick = { showArchiveConfirm = true }, modifier = Modifier.testTag("archive_property_button")) {
                                    Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.archive_property))
                                }
                            }
                        }
                        if (summary != null) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(stringResource(R.string.collected_short), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MoneyText(MoneyFormatter.formatBdt(summary.collectedPoisha, bengaliNumerals = bengaliNumerals), color = MaterialTheme.colorScheme.tertiary)
                                }
                                Column {
                                    Text(stringResource(R.string.expense_short), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MoneyText(MoneyFormatter.formatBdt(summary.expensesPoisha, bengaliNumerals = bengaliNumerals), color = MaterialTheme.colorScheme.error)
                                }
                                Column {
                                    Text(stringResource(R.string.net_operating_income), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MoneyText(MoneyFormatter.formatBdt(summary.netIncomePoisha, bengaliNumerals = bengaliNumerals))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onOpenExpenses(property.id) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f).testTag("property_detail_expense_button")
                            ) {
                                Icon(Icons.Filled.RequestQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.add_expense), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenBilling,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f).testTag("property_detail_billing_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.billing_short), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenReports, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.view_property_reports))
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val unitCountLabel = LocalizationHelper.toDisplayDigits(units.size.toString(), bengaliNumerals)
                        Text("${stringResource(R.string.units_section)} ($unitCountLabel)", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(
                            onClick = { showAddUnit = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("add_unit_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.add_unit))
                        }
                    }
                }

                if (units.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.MeetingRoom,
                            title = stringResource(R.string.no_units_yet),
                            description = stringResource(R.string.no_units_desc),
                            actionLabel = stringResource(R.string.add_unit),
                            onAction = { showAddUnit = true }
                        )
                    }
                } else {
                    items(units, key = { it.id }) { unit ->
                        val activeTenancy = tenanciesByUnit[unit.id]
                        val tenant = activeTenancy?.let { tenantsById[it.tenantId] }
                        UnitItemCard(
                            unit = unit,
                            tenant = tenant,
                            bengaliNumerals = bengaliNumerals,
                            onEdit = { editingUnit = unit },
                            onArchive = { archiveUnitTarget = unit },
                            onAssignTenant = { assignUnit = unit },
                            onToggleMaintenance = {
                                val next = if (unit.status == UnitStatus.MAINTENANCE) UnitStatus.VACANT else UnitStatus.MAINTENANCE
                                viewModel.updateUnitStatus(unit.id, next)
                            },
                            onOpenTenant = { tenant?.let { onOpenTenant(it.id) } }
                        )
                    }
                }
            }
        }
    }

    previewPhotoUri?.let { uri ->
        AttachmentPreviewDialog(
            title = property?.name ?: stringResource(R.string.view_photo),
            uriString = uri,
            onDismiss = { previewPhotoUri = null }
        )
    }

    if (showEditProperty && property != null) {
        PropertyFormDialog(
            initial = property,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showEditProperty = false },
            onSave = { name, addr, type, desc, img, onResult ->
                viewModel.saveProperty(property.id, name, addr, type, desc, img) { ok, err ->
                    if (ok) showEditProperty = false
                    onResult(ok, err)
                }
            }
        )
    }

    if (showArchiveConfirm && property != null) {
        ConfirmationDialog(
            title = if (property.isArchived) stringResource(R.string.restore_property_title) else stringResource(R.string.archive_property_title),
            message = stringResource(R.string.archive_property_msg),
            confirmLabel = if (property.isArchived) stringResource(R.string.restore_action) else stringResource(R.string.archive_action),
            onConfirm = {
                val shouldArchive = !property.isArchived
                viewModel.archiveProperty(property.id, shouldArchive) { ok, _ ->
                    if (ok && shouldArchive) {
                        onBack()
                    }
                }
                showArchiveConfirm = false
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }

    archiveUnitTarget?.let { target ->
        ConfirmationDialog(
            title = stringResource(R.string.archive_unit_title),
            message = stringResource(R.string.archive_unit_msg),
            confirmLabel = stringResource(R.string.archive_action),
            isDestructive = true,
            onConfirm = {
                viewModel.archiveUnit(target.id)
                archiveUnitTarget = null
            },
            onDismiss = { archiveUnitTarget = null }
        )
    }

    if (showAddUnit || editingUnit != null) {
        UnitFormDialog(
            initial = editingUnit,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = {
                showAddUnit = false
                editingUnit = null
            },
            onSave = { unitNum, floor, area, beds, baths, rentText, notes, onResult ->
                viewModel.saveUnit(
                    id = editingUnit?.id,
                    propertyId = propertyId,
                    unitNumber = unitNum,
                    floorNumber = floor,
                    areaSqFt = area,
                    bedrooms = beds,
                    bathrooms = baths,
                    rentText = rentText,
                    status = editingUnit?.status ?: UnitStatus.VACANT,
                    notes = notes
                ) { ok, err ->
                    if (ok) {
                        showAddUnit = false
                        editingUnit = null
                    }
                    onResult(ok, err)
                }
            }
        )
    }

    assignUnit?.let { targetUnit ->
        CreateTenancyDialog(
            unit = targetUnit,
            tenants = state.tenants.filter { !it.isArchived },
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { assignUnit = null },
            onCreate = { tenantId, startIso, endIso, rentText, depositText, dueDay, agreementNo, notes, onResult ->
                viewModel.createTenancy(
                    unitId = targetUnit.id,
                    tenantId = tenantId,
                    startDateIso = startIso,
                    endDateIso = endIso,
                    rentText = rentText,
                    depositText = depositText,
                    dueDay = dueDay,
                    agreementNumber = agreementNo,
                    notes = notes
                ) { ok, err ->
                    if (ok) assignUnit = null
                    onResult(ok, err)
                }
            }
        )
    }
}

@Composable
private fun UnitItemCard(
    unit: UnitItem,
    tenant: Tenant?,
    bengaliNumerals: Boolean,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onAssignTenant: () -> Unit,
    onToggleMaintenance: () -> Unit,
    onOpenTenant: () -> Unit
) {
    LedgerCard(modifier = Modifier.testTag("unit_card_${unit.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.unit_display, unit.unitNumber), style = MaterialTheme.typography.titleMedium)
                val details = listOfNotNull(
                    unit.floorNumber.takeIf { it.isNotBlank() }?.let { stringResource(R.string.floor_prefix, it) },
                    unit.areaSqFt.takeIf { it > 0 }?.let { stringResource(R.string.area_sqft_suffix, it) },
                    stringResource(R.string.unit_bed_bath, unit.bedrooms, unit.bathrooms)
                ).joinToString(" • ")
                Text(
                    text = LocalizationHelper.toDisplayDigits(details, bengaliNumerals),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val (bg, fg) = when (unit.status) {
                UnitStatus.OCCUPIED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                UnitStatus.VACANT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                UnitStatus.MAINTENANCE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                UnitStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceContainer to MaterialTheme.colorScheme.onSurfaceVariant
            }
            StatusTag(text = LocalizationHelper.unitStatusLabel(unit.status), containerColor = bg, contentColor = fg)
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.base_rent), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(MoneyFormatter.formatBdt(unit.defaultRentPoisha, bengaliNumerals = bengaliNumerals))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_unit_${unit.id}")) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_unit))
                }
                if (unit.status != UnitStatus.OCCUPIED) {
                    IconButton(onClick = onArchive, modifier = Modifier.testTag("archive_unit_${unit.id}")) {
                        Icon(
                            Icons.Filled.Archive,
                            contentDescription = stringResource(R.string.archive_unit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                when (unit.status) {
                    UnitStatus.OCCUPIED -> {
                        if (tenant != null) {
                            OutlinedButton(
                                onClick = onOpenTenant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.widthIn(max = 140.dp)
                            ) {
                                Text(
                                    text = tenant.fullName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    UnitStatus.VACANT -> {
                        OutlinedButton(onClick = onToggleMaintenance, shape = MaterialTheme.shapes.small) {
                            Text(stringResource(R.string.maintenance_short), maxLines = 1)
                        }
                        Button(
                            onClick = onAssignTenant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("assign_tenant_${unit.id}")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.assign_short), maxLines = 1)
                        }
                    }
                    UnitStatus.MAINTENANCE -> {
                        Button(onClick = onToggleMaintenance, shape = MaterialTheme.shapes.small) {
                            Text(stringResource(R.string.mark_vacant), maxLines = 1)
                        }
                    }
                    UnitStatus.ARCHIVED -> Unit
                }
            }
        }
    }
}

@Composable
private fun UnitFormDialog(
    initial: UnitItem?,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        unitNumber: String,
        floor: String,
        areaSqFt: Int,
        beds: Int,
        baths: Int,
        rentText: String,
        notes: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    var unitNumber by remember { mutableStateOf(initial?.unitNumber ?: "") }
    var floor by remember { mutableStateOf(initial?.floorNumber ?: "") }
    var area by remember { mutableStateOf(initial?.areaSqFt?.takeIf { it > 0 }?.toString() ?: "") }
    var beds by remember { mutableStateOf(initial?.bedrooms?.toString() ?: "2") }
    var baths by remember { mutableStateOf(initial?.bathrooms?.toString() ?: "2") }
    var rentText by remember { mutableStateOf(initial?.let { MoneyFormatter.formatAmountOnly(it.defaultRentPoisha) } ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(if (initial == null) stringResource(R.string.add_unit) else stringResource(R.string.edit_unit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = unitNumber,
                    onValueChange = { unitNumber = it; inlineError = null },
                    label = { Text(stringResource(R.string.unit_number_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("unit_number_input")
                )
                OutlinedTextField(
                    value = rentText,
                    onValueChange = { rentText = it; inlineError = null },
                    label = { Text(stringResource(R.string.default_rent_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("unit_rent_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = floor,
                        onValueChange = { floor = it },
                        label = { Text(stringResource(R.string.floor_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = area,
                        onValueChange = { area = it },
                        label = { Text(stringResource(R.string.area_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = beds,
                        onValueChange = { beds = it },
                        label = { Text(stringResource(R.string.beds_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = baths,
                        onValueChange = { baths = it },
                        label = { Text(stringResource(R.string.baths_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.notes_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (inlineError != null) {
                    Text(
                        text = inlineError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        unitNumber,
                        floor,
                        MoneyFormatter.toAsciiDigits(area.trim()).toIntOrNull() ?: 0,
                        MoneyFormatter.toAsciiDigits(beds.trim()).toIntOrNull() ?: 0,
                        MoneyFormatter.toAsciiDigits(baths.trim()).toIntOrNull() ?: 0,
                        rentText,
                        notes
                    ) { ok, err ->
                        if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                    }
                },
                enabled = unitNumber.isNotBlank() && rentText.isNotBlank(),
                modifier = Modifier.testTag("save_unit_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTenancyDialog(
    unit: UnitItem,
    tenants: List<Tenant>,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        tenantId: String,
        startDateIso: String,
        endDateIso: String?,
        rentText: String,
        depositText: String,
        dueDay: Int,
        agreementNo: String?,
        notes: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    var selectedTenant by remember { mutableStateOf(tenants.firstOrNull()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var startDateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var endDateIso by remember { mutableStateOf("") }
    var rentText by remember { mutableStateOf(MoneyFormatter.formatAmountOnly(unit.defaultRentPoisha)) }
    var depositText by remember { mutableStateOf(MoneyFormatter.formatAmountOnly(unit.defaultRentPoisha * 2L)) }
    var dueDayText by remember { mutableStateOf("5") }
    var agreementNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(stringResource(R.string.assign_tenant_unit_title, unit.unitNumber)) },
        text = {
            if (tenants.isEmpty()) {
                Text(stringResource(R.string.add_tenant_first_msg))
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedTenant?.fullName ?: stringResource(R.string.select_tenant),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.tenant_required)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            tenants.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.fullName} (${t.mobileNumber})") },
                                    onClick = {
                                        selectedTenant = t
                                        dropdownExpanded = false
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
                    DatePickerField(
                        label = stringResource(R.string.end_date_optional_label),
                        valueIso = endDateIso,
                        onDateSelected = { endDateIso = it; inlineError = null },
                        isBengali = isBengali,
                        bengaliNumerals = bengaliNumerals,
                        allowBlank = true,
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
                        Text(
                            text = inlineError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (tenants.isNotEmpty()) {
                Button(
                    onClick = {
                        selectedTenant?.let { tenant ->
                            onCreate(
                                tenant.id,
                                startDateIso,
                                endDateIso.ifBlank { null },
                                rentText,
                                depositText,
                                (MoneyFormatter.toAsciiDigits(dueDayText.trim()).toIntOrNull() ?: 5).coerceIn(1, 28),
                                agreementNo.ifBlank { null },
                                notes
                            ) { ok, err ->
                                if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                            }
                        }
                    },
                    enabled = selectedTenant != null && DateUtil.isValidIsoDate(startDateIso),
                    modifier = Modifier.testTag("confirm_create_tenancy")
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
