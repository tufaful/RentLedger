package com.example.feature.tenants

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.storage.AttachmentStorage
import com.example.domain.model.Tenant
import com.example.domain.model.TenantFinancialSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TenantsScreen(
    viewModel: TenantsViewModel,
    bengaliNumerals: Boolean,
    onOpenTenantDetail: (String) -> Unit,
    onCollectForTenant: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAddTenant by remember { mutableStateOf(false) }

    if (state.isLoading) {
        LoadingStateView(modifier = modifier.fillMaxSize())
        return
    }

    val unitsById = state.units.associateBy { it.id }
    val propsById = state.properties.associateBy { it.id }

    val paidCount = state.summaries.count {
        it.outstandingPoisha == 0L && (it.activeTenancy != null || it.totalBilledPoisha > 0L)
    }
    val unassignedCount = state.summaries.count {
        it.activeTenancy == null && it.totalBilledPoisha == 0L
    }

    val filtered = state.summaries.filter { s ->
        val matchesQuery = state.searchQuery.isBlank() ||
            s.tenant.fullName.contains(state.searchQuery, ignoreCase = true) ||
            s.tenant.mobileNumber.contains(state.searchQuery, ignoreCase = true)
        val matchesFilter = when (state.selectedFilter) {
            TenantFilter.ALL -> true
            TenantFilter.DUE -> s.outstandingPoisha > 0L
            TenantFilter.ADVANCE -> s.advanceBalancePoisha > 0L
            TenantFilter.PAID -> s.outstandingPoisha == 0L && (s.activeTenancy != null || s.totalBilledPoisha > 0L)
            TenantFilter.UNASSIGNED -> s.activeTenancy == null && s.totalBilledPoisha == 0L
        }
        matchesQuery && matchesFilter
    }

    val totalDue = state.summaries.sumOf { it.outstandingPoisha }
    val totalAdvance = state.summaries.sumOf { it.advanceBalancePoisha }

    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    val noDialerMsg = stringResource(R.string.no_dialer_app_error)
    val noSmsMsg = stringResource(R.string.no_sms_app_error)

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("tenants_list"),
            contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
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
                            style = MaterialTheme.typography.titleLarge
                        )
                        val activeSub = stringResource(
                            R.string.active_tenancies_subtitle,
                            state.summaries.count { it.activeTenancy != null }
                        )
                        Text(
                            text = LocalizationHelper.toDisplayDigits(activeSub, bengaliNumerals),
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
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
                ) {
                    LedgerCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(AppSpacing.CompactCardPadding)
                    ) {
                        Text(stringResource(R.string.total_outstanding_due), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(totalDue, bengaliNumerals = bengaliNumerals),
                            style = MonoTextStyles.Large,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    LedgerCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(AppSpacing.CompactCardPadding)
                    ) {
                        Text(stringResource(R.string.tenant_advance_liability), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(totalAdvance, bengaliNumerals = bengaliNumerals),
                            style = MonoTextStyles.Large,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            if (state.summaries.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearch,
                        placeholder = { Text(stringResource(R.string.search_tenant_hint)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (state.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.setSearch("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tenant_search_input")
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fun fmtCount(n: Int) = LocalizationHelper.toDisplayDigits(n.toString(), bengaliNumerals)
                    val chips = listOf(
                        TenantFilter.ALL to "${stringResource(R.string.filter_all)} (${fmtCount(state.summaries.size)})",
                        TenantFilter.DUE to "${stringResource(R.string.filter_due)} (${fmtCount(state.summaries.count { it.outstandingPoisha > 0L })})",
                        TenantFilter.ADVANCE to "${stringResource(R.string.filter_advance)} (${fmtCount(state.summaries.count { it.advanceBalancePoisha > 0L })})",
                        TenantFilter.PAID to "${stringResource(R.string.filter_paid)} (${fmtCount(paidCount)})",
                        TenantFilter.UNASSIGNED to "${stringResource(R.string.filter_unassigned)} (${fmtCount(unassignedCount)})"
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
                    val hasActiveFilter = state.searchQuery.isNotBlank() || state.selectedFilter != TenantFilter.ALL
                    if (state.summaries.isNotEmpty() && hasActiveFilter) {
                        EmptyStateView(
                            icon = Icons.Filled.Search,
                            title = stringResource(R.string.no_matching_results),
                            description = stringResource(R.string.no_matching_tenants_desc),
                            actionLabel = stringResource(R.string.reset_filters),
                            onAction = {
                                viewModel.setSearch("")
                                viewModel.setFilter(TenantFilter.ALL)
                            }
                        )
                    } else {
                        EmptyStateView(
                            icon = Icons.Filled.Group,
                            title = stringResource(R.string.no_tenants_found),
                            description = stringResource(R.string.no_tenants_found_desc),
                            actionLabel = stringResource(R.string.add_tenant),
                            onAction = { showAddTenant = true }
                        )
                    }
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
                        onCollect = { onCollectForTenant(summary.tenant.id) },
                        onCall = {
                            val phone = summary.tenant.mobileNumber.trim()
                            if (phone.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                }.onFailure {
                                    Toast.makeText(context, noDialerMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onSms = {
                            val phone = summary.tenant.mobileNumber.trim()
                            if (phone.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")))
                                }.onFailure {
                                    Toast.makeText(context, noSmsMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }

            if (state.archivedTenants.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val archCount = LocalizationHelper.toDisplayDigits(
                            state.archivedTenants.size.toString(),
                            bengaliNumerals
                        )
                        Text(
                            text = "${stringResource(R.string.show_archived_tenants)} ($archCount)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { viewModel.toggleShowArchived(!state.showArchived) }) {
                            Text(if (state.showArchived) stringResource(R.string.hide) else stringResource(R.string.show))
                        }
                    }
                }
                if (state.showArchived) {
                    items(state.archivedTenants, key = { it.id }) { archTenant ->
                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(archTenant.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        archTenant.mobileNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { viewModel.archiveTenant(archTenant.id, false) }) {
                                    Text(stringResource(R.string.restore))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.errorMessage != null || state.statusMessage != null) {
            Snackbar(
                action = { TextButton(onClick = viewModel::clearMessages) { Text(stringResource(R.string.ok_label)) } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 12.dp)
            ) {
                val displayMsg = state.errorMessage?.let {
                    com.example.core.common.ErrorMessageFormatter.format(it, isBn, bengaliNumerals)
                } ?: state.statusMessage ?: ""
                Text(displayMsg)
            }
        }
    }

    if (showAddTenant) {
        TenantFormDialog(
            initial = null,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showAddTenant = false },
            onSave = { name, mobile, addr, photo, idType, idNum, emName, emPhone, notes, onResult ->
                viewModel.saveTenant(null, name, mobile, addr, photo, idType, idNum, emName, emPhone, notes) { ok, err ->
                    if (ok) showAddTenant = false
                    onResult(ok, err)
                }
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
    onCollect: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit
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
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!summary.tenant.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(summary.tenant.photoUri),
                        contentDescription = summary.tenant.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                }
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
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when {
                    summary.outstandingPoisha > 0L -> {
                        StatusTag(
                            text = stringResource(R.string.due_amount_label, MoneyFormatter.formatBdt(summary.outstandingPoisha, bengaliNumerals = bengaliNumerals)),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                        if (summary.advanceBalancePoisha > 0L) {
                            StatusTag(
                                text = stringResource(R.string.adv_amount_label, MoneyFormatter.formatBdt(summary.advanceBalancePoisha, bengaliNumerals = bengaliNumerals)),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    summary.advanceBalancePoisha > 0L -> StatusTag(
                        text = stringResource(R.string.adv_amount_label, MoneyFormatter.formatBdt(summary.advanceBalancePoisha, bengaliNumerals = bengaliNumerals)),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    summary.activeTenancy == null && summary.totalBilledPoisha == 0L -> StatusTag(
                        text = stringResource(R.string.filter_unassigned),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> StatusTag(
                        text = stringResource(R.string.settled_label),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (summary.tenant.mobileNumber.isNotBlank()) {
                    IconButton(onClick = onCall) {
                        Icon(
                            Icons.Filled.Call,
                            contentDescription = stringResource(R.string.call_tenant),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onSms) {
                        Icon(
                            Icons.Filled.Sms,
                            contentDescription = stringResource(R.string.sms_tenant),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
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
    bengaliNumerals: Boolean = LocalizationHelper.isCurrentLocaleBengali(),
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
        notes: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoSaveFailedMsg = stringResource(R.string.photo_save_failed)
    val isBn = LocalizationHelper.isCurrentLocaleBengali()

    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobileNumber ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var photoUri by remember { mutableStateOf(initial?.photoUri) }
    var idType by remember { mutableStateOf(initial?.identityType ?: "") }
    var idNum by remember { mutableStateOf(initial?.identityNumberMasked ?: "") }
    var emName by remember { mutableStateOf(initial?.emergencyContactName ?: "") }
    var emPhone by remember { mutableStateOf(initial?.emergencyContactPhone ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var inlineError by remember { mutableStateOf<String?>(null) }
    val hasInitialOptional = !initial?.address.isNullOrBlank() ||
        !initial?.identityType.isNullOrBlank() ||
        !initial?.identityNumberMasked.isNullOrBlank() ||
        !initial?.emergencyContactName.isNullOrBlank() ||
        !initial?.emergencyContactPhone.isNullOrBlank() ||
        !initial?.notes.isNullOrBlank() ||
        !initial?.photoUri.isNullOrBlank()
    var showOptionalDetails by remember { mutableStateOf(hasInitialOptional) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = withContext(Dispatchers.IO) {
                    AttachmentStorage.persistImageUri(
                        context = context,
                        sourceUri = uri,
                        bucket = AttachmentStorage.Bucket.ATTACHMENTS
                    )
                }
                if (persisted != null) {
                    photoUri = persisted
                    inlineError = null
                } else {
                    inlineError = photoSaveFailedMsg
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(if (initial == null) stringResource(R.string.add_tenant) else stringResource(R.string.edit_tenant)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; inlineError = null },
                    label = { Text(stringResource(R.string.full_name_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it; inlineError = null },
                    label = { Text(stringResource(R.string.phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_mobile_input")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TextButton(
                    onClick = { showOptionalDetails = !showOptionalDetails },
                    modifier = Modifier.fillMaxWidth().testTag("tenant_optional_toggle")
                ) {
                    Text(
                        text = stringResource(R.string.optional_details_section),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showOptionalDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
                AnimatedVisibility(visible = showOptionalDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                }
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
                        fullName, mobile, address, photoUri,
                        idType.ifBlank { null }, idNum.ifBlank { null },
                        emName.ifBlank { null }, emPhone.ifBlank { null }, notes
                    ) { ok, err ->
                        if (!ok) {
                            inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBn, bengaliNumerals)
                        }
                    }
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
