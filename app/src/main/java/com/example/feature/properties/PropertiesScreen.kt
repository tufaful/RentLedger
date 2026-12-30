package com.example.feature.properties

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.model.Property
import com.example.domain.model.PropertyFinancialSummary
import com.example.domain.model.UnitStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PropertiesScreen(
    viewModel: PropertiesViewModel,
    bengaliNumerals: Boolean,
    onOpenPropertyDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    if (state.isLoading) {
        LoadingStateView(modifier = modifier.fillMaxSize())
        return
    }

    val activeUnits = state.allUnits.filter { it.status != UnitStatus.ARCHIVED }
    val occupiedCount = activeUnits.count { it.status == UnitStatus.OCCUPIED }
    val vacantCount = activeUnits.count { it.status == UnitStatus.VACANT }
    val maintCount = activeUnits.count { it.status == UnitStatus.MAINTENANCE }

    val filteredSummaries = remember(state.summaries, state.searchQuery) {
        val q = state.searchQuery.trim()
        if (q.isBlank()) state.summaries
        else state.summaries.filter {
            it.property.name.contains(q, ignoreCase = true) ||
                it.property.address.contains(q, ignoreCase = true)
        }
    }

    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                            text = stringResource(R.string.properties_units),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val countSub = stringResource(
                            R.string.active_properties_units,
                            state.summaries.size,
                            activeUnits.size
                        )
                        Text(
                            text = LocalizationHelper.toDisplayDigits(countSub, bengaliNumerals),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddDialog = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("add_property_button")
                    ) {
                        Icon(Icons.Filled.AddHome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.add))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusMetricTile(
                        stringResource(R.string.occupied),
                        LocalizationHelper.toDisplayDigits(occupiedCount.toString(), bengaliNumerals),
                        MaterialTheme.colorScheme.tertiary,
                        Modifier.weight(1f)
                    )
                    StatusMetricTile(
                        stringResource(R.string.vacant),
                        LocalizationHelper.toDisplayDigits(vacantCount.toString(), bengaliNumerals),
                        MaterialTheme.colorScheme.primary,
                        Modifier.weight(1f)
                    )
                    StatusMetricTile(
                        stringResource(R.string.maintenance),
                        LocalizationHelper.toDisplayDigits(maintCount.toString(), bengaliNumerals),
                        MaterialTheme.colorScheme.error,
                        Modifier.weight(1f)
                    )
                }
            }

            if (state.summaries.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text(stringResource(R.string.search_properties_hint)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (state.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("property_search_input")
                    )
                }
            }

            if (filteredSummaries.isEmpty()) {
                item {
                    if (state.summaries.isNotEmpty() && state.searchQuery.isNotBlank()) {
                        EmptyStateView(
                            icon = Icons.Filled.Search,
                            title = stringResource(R.string.no_matching_results),
                            description = stringResource(R.string.no_matching_properties_desc),
                            actionLabel = stringResource(R.string.clear_search),
                            onAction = { viewModel.setSearchQuery("") }
                        )
                    } else {
                        EmptyStateView(
                            icon = Icons.Filled.Domain,
                            title = stringResource(R.string.no_properties_added),
                            description = stringResource(R.string.no_properties_desc),
                            actionLabel = stringResource(R.string.add_property),
                            onAction = { showAddDialog = true }
                        )
                    }
                }
            } else {
                items(filteredSummaries, key = { it.property.id }) { item ->
                    PropertySummaryCard(
                        summary = item,
                        bengaliNumerals = bengaliNumerals,
                        onClick = { onOpenPropertyDetail(item.property.id) }
                    )
                }
            }

            if (state.archivedProperties.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val archCount = LocalizationHelper.toDisplayDigits(
                            state.archivedProperties.size.toString(),
                            bengaliNumerals
                        )
                        Text(
                            text = "${stringResource(R.string.archived)} ($archCount)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { viewModel.toggleShowArchived(!state.showArchived) }) {
                            Text(if (state.showArchived) stringResource(R.string.hide) else stringResource(R.string.show))
                        }
                    }
                }
                if (state.showArchived) {
                    items(state.archivedProperties, key = { it.id }) { prop ->
                        LedgerCard(onClick = { onOpenPropertyDetail(prop.id) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prop.name, style = MaterialTheme.typography.titleMedium)
                                    Text(prop.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { viewModel.archiveProperty(prop.id, false) }) {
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
                action = { TextButton(onClick = viewModel::clearError) { Text(stringResource(R.string.ok_label)) } },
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

    if (showAddDialog) {
        PropertyFormDialog(
            initial = null,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showAddDialog = false },
            onSave = { name, address, type, desc, imageUri, onResult ->
                viewModel.saveProperty(null, name, address, type, desc, imageUri) { ok, err ->
                    if (ok) showAddDialog = false
                    onResult(ok, err)
                }
            }
        )
    }
}

@Composable
private fun StatusMetricTile(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    LedgerCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MonoTextStyles.Large,
            color = color
        )
    }
}

@Composable
private fun PropertySummaryCard(
    summary: PropertyFinancialSummary,
    bengaliNumerals: Boolean,
    onClick: () -> Unit
) {
    val prop = summary.property
    LedgerCard(
        onClick = onClick,
        modifier = Modifier.testTag("property_card_${prop.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!prop.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(prop.imageUri),
                        contentDescription = prop.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prop.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${prop.address} • ${LocalizationHelper.propertyTypeLabel(prop.propertyType)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            val ratioRaw = stringResource(R.string.occupied_ratio_badge, summary.occupiedUnits, summary.totalUnits)
            StatusTag(
                text = LocalizationHelper.toDisplayDigits(ratioRaw, bengaliNumerals),
                containerColor = if (summary.vacantUnits == 0 && summary.totalUnits > 0) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (summary.vacantUnits == 0 && summary.totalUnits > 0) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.monthly_billed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(
                    formatted = MoneyFormatter.formatBdt(summary.billedPoisha, bengaliNumerals = bengaliNumerals)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.outstanding), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(
                    formatted = MoneyFormatter.formatBdt(summary.outstandingPoisha, bengaliNumerals = bengaliNumerals),
                    color = if (summary.outstandingPoisha > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
fun PropertyFormDialog(
    initial: Property?,
    bengaliNumerals: Boolean = LocalizationHelper.isCurrentLocaleBengali(),
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        address: String,
        type: String,
        desc: String,
        imageUri: String?,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoSaveFailedMsg = stringResource(R.string.photo_save_failed)
    val isBn = LocalizationHelper.isCurrentLocaleBengali()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var propertyType by remember { mutableStateOf(initial?.propertyType ?: "Residential") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var imageUri by remember { mutableStateOf(initial?.imageUri) }
    var inlineError by remember { mutableStateOf<String?>(null) }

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
                    imageUri = persisted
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
        title = { Text(if (initial == null) stringResource(R.string.add_property) else stringResource(R.string.edit_property)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; inlineError = null },
                    label = { Text(stringResource(R.string.property_name_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("property_name_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; inlineError = null },
                    label = { Text(stringResource(R.string.address_required)) },
                    modifier = Modifier.fillMaxWidth().testTag("property_address_input")
                )
                Text(
                    text = stringResource(R.string.property_type_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Residential", "Commercial", "Mixed").forEach { typeOption ->
                        FilterChip(
                            selected = propertyType.equals(typeOption, ignoreCase = true),
                            onClick = { propertyType = typeOption },
                            label = { Text(LocalizationHelper.propertyTypeLabel(typeOption)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_notes)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (imageUri == null) stringResource(R.string.select_property_photo) else stringResource(R.string.photo_selected_change))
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
                    onSave(name, address, propertyType, description, imageUri) { ok, err ->
                        if (!ok) {
                            inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBn, bengaliNumerals)
                        }
                    }
                },
                enabled = name.isNotBlank() && address.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("save_property_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
