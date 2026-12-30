package com.example.feature.billing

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.DatePickerField
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.MoneyText
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.domain.model.Charge
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.UnitStatus
import com.example.domain.model.UtilityMeter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyBillingScreen(
    viewModel: BillingViewModel,
    bengaliNumerals: Boolean,
    initialPropertyId: String? = null,
    onBack: () -> Unit,
    onInspectTransaction: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val postedEntryId by viewModel.lastPostedJournalEntryId.collectAsStateWithLifecycle()
    val isBengali = LocalizationHelper.isCurrentLocaleBengali()
    val datePattern = LocalDatePattern.current

    LaunchedEffect(isBengali, bengaliNumerals) {
        viewModel.setLanguagePrefs(isBengali, bengaliNumerals)
    }
    LaunchedEffect(initialPropertyId) {
        if (initialPropertyId != null) {
            viewModel.selectProperty(initialPropertyId)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showManualChargeDialog by remember { mutableStateOf(false) }
    var showAddMeterDialog by remember { mutableStateOf(false) }
    var readingTargetMeter by remember { mutableStateOf<UtilityMeter?>(null) }
    var discountTargetCharge by remember { mutableStateOf<Charge?>(null) }
    var reverseTargetCharge by remember { mutableStateOf<Charge?>(null) }

    LaunchedEffect(postedEntryId) {
        postedEntryId?.let { id ->
            onInspectTransaction(id)
            viewModel.consumePostedVoucher()
        }
    }

    val tenantMap = remember(state.tenants) { state.tenants.associateBy { it.id } }
    val unitMap = remember(state.units) { state.units.associateBy { it.id } }
    val propertyMap = remember(state.properties) { state.properties.associateBy { it.id } }
    val utilityMap = remember(state.utilityTypes) { state.utilityTypes.associateBy { it.id } }

    val totalBilled = state.charges.filter { it.status != ChargeStatus.REVERSED }.sumOf { it.netAmountPoisha }
    val totalCollected = state.charges.filter { it.status != ChargeStatus.REVERSED }.sumOf { it.paidAmountPoisha }
    val totalDue = (totalBilled - totalCollected).coerceAtLeast(0L)

    val monthLabel = DateUtil.formatMonthYear(
        state.selectedMonth,
        isBengali = isBengali,
        bengaliNumerals = bengaliNumerals
    )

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
                title = stringResource(R.string.monthly_rent_utility_billing),
                subtitle = monthLabel,
                onBack = onBack
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.properties.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedPropertyId == null,
                        onClick = { viewModel.selectProperty(null) },
                        label = { Text(stringResource(R.string.all_properties)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    state.properties.filter { !it.isArchived }.forEach { prop ->
                        FilterChip(
                            selected = state.selectedPropertyId == prop.id,
                            onClick = { viewModel.selectProperty(prop.id) },
                            label = { Text(prop.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            LedgerCard(modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = viewModel::previousMonth,
                        modifier = Modifier.testTag("billing_prev_month")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_month))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = monthLabel, style = MaterialTheme.typography.titleLarge)
                        val tenanciesCountRaw = stringResource(R.string.active_tenancies_count, state.activeTenancies.size)
                        Text(
                            text = LocalizationHelper.toDisplayDigits(tenanciesCountRaw, bengaliNumerals),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = viewModel::nextMonth,
                        modifier = Modifier.testTag("billing_next_month")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next_month))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.billed_short), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(MoneyFormatter.formatBdt(totalBilled, bengaliNumerals = bengaliNumerals))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.collected_short), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(MoneyFormatter.formatBdt(totalCollected, bengaliNumerals = bengaliNumerals), color = MaterialTheme.colorScheme.tertiary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.due_short), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(MoneyFormatter.formatBdt(totalDue, bengaliNumerals = bengaliNumerals), color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = viewModel::generateMonthlyRent,
                        enabled = state.activeTenancies.isNotEmpty(),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f).testTag("generate_monthly_rent_button")
                    ) {
                        Text(stringResource(R.string.generate_monthly_rent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { showManualChargeDialog = true },
                        enabled = state.activeTenancies.isNotEmpty(),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("add_manual_charge_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.utility_fee_short))
                    }
                }
                if (state.activeTenancies.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.no_active_tenancies_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            fun fmtCount(n: Int) = LocalizationHelper.toDisplayDigits(n.toString(), bengaliNumerals)
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${stringResource(R.string.tab_charges)} (${fmtCount(state.charges.size)})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${stringResource(R.string.tab_meters)} (${fmtCount(state.meters.size)})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("${stringResource(R.string.tab_readings)} (${fmtCount(state.readings.size)})") }
                )
            }

            when (selectedTab) {
                0 -> {
                    if (state.charges.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = stringResource(R.string.no_charges_for_month),
                            description = stringResource(R.string.no_charges_for_month_desc),
                            modifier = Modifier.padding(AppSpacing.ScreenHorizontal)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
                        ) {
                            items(state.charges, key = { it.id }) { charge ->
                                val tenantName = tenantMap[charge.tenantId]?.fullName ?: stringResource(R.string.tenant_fallback)
                                val unitName = unitMap[charge.unitId]?.unitNumber ?: stringResource(R.string.unit_fallback)
                                LedgerCard(
                                    onClick = { onInspectTransaction(charge.journalEntryId) },
                                    modifier = Modifier.testTag("billing_charge_${charge.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(charge.description, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "$tenantName • ${stringResource(R.string.unit_display, unitName)} • ${
                                                    stringResource(
                                                        R.string.due_date_inline,
                                                        DateUtil.formatDisplayDate(charge.dueDateIso, pattern = datePattern, isBengali = isBengali, bengaliNumerals = bengaliNumerals)
                                                    )
                                                }",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val isSettled = charge.status == ChargeStatus.PAID || charge.status == ChargeStatus.WAIVED
                                        StatusTag(
                                            text = LocalizationHelper.chargeStatusLabel(charge.status),
                                            containerColor = when {
                                                charge.status == ChargeStatus.REVERSED -> MaterialTheme.colorScheme.errorContainer
                                                isSettled -> MaterialTheme.colorScheme.tertiaryContainer
                                                else -> MaterialTheme.colorScheme.secondaryContainer
                                            },
                                            contentColor = when {
                                                charge.status == ChargeStatus.REVERSED -> MaterialTheme.colorScheme.onErrorContainer
                                                isSettled -> MaterialTheme.colorScheme.onTertiaryContainer
                                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                stringResource(R.string.net_amount_label, MoneyFormatter.formatBdt(charge.netAmountPoisha, bengaliNumerals = bengaliNumerals)),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                stringResource(R.string.due_colon_amount, MoneyFormatter.formatBdt(charge.outstandingPoisha, bengaliNumerals = bengaliNumerals)),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (charge.outstandingPoisha > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (charge.status == ChargeStatus.UNPAID && charge.paidAmountPoisha == 0L && charge.adjustmentPoisha == 0L) {
                                                OutlinedButton(
                                                    onClick = { reverseTargetCharge = charge },
                                                    shape = MaterialTheme.shapes.small,
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    )
                                                ) {
                                                    Text(stringResource(R.string.reverse_charge_action), maxLines = 1)
                                                }
                                            }
                                            if (charge.outstandingPoisha > 0L && charge.status in listOf(ChargeStatus.UNPAID, ChargeStatus.PARTIAL)) {
                                                OutlinedButton(
                                                    onClick = { discountTargetCharge = charge },
                                                    shape = MaterialTheme.shapes.small
                                                ) {
                                                    Text(stringResource(R.string.discount_waiver), maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
                    ) {
                        item {
                            FilledTonalButton(
                                onClick = { showAddMeterDialog = true },
                                enabled = state.units.any { it.status != UnitStatus.ARCHIVED },
                                modifier = Modifier.fillMaxWidth().testTag("add_meter_button")
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.register_utility_meter))
                            }
                        }
                        if (state.meters.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Filled.Bolt,
                                    title = stringResource(R.string.no_meters_configured),
                                    description = stringResource(R.string.no_meters_desc)
                                )
                            }
                        } else {
                            items(state.meters, key = { it.id }) { meter ->
                                val unit = unitMap[meter.unitId]
                                val prop = unit?.let { propertyMap[it.propertyId] }
                                val uType = utilityMap[meter.utilityTypeId]
                                LedgerCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            val utilLabel = uType?.let { LocalizationHelper.utilityTypeName(it, isBengali) } ?: stringResource(R.string.utility_fallback)
                                            val perUnitLabel = uType?.unitLabel?.let { LocalizationHelper.localizedUtilityUnit(it, isBengali) } ?: stringResource(R.string.unit_word)
                                            Text("$utilLabel • ${meter.meterNumber}", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${prop?.name ?: stringResource(R.string.property_fallback)} • ${stringResource(R.string.unit_display, unit?.unitNumber ?: "")} • ${MoneyFormatter.formatBdt(meter.ratePoishaPerUnit, bengaliNumerals = bengaliNumerals)}/$perUnitLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = { readingTargetMeter = meter },
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(stringResource(R.string.bill_reading))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (state.readings.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Filled.Bolt,
                            title = stringResource(R.string.no_readings_recorded),
                            description = stringResource(R.string.no_readings_desc),
                            modifier = Modifier.padding(AppSpacing.ScreenHorizontal)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
                        ) {
                            items(state.readings, key = { it.id }) { r ->
                                val linkedJournalId = r.chargeId?.let { chId ->
                                    state.charges.firstOrNull { it.id == chId }?.journalEntryId
                                }
                                LedgerCard(
                                    onClick = linkedJournalId?.let { jId -> { onInspectTransaction(jId) } }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            val prevStr = LocalizationHelper.toDisplayDigits(r.previousReading.toString(), bengaliNumerals)
                                            val currStr = LocalizationHelper.toDisplayDigits(r.currentReading.toString(), bengaliNumerals)
                                            val consStr = LocalizationHelper.toDisplayDigits(r.consumption.toString(), bengaliNumerals)
                                            Text(
                                                stringResource(R.string.reading_summary, prevStr, currStr, consStr),
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                stringResource(
                                                    R.string.reading_date_rate_info,
                                                    DateUtil.formatDisplayDate(r.readingDateIso, pattern = datePattern, isBengali = isBengali, bengaliNumerals = bengaliNumerals),
                                                    MoneyFormatter.formatBdt(r.ratePoishaPerUnit, bengaliNumerals = bengaliNumerals)
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        MoneyText(MoneyFormatter.formatBdt(r.computedAmountPoisha, bengaliNumerals = bengaliNumerals))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualChargeDialog) {
        ManualChargeDialog(
            state = state,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showManualChargeDialog = false },
            onSave = { tenancyId, type, utilityTypeId, desc, amt, due, onResult ->
                viewModel.createManualCharge(tenancyId, type, utilityTypeId, desc, amt, due) { ok, err ->
                    if (ok) showManualChargeDialog = false
                    onResult(ok, err)
                }
            }
        )
    }

    if (showAddMeterDialog) {
        AddMeterDialog(
            state = state,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { showAddMeterDialog = false },
            onSave = { unitId, utilityTypeId, meterNo, rate, opening, onResult ->
                viewModel.saveUtilityMeter(unitId, utilityTypeId, meterNo, rate, opening) { ok, err ->
                    if (ok) showAddMeterDialog = false
                    onResult(ok, err)
                }
            }
        )
    }

    readingTargetMeter?.let { meter ->
        MeterReadingDialog(
            meter = meter,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { readingTargetMeter = null },
            onSave = { readingText, dateIso, onResult ->
                viewModel.recordMeterReadingAndBill(meter.id, readingText, dateIso) { ok, err ->
                    if (ok) readingTargetMeter = null
                    onResult(ok, err)
                }
            }
        )
    }

    discountTargetCharge?.let { ch ->
        DiscountWaiverDialog(
            charge = ch,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals,
            onDismiss = { discountTargetCharge = null },
            onApply = { amt, isWaiver, reason, onResult ->
                viewModel.applyDiscountOrWaiver(ch.id, amt, isWaiver, reason) { ok, err ->
                    if (ok) discountTargetCharge = null
                    onResult(ok, err)
                }
            }
        )
    }

    reverseTargetCharge?.let { ch ->
        var reason by remember { mutableStateOf("") }
        var inlineError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { reverseTargetCharge = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.reverse_charge_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.reverse_charge_msg), style = MaterialTheme.typography.bodySmall)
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
                        viewModel.reverseCharge(ch.id, reason) { ok, err ->
                            if (ok) reverseTargetCharge = null else inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.reverse_charge_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseTargetCharge = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualChargeDialog(
    state: BillingUiState,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        tenancyId: String,
        type: ChargeType,
        utilityTypeId: String?,
        desc: String,
        amt: String,
        due: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val tenantMap = remember(state.tenants) { state.tenants.associateBy { it.id } }
    val unitMap = remember(state.units) { state.units.associateBy { it.id } }

    var selectedTenancy by remember { mutableStateOf(state.activeTenancies.firstOrNull()) }
    var tenancyOpen by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(ChargeType.SERVICE_CHARGE) }
    var typeOpen by remember { mutableStateOf(false) }
    val defaultDescPrefix = stringResource(R.string.service_charge_default)
    val shortMonthLabel = DateUtil.formatMonthYear(state.selectedMonth, short = true, isBengali = isBengali, bengaliNumerals = bengaliNumerals)
    var description by remember { mutableStateOf("$defaultDescPrefix - $shortMonthLabel") }
    var amount by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(DateUtil.dueDateForMonth(state.selectedMonth, 5)) }
    var inlineError by remember { mutableStateOf<String?>(null) }
    val tenantFallback = stringResource(R.string.tenant_fallback)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(stringResource(R.string.add_utility_service_charge)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = tenancyOpen, onExpandedChange = { tenancyOpen = !tenancyOpen }) {
                    val label = selectedTenancy?.let {
                        "${tenantMap[it.tenantId]?.fullName ?: tenantFallback} (${unitMap[it.unitId]?.unitNumber ?: ""})"
                    } ?: stringResource(R.string.select_active_tenancy)
                    OutlinedTextField(
                        value = label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.tenancy_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tenancyOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = tenancyOpen, onDismissRequest = { tenancyOpen = false }) {
                        state.activeTenancies.forEach { t ->
                            DropdownMenuItem(
                                text = { Text("${tenantMap[t.tenantId]?.fullName ?: tenantFallback} • ${stringResource(R.string.unit_display, unitMap[t.unitId]?.unitNumber ?: "")}") },
                                onClick = {
                                    selectedTenancy = t
                                    tenancyOpen = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = typeOpen, onExpandedChange = { typeOpen = !typeOpen }) {
                    OutlinedTextField(
                        value = LocalizationHelper.chargeTypeLabel(selectedType),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.charge_type_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeOpen, onDismissRequest = { typeOpen = false }) {
                        ChargeType.entries.filter { it != ChargeType.RENT }.forEach { ct ->
                            val ctLabel = LocalizationHelper.chargeTypeLabel(ct, isBengali)
                            DropdownMenuItem(
                                text = { Text(ctLabel) },
                                onClick = {
                                    selectedType = ct
                                    description = "$ctLabel - $shortMonthLabel"
                                    typeOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; inlineError = null },
                    label = { Text(stringResource(R.string.amount_bdt_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = stringResource(R.string.due_date_label),
                    valueIso = dueDate,
                    onDateSelected = { dueDate = it; inlineError = null },
                    isBengali = isBengali,
                    bengaliNumerals = bengaliNumerals,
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
                    val tId = selectedTenancy?.id ?: return@Button
                    val uTypeId = state.utilityTypes.firstOrNull { it.category == selectedType }?.id
                    onSave(tId, selectedType, uTypeId, description, amount, dueDate) { ok, err ->
                        if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                    }
                },
                enabled = selectedTenancy != null && (MoneyFormatter.parseBdtToPoisha(amount) ?: 0L) > 0L
            ) {
                Text(stringResource(R.string.post_charge))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMeterDialog(
    state: BillingUiState,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        unitId: String,
        utilityTypeId: String,
        meterNo: String,
        rate: String,
        openingReading: String,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val activeUnits = remember(state.units, state.selectedPropertyId) {
        state.units.filter {
            it.status != UnitStatus.ARCHIVED &&
                (state.selectedPropertyId == null || it.propertyId == state.selectedPropertyId)
        }
    }
    val meteredTypes = remember(state.utilityTypes) { state.utilityTypes }

    var selectedUnit by remember { mutableStateOf(activeUnits.firstOrNull()) }
    var unitOpen by remember { mutableStateOf(false) }
    var selectedUtility by remember { mutableStateOf(meteredTypes.firstOrNull()) }
    var utilOpen by remember { mutableStateOf(false) }
    var meterNumber by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf(selectedUtility?.let { MoneyFormatter.formatAmountOnly(it.defaultRatePoishaPerUnit) } ?: "9") }
    var openingReading by remember { mutableStateOf("") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(stringResource(R.string.register_utility_meter)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = unitOpen, onExpandedChange = { unitOpen = !unitOpen }) {
                    OutlinedTextField(
                        value = selectedUnit?.let { stringResource(R.string.unit_display, it.unitNumber) } ?: stringResource(R.string.select_unit),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.unit_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = unitOpen, onDismissRequest = { unitOpen = false }) {
                        activeUnits.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.unit_display, u.unitNumber)) },
                                onClick = { selectedUnit = u; unitOpen = false }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = utilOpen, onExpandedChange = { utilOpen = !utilOpen }) {
                    OutlinedTextField(
                        value = selectedUtility?.let { LocalizationHelper.utilityTypeName(it, isBengali) } ?: stringResource(R.string.select_utility),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.utility_type_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = utilOpen) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = utilOpen, onDismissRequest = { utilOpen = false }) {
                        meteredTypes.forEach { ut ->
                            DropdownMenuItem(
                                text = { Text(LocalizationHelper.utilityTypeName(ut, isBengali)) },
                                onClick = {
                                    selectedUtility = ut
                                    rateText = MoneyFormatter.formatAmountOnly(ut.defaultRatePoishaPerUnit)
                                    utilOpen = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = meterNumber,
                    onValueChange = { meterNumber = it; inlineError = null },
                    label = { Text(stringResource(R.string.meter_number_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it; inlineError = null },
                    label = { Text(stringResource(R.string.rate_per_unit_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingReading,
                    onValueChange = { openingReading = it; inlineError = null },
                    label = { Text(stringResource(R.string.opening_reading_label)) },
                    supportingText = { Text(stringResource(R.string.opening_reading_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                    val uId = selectedUnit?.id ?: return@Button
                    val utId = selectedUtility?.id ?: return@Button
                    onSave(uId, utId, meterNumber, rateText, openingReading) { ok, err ->
                        if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                    }
                },
                enabled = selectedUnit != null && selectedUtility != null && meterNumber.isNotBlank()
            ) {
                Text(stringResource(R.string.save_meter))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun MeterReadingDialog(
    meter: UtilityMeter,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onSave: (readingText: String, readingDateIso: String, onResult: (Boolean, String?) -> Unit) -> Unit
) {
    var reading by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(stringResource(R.string.record_reading_title, meter.meterNumber)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(
                        R.string.rate_per_unit_info,
                        MoneyFormatter.formatBdt(meter.ratePoishaPerUnit, bengaliNumerals = bengaliNumerals)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reading,
                    onValueChange = { reading = it; inlineError = null },
                    label = { Text(stringResource(R.string.current_reading_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = stringResource(R.string.reading_date_label),
                    valueIso = dateIso,
                    onDateSelected = { dateIso = it; inlineError = null },
                    isBengali = isBengali,
                    bengaliNumerals = bengaliNumerals,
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
                    onSave(reading, dateIso) { ok, err ->
                        if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                    }
                },
                enabled = (MoneyFormatter.toAsciiDigits(reading.trim()).toLongOrNull() ?: -1L) >= 0L
            ) {
                Text(stringResource(R.string.bill_reading))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun DiscountWaiverDialog(
    charge: Charge,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit,
    onApply: (amount: String, isWaiver: Boolean, reason: String, onResult: (Boolean, String?) -> Unit) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var isWaiver by remember { mutableStateOf(false) }
    val defaultAdjReason = stringResource(R.string.owner_adjustment_default)
    var reason by remember { mutableStateOf(defaultAdjReason) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = FormDialogProperties,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
        title = { Text(stringResource(R.string.apply_discount_or_waiver)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(
                            R.string.open_balance_info,
                            MoneyFormatter.formatBdt(charge.outstandingPoisha, bengaliNumerals = bengaliNumerals)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            amount = MoneyFormatter.formatAmountOnly(charge.outstandingPoisha)
                            inlineError = null
                        },
                        modifier = Modifier.testTag("discount_full_balance_button")
                    ) {
                        Text(stringResource(R.string.use_full_balance), maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; inlineError = null },
                    label = { Text(stringResource(R.string.adjustment_amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.mark_as_waiver))
                    Switch(checked = isWaiver, onCheckedChange = { isWaiver = it })
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; inlineError = null },
                    label = { Text(stringResource(R.string.reason_label)) },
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
                    onApply(amount, isWaiver, reason) { ok, err ->
                        if (!ok) inlineError = com.example.core.common.ErrorMessageFormatter.format(err, isBengali, bengaliNumerals)
                    }
                },
                enabled = (MoneyFormatter.parseBdtToPoisha(amount) ?: 0L) > 0L && reason.isNotBlank()
            ) {
                Text(stringResource(R.string.post_adjustment))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
