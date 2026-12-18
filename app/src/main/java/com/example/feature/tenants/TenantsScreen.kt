package com.example.feature.tenants

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary

@Composable
fun TenantsScreen(
    viewModel: TenantsViewModel,
    bengaliNumerals: Boolean,
    onOpenTenantDetail: (String) -> Unit,
    onCollectForTenant: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddTenant by remember { mutableStateOf(false) }

    if (state.isLoading) {
        LoadingStateView(modifier = modifier.fillMaxSize())
        return
    }

    val unitsById = state.units.associateBy { it.id }
    val propsById = state.properties.associateBy { it.id }

    val filtered = state.summaries.filter { s ->
        val matchesQuery = state.searchQuery.isBlank() ||
            s.tenant.fullName.contains(state.searchQuery, ignoreCase = true) ||
            s.tenant.mobileNumber.contains(state.searchQuery, ignoreCase = true)
        val matchesFilter = when (state.selectedFilter) {
            TenantFilter.ALL -> true
            TenantFilter.DUE -> s.outstandingPoisha > 0L
            TenantFilter.ADVANCE -> s.advanceBalancePoisha > 0L
            TenantFilter.PAID -> s.outstandingPoisha == 0L
        }
        matchesQuery && matchesFilter
    }

    val totalDue = state.summaries.sumOf { it.outstandingPoisha }
    val totalAdvance = state.summaries.sumOf { it.advanceBalancePoisha }

    Column(modifier = modifier.fillMaxSize()) {
        if (state.errorMessage != null || state.statusMessage != null) {
            Snackbar(
                action = { TextButton(onClick = viewModel::clearMessages) { Text(stringResource(R.string.ok_label)) } },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(state.errorMessage ?: state.statusMessage ?: "")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("tenants_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.tenants_tenancies),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = stringResource(R.string.active_tenancies_subtitle, state.summaries.count { it.activeTenancy != null }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddTenant = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("add_tenant_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.add))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LedgerCard(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.total_outstanding_due), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(totalDue, bengaliNumerals = bengaliNumerals),
                            style = MonoTextStyles.Large,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    LedgerCard(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.tenant_advance_liability), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(totalAdvance, bengaliNumerals = bengaliNumerals),
                            style = MonoTextStyles.Large,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearch,
                    placeholder = { Text(stringResource(R.string.search_tenant_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        TenantFilter.ALL to "${stringResource(R.string.filter_all)} (${state.summaries.size})",
                        TenantFilter.DUE to "${stringResource(R.string.filter_due)} (${state.summaries.count { it.outstandingPoisha > 0L }})",
                        TenantFilter.ADVANCE to "${stringResource(R.string.filter_advance)} (${state.summaries.count { it.advanceBalancePoisha > 0L }})",
                        TenantFilter.PAID to "${stringResource(R.string.filter_paid)} (${state.summaries.count { it.outstandingPoisha == 0L }})"
                    )
                    chips.forEach { (filter, label) ->
                        FilterChip(
                            selected = state.selectedFilter == filter,
                            onClick = { viewModel.setFilter(filter) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Group,
                        title = stringResource(R.string.no_tenants_found),
                        description = stringResource(R.string.no_tenants_found_desc),
                        actionLabel = stringResource(R.string.add_tenant),
                        onAction = { showAddTenant = true }
                    )
                }
            } else {
                items(filtered, key = { it.tenant.id }) { summary ->
                    val unit = summary.activeTenancy?.let { unitsById[it.unitId] }
                    val prop = unit?.let { propsById[it.propertyId] }
                    TenantSummaryCard(
                        summary = summary,
                        unitLabel = if (unit != null && prop != null) {
                            "${prop.name} • ${stringResource(R.string.unit_display, unit.unitNumber)}"
                        } else {
                            stringResource(R.string.no_active_unit)
                        },
                        bengaliNumerals = bengaliNumerals,
                        onOpenDetail = { onOpenTenantDetail(summary.tenant.id) },
                        onCollect = { onCollectForTenant(summary.tenant.id) }
                    )
                }
            }
        }
    }

    if (showAddTenant) {
        TenantFormDialog(
            initial = null,
            onDismiss = { showAddTenant = false },
            onSave = { name, mobile, addr, photo, idType, idNum, emName, emPhone, notes ->
                viewModel.saveTenant(null, name, mobile, addr, photo, idType, idNum, emName, emPhone, notes)
                showAddTenant = false
            }
        )
    }
}

@Composable
private fun TenantSummaryCard(
    summary: TenantFinancialSummary,
    unitLabel: String,
    bengaliNumerals: Boolean,
    onOpenDetail: () -> Unit,
    onCollect: () -> Unit
) {
    LedgerCard(
        onClick = onOpenDetail,
        modifier = Modifier.testTag("tenant_card_${summary.tenant.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.tenant.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$unitLabel • ${summary.tenant.mobileNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                summary.outstandingPoisha > 0L -> StatusTag(
                    text = stringResource(R.string.due_amount_label, MoneyFormatter.formatBdt(summary.outstandingPoisha, bengaliNumerals = bengaliNumerals)),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
                summary.advanceBalancePoisha > 0L -> StatusTag(
                    text = stringResource(R.string.adv_amount_label, MoneyFormatter.formatBdt(summary.advanceBalancePoisha, bengaliNumerals = bengaliNumerals)),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
                else -> StatusTag(
                    text = stringResource(R.string.settled_label),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.deposit_amount_label, MoneyFormatter.formatBdt(summary.securityDepositHeldPoisha, bengaliNumerals = bengaliNumerals)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.outstandingPoisha > 0L) {
                Button(
                    onClick = onCollect,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("collect_tenant_${summary.tenant.id}")
                ) {
                    Text(stringResource(R.string.collect))
                }
            } else {
                OutlinedButton(
                    onClick = onOpenDetail,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(stringResource(R.string.statement_label))
                }
            }
        }
    }
}

@Composable
fun TenantFormDialog(
    initial: Tenant?,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        mobile: String,
        address: String,
        photoUri: String?,
        identityType: String?,
        identityNumber: String?,
        emergencyName: String?,
        emergencyPhone: String?,
        notes: String
    ) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobileNumber ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var photoUri by remember { mutableStateOf(initial?.photoUri) }
    var idType by remember { mutableStateOf(initial?.identityType ?: "") }
    var idNum by remember { mutableStateOf(initial?.identityNumberMasked ?: "") }
    var emName by remember { mutableStateOf(initial?.emergencyContactName ?: "") }
    var emPhone by remember { mutableStateOf(initial?.emergencyContactPhone ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) photoUri = uri.toString() }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
        title = { Text(if (initial == null) stringResource(R.string.add_tenant) else stringResource(R.string.edit_tenant)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(stringResource(R.string.full_name_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text(stringResource(R.string.phone)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_mobile_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.permanent_address)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = idType,
                        onValueChange = { idType = it },
                        label = { Text(stringResource(R.string.id_type_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = idNum,
                        onValueChange = { idNum = it },
                        label = { Text(stringResource(R.string.id_ref_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emName,
                        onValueChange = { emName = it },
                        label = { Text(stringResource(R.string.emergency_name_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = emPhone,
                        onValueChange = { emPhone = it },
                        label = { Text(stringResource(R.string.emergency_phone_label)) },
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
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (photoUri == null) stringResource(R.string.optional_tenant_photo) else stringResource(R.string.photo_selected_change))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        fullName, mobile, address, photoUri,
                        idType.ifBlank { null }, idNum.ifBlank { null },
                        emName.ifBlank { null }, emPhone.ifBlank { null }, notes
                    )
                },
                enabled = fullName.isNotBlank() && mobile.isNotBlank(),
                modifier = Modifier.testTag("save_tenant_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
