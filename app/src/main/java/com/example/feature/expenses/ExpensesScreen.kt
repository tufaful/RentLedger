package com.example.feature.expenses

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.core.designsystem.AttachmentPreviewDialog
import com.example.core.designsystem.DatePickerField
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.core.storage.AttachmentStorage
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.UnitStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExpensesScreen(
    viewModel: ExpensesViewModel,
    bengaliNumerals: Boolean,
    onBack: () -> Unit,
    preselectedPropertyId: String? = null,
    onInspectTransaction: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val postedEntryId by viewModel.lastPostedJournalEntryId.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Expense?>(null) }
    var reverseTarget by remember { mutableStateOf<Expense?>(null) }
    var reverseReason by remember { mutableStateOf("") }
    var previewReceipt by remember { mutableStateOf<Pair<String, String>?>(null) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    val isBn = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current
    LaunchedEffect(isBn, bengaliNumerals) {
        viewModel.setLanguagePrefs(isBn, bengaliNumerals)
    }

    LaunchedEffect(postedEntryId) {
        postedEntryId?.let { id ->
            onInspectTransaction(id)
            viewModel.consumePostedVoucher()
        }
    }

    LaunchedEffect(preselectedPropertyId) {
        if (!preselectedPropertyId.isNullOrBlank()) {
            viewModel.selectProperty(preselectedPropertyId)
        }
    }

    val ownerReversalText = stringResource(R.string.owner_reversal_default)
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val propertyMap = remember(state.properties) { state.properties.associateBy { it.id } }
    val unitMap = remember(state.units) { state.units.associateBy { it.id } }

    val postedTotal = state.expenses.filter { it.status == ExpenseStatus.POSTED }.sumOf { it.amountPoisha }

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
                title = stringResource(R.string.property_expenses),
                subtitle = stringResource(R.string.total_posted_amount, MoneyFormatter.formatBdt(postedTotal, bengaliNumerals = bengaliNumerals)),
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
                verticalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(stringResource(R.string.posted_operating_expenses), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(
                                formatted = MoneyFormatter.formatBdt(postedTotal, bengaliNumerals = bengaliNumerals),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                dialogError = null
                                showCreateDialog = true
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("add_expense_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.add_expense))
                        }
                    }
                }

                if (state.properties.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = state.selectedPropertyId == null,
                                onClick = { viewModel.selectProperty(null) },
                                label = { Text(stringResource(R.string.all_properties)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                )
                            )
                            state.properties.forEach { prop ->
                                FilterChip(
                                    selected = state.selectedPropertyId == prop.id,
                                    onClick = { viewModel.selectProperty(prop.id) },
                                    label = { Text(prop.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.selectedCategoryId == null,
                            onClick = { viewModel.selectCategory(null) },
                            label = { Text(stringResource(R.string.filter_all)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                        state.categories.forEach { cat ->
                            FilterChip(
                                selected = state.selectedCategoryId == cat.id,
                                onClick = { viewModel.selectCategory(cat.id) },
                                label = { Text(LocalizationHelper.expenseCategoryName(cat, isBn)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }

                if (state.expenses.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Receipt,
                            title = stringResource(R.string.no_expenses_recorded),
                            description = stringResource(R.string.no_expenses_recorded_desc),
                            actionLabel = stringResource(R.string.add_expense),
                            onAction = {
                                dialogError = null
                                showCreateDialog = true
                            }
                        )
                    }
                } else {
                    items(state.expenses, key = { it.id }) { exp ->
                        val cat = categoryMap[exp.categoryId]?.let { LocalizationHelper.expenseCategoryName(it, isBn) }
                            ?: stringResource(R.string.expense_fallback)
                        val prop = exp.propertyId?.let { propertyMap[it]?.name } ?: stringResource(R.string.general_portfolio)
                        val unitLabel = exp.unitId?.let { unitMap[it]?.unitNumber }?.let { " • ${stringResource(R.string.unit_display, it)}" } ?: ""
                        LedgerCard(
                            onClick = exp.journalEntryId?.let { entryId ->
                                { onInspectTransaction(entryId) }
                            },
                            modifier = Modifier.testTag("expense_card_${exp.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "$cat • $prop$unitLabel • ${DateUtil.formatDisplayDate(exp.expenseDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusTag(
                                    text = LocalizationHelper.expenseStatusLabel(exp.status),
                                    containerColor = when (exp.status) {
                                        ExpenseStatus.POSTED -> MaterialTheme.colorScheme.tertiaryContainer
                                        ExpenseStatus.DRAFT -> MaterialTheme.colorScheme.secondaryContainer
                                        ExpenseStatus.REVERSED -> MaterialTheme.colorScheme.errorContainer
                                    },
                                    contentColor = when (exp.status) {
                                        ExpenseStatus.POSTED -> MaterialTheme.colorScheme.onTertiaryContainer
                                        ExpenseStatus.DRAFT -> MaterialTheme.colorScheme.onSecondaryContainer
                                        ExpenseStatus.REVERSED -> MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                            if (!exp.receiptAttachmentId.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                TextButton(
                                    onClick = { previewReceipt = exp.title to exp.receiptAttachmentId },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("view_receipt_${exp.id}")
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.view_receipt))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MoneyText(
                                    formatted = MoneyFormatter.formatBdt(exp.amountPoisha, bengaliNumerals = bengaliNumerals),
                                    color = MaterialTheme.colorScheme.error
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (exp.status == ExpenseStatus.DRAFT) {
                                        OutlinedButton(
                                            onClick = {
                                                dialogError = null
                                                editTarget = exp
                                            },
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(stringResource(R.string.edit_draft))
                                        }
                                        Button(onClick = { viewModel.postExpense(exp.id) }, shape = MaterialTheme.shapes.small) {
                                            Text(stringResource(R.string.post_now))
                                        }
                                    } else if (exp.status == ExpenseStatus.POSTED) {
                                        OutlinedButton(
                                            onClick = {
                                                reverseReason = ""
                                                reverseTarget = exp
                                            },
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(stringResource(R.string.reverse_action))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editTarget != null) {
        ExpenseFormDialog(
            initial = editTarget,
            defaultPropertyId = state.selectedPropertyId,
            state = state,
            isBn = isBn,
            bengaliNumerals = bengaliNumerals,
            inlineError = dialogError,
            onDismiss = {
                dialogError = null
                showCreateDialog = false
                editTarget = null
            },
            onSave = { propId, unitId, catId, title, amt, method, dateIso, receiptUri, notes, postNow ->
                dialogError = null
                viewModel.saveAndMaybePostExpense(
                    id = editTarget?.id,
                    propertyId = propId,
                    unitId = unitId,
                    categoryId = catId,
                    title = title,
                    amountText = amt,
                    methodCode = method,
                    dateIso = dateIso,
                    receiptUri = receiptUri,
                    notes = notes,
                    postImmediately = postNow,
                    onResult = { ok, err ->
                        if (ok) {
                            showCreateDialog = false
                            editTarget = null
                        } else {
                            dialogError = com.example.core.common.ErrorMessageFormatter.format(err, isBn, bengaliNumerals)
                        }
                    }
                )
            }
        )
    }

    reverseTarget?.let { exp ->
        AlertDialog(
            onDismissRequest = { reverseTarget = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.reverse_expense_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.reverse_expense_msg), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reverseReason,
                        onValueChange = { reverseReason = it },
                        label = { Text(stringResource(R.string.reversal_reason_label)) },
                        placeholder = { Text(ownerReversalText) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reverse_expense_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reverseExpense(exp.id, reverseReason.ifBlank { ownerReversalText })
                        reverseTarget = null
                    }
                ) {
                    Text(stringResource(R.string.reverse_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    previewReceipt?.let { (title, uri) ->
        AttachmentPreviewDialog(
            title = title,
            uriString = uri,
            onDismiss = { previewReceipt = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseFormDialog(
    initial: Expense?,
    defaultPropertyId: String?,
    state: ExpensesUiState,
    isBn: Boolean,
    bengaliNumerals: Boolean,
    inlineError: String?,
    onDismiss: () -> Unit,
    onSave: (propId: String?, unitId: String?, catId: String, title: String, amt: String, method: String, dateIso: String, receiptUri: String?, notes: String, postNow: Boolean) -> Unit
) {
    var selectedCategory by remember {
        mutableStateOf(state.categories.firstOrNull { it.id == initial?.categoryId } ?: state.categories.firstOrNull())
    }
    var catOpen by remember { mutableStateOf(false) }
    var selectedProperty by remember {
        val targetPropId = initial?.propertyId ?: defaultPropertyId
        mutableStateOf(targetPropId?.let { id -> state.properties.firstOrNull { it.id == id } })
    }
    var propOpen by remember { mutableStateOf(false) }
    var selectedUnit by remember {
        mutableStateOf(initial?.unitId?.let { uId -> state.units.firstOrNull { it.id == uId } })
    }
    var unitOpen by remember { mutableStateOf(false) }
    val propertyUnits = remember(selectedProperty, state.units) {
        selectedProperty?.let { prop ->
            state.units.filter { it.propertyId == prop.id && it.status != UnitStatus.ARCHIVED }
        } ?: emptyList()
    }
    var selectedMethod by remember { mutableStateOf(initial?.paymentMethodCode ?: "CASH") }
    var methodOpen by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amount by remember { mutableStateOf(initial?.let { MoneyFormatter.formatAmountOnly(it.amountPoisha) } ?: "") }
    var dateIso by remember { mutableStateOf(initial?.expenseDateIso ?: DateUtil.todayIso()) }
    var receiptUri by remember { mutableStateOf(initial?.receiptAttachmentId) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var postNow by remember { mutableStateOf(true) }
    var localPhotoError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoSaveFailedText = stringResource(R.string.photo_save_failed)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = withContext(Dispatchers.IO) {
                    AttachmentStorage.persistImageUri(context, uri, AttachmentStorage.Bucket.RECEIPTS)
                }
                if (persisted != null) {
                    localPhotoError = null
                    receiptUri = persisted
                } else {
                    localPhotoError = photoSaveFailedText
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(if (initial == null) stringResource(R.string.record_expense) else stringResource(R.string.edit_draft_expense)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                (inlineError ?: localPhotoError)?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                ExposedDropdownMenuBox(expanded = catOpen, onExpandedChange = { catOpen = !catOpen }) {
                    OutlinedTextField(
                        value = selectedCategory?.let { LocalizationHelper.expenseCategoryName(it, isBn) }
                            ?: stringResource(R.string.select_category),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.category_required)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catOpen, onDismissRequest = { catOpen = false }) {
                        state.categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(LocalizationHelper.expenseCategoryName(cat, isBn)) },
                                onClick = { selectedCategory = cat; catOpen = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = propOpen, onExpandedChange = { propOpen = !propOpen }) {
                    OutlinedTextField(
                        value = selectedProperty?.name ?: stringResource(R.string.general_portfolio),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.property_optional)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = propOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = propOpen, onDismissRequest = { propOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.general_portfolio)) },
                            onClick = {
                                selectedProperty = null
                                selectedUnit = null
                                propOpen = false
                            }
                        )
                        state.properties.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                onClick = {
                                    if (selectedProperty?.id != p.id) {
                                        selectedUnit = null
                                    }
                                    selectedProperty = p
                                    propOpen = false
                                }
                            )
                        }
                    }
                }
                if (propertyUnits.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = unitOpen, onExpandedChange = { unitOpen = !unitOpen }) {
                        OutlinedTextField(
                            value = selectedUnit?.let { stringResource(R.string.unit_display, it.unitNumber) }
                                ?: stringResource(R.string.whole_property),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.unit_optional)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = unitOpen, onDismissRequest = { unitOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.whole_property)) },
                                onClick = { selectedUnit = null; unitOpen = false }
                            )
                            propertyUnits.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.unit_display, u.unitNumber)) },
                                    onClick = { selectedUnit = u; unitOpen = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.expense_title_required)) },
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.amount_bdt_required)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Next
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                ExposedDropdownMenuBox(expanded = methodOpen, onExpandedChange = { methodOpen = !methodOpen }) {
                    val selectedMethodLabel = state.paymentMethods.firstOrNull { it.code == selectedMethod }
                        ?.let { LocalizationHelper.paymentMethodDisplayName(it, isBn) }
                        ?: LocalizationHelper.paymentMethodLabel(selectedMethod, isBn)
                    OutlinedTextField(
                        value = selectedMethodLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.paid_from_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = methodOpen, onDismissRequest = { methodOpen = false }) {
                        state.paymentMethods.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(LocalizationHelper.paymentMethodDisplayName(m, isBn)) },
                                onClick = { selectedMethod = m.code; methodOpen = false }
                            )
                        }
                    }
                }
                DatePickerField(
                    label = stringResource(R.string.expense_date_label),
                    valueIso = dateIso,
                    onDateSelected = { dateIso = it },
                    isBengali = isBn,
                    bengaliNumerals = bengaliNumerals,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.notes_vendor_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (receiptUri == null) stringResource(R.string.attach_receipt_photo) else stringResource(R.string.receipt_attached_change))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.post_immediately))
                    Switch(checked = postNow, onCheckedChange = { postNow = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val catId = selectedCategory?.id ?: return@Button
                    onSave(selectedProperty?.id, selectedUnit?.id, catId, title, amount, selectedMethod, dateIso, receiptUri, notes, postNow)
                },
                enabled = selectedCategory != null && title.isNotBlank() && (MoneyFormatter.parseBdtToPoisha(amount) ?: 0L) > 0L,
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text(if (postNow) stringResource(R.string.post_expense) else stringResource(R.string.save_draft))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
