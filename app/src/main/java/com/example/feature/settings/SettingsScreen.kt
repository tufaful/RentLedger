package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.datastore.AppLanguage
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.AppTheme
import com.example.core.designsystem.ClassicIosLightPrimary
import com.example.core.designsystem.ClassicIosLightSecondary
import com.example.core.designsystem.ClassicIosLightTertiary
import com.example.core.designsystem.EmeraldLightPrimary
import com.example.core.designsystem.EmeraldLightSecondary
import com.example.core.designsystem.EmeraldLightTertiary
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LightPrimary
import com.example.core.designsystem.LightSecondary
import com.example.core.designsystem.LightTertiary
import com.example.core.designsystem.PinVerificationDialog
import com.example.core.designsystem.SecretOutlinedTextField
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.glossyBadgeSheen
import com.example.core.designsystem.ledgerScaffoldContainerColor

private enum class PendingPinProtectedAction {
    DISABLE_PIN,
    CHANGE_PIN,
    RESET_DEMO,
    CLEAR_ALL
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isBengali = state.settings.language == AppLanguage.BENGALI
    val bengaliNumerals = state.settings.bengaliNumerals

    var showOwnerDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showResetDemoDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<PendingPinProtectedAction?>(null) }
    var pinVerifyError by remember { mutableStateOf<String?>(null) }

    val incorrectPinMsg = stringResource(R.string.incorrect_pin)

    Scaffold(
        containerColor = ledgerScaffoldContainerColor(),
        topBar = {
            TaskFlowTopBar(
                title = stringResource(R.string.settings_and_security),
                subtitle = stringResource(R.string.offline_apache),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (state.errorMessage != null || state.statusMessage != null) {
                Snackbar(
                    action = { TextButton(onClick = viewModel::clearMessages) { Text(stringResource(R.string.ok_label)) } },
                    modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 6.dp)
                ) {
                    Text(state.errorMessage ?: state.statusMessage ?: "")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("settings_list"),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.owner_profile), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    state.ownerProfile?.let { "${it.name} • ${it.businessName.ifBlank { it.phone }}" }
                                        ?: stringResource(R.string.owner_profile_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { showOwnerDialog = true },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.testTag("edit_owner_button")
                            ) {
                                Text(if (state.ownerProfile == null) stringResource(R.string.setup) else stringResource(R.string.edit))
                            }
                        }
                    }
                }

                item {
                    LedgerCard {
                        Text(stringResource(R.string.language_localization), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = state.settings.language == lang,
                                    onClick = { viewModel.setLanguage(lang) },
                                    label = { Text(lang.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("lang_chip_${lang.tag}")
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.bengali_numerals_label), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.bengali_numerals_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.bengaliNumerals,
                                onCheckedChange = viewModel::setBengaliNumerals,
                                modifier = Modifier.testTag("bengali_numerals_switch")
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.date_format_label), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        val sampleIso = remember { DateUtil.todayIso() }
                        val patterns = remember { listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd") }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            patterns.forEach { pattern ->
                                val preview = DateUtil.formatDisplayDate(
                                    isoDate = sampleIso,
                                    pattern = pattern,
                                    isBengali = isBengali,
                                    bengaliNumerals = bengaliNumerals
                                )
                                FilterChip(
                                    selected = state.settings.datePattern == pattern,
                                    onClick = { viewModel.setDatePattern(pattern) },
                                    label = { Text(preview) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    LedgerCard {
                        Text(stringResource(R.string.appearance_theme), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(LocalizationHelper.themeModeLabel(mode)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("theme_mode_chip_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.color_theme_label), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val gap = 10.dp
                            val computedWidth = ((maxWidth - gap * 2) / 3).coerceAtLeast(126.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                AppTheme.entries.forEach { theme ->
                                    val isSelected = state.settings.appTheme == theme
                                    val swatches = when (theme) {
                                        AppTheme.BURGUNDY -> listOf(LightPrimary, LightSecondary, LightTertiary)
                                        AppTheme.EMERALD -> listOf(EmeraldLightPrimary, EmeraldLightSecondary, EmeraldLightTertiary)
                                        AppTheme.CLASSIC_IOS -> listOf(ClassicIosLightPrimary, ClassicIosLightSecondary, ClassicIosLightTertiary)
                                    }
                                    val label = LocalizationHelper.appThemeLabel(theme)
                                    Surface(
                                        onClick = { viewModel.setAppTheme(theme) },
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .width(computedWidth)
                                            .heightIn(min = 66.dp)
                                            .testTag("app_theme_card_${theme.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(modifier = Modifier.width(50.dp).height(20.dp)) {
                                                    swatches.forEachIndexed { idx, color ->
                                                        Box(
                                                            modifier = Modifier
                                                                .offset(x = (idx * 13).dp)
                                                                .size(20.dp)
                                                                .clip(CircleShape)
                                                                .background(color)
                                                                .then(
                                                                    if (theme == AppTheme.CLASSIC_IOS) Modifier.glossyBadgeSheen() else Modifier
                                                                )
                                                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                        )
                                                    }
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = label,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    LedgerCard {
                        Text(stringResource(R.string.app_lock_privacy), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.pin_lock_label), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (state.settings.pinEnabled) stringResource(R.string.pin_lock_active) else stringResource(R.string.not_configured),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!state.settings.pinEnabled) {
                                Button(
                                    onClick = { showPinDialog = true },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.testTag("enable_pin_button")
                                ) {
                                    Text(stringResource(R.string.enable_pin))
                                }
                            }
                        }
                        if (state.settings.pinEnabled) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        pinVerifyError = null
                                        pendingPinAction = PendingPinProtectedAction.CHANGE_PIN
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f).testTag("change_pin_button")
                                ) {
                                    Text(stringResource(R.string.change_pin))
                                }
                                OutlinedButton(
                                    onClick = {
                                        pinVerifyError = null
                                        pendingPinAction = PendingPinProtectedAction.DISABLE_PIN
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.weight(1f).testTag("disable_pin_button")
                                ) {
                                    Text(stringResource(R.string.disable))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.biometric_unlock), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        stringResource(R.string.biometric_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = state.settings.biometricEnabled,
                                    onCheckedChange = viewModel::setBiometricEnabled
                                )
                            }
                        }
                    }
                }

                item {
                    LedgerCard(onClick = { showAuditDialog = true }, modifier = Modifier.testTag("view_audit_log_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(stringResource(R.string.immutable_audit_log), style = MaterialTheme.typography.titleMedium)
                                val countLabel = LocalizationHelper.toDisplayDigits(state.auditLogs.size.toString(), bengaliNumerals)
                                Text(
                                    "$countLabel ${stringResource(R.string.audit_log_subtitle)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(stringResource(R.string.view), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                item {
                    LedgerCard {
                        Text(stringResource(R.string.demo_reset_title), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.demo_reset_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (state.settings.pinEnabled) {
                                        pinVerifyError = null
                                        pendingPinAction = PendingPinProtectedAction.RESET_DEMO
                                    } else {
                                        showResetDemoDialog = true
                                    }
                                },
                                enabled = !state.isBusy,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reset_demo_data_button")
                            ) {
                                Text(stringResource(R.string.reset_demo_data))
                            }
                            OutlinedButton(
                                onClick = {
                                    if (state.settings.pinEnabled) {
                                        pinVerifyError = null
                                        pendingPinAction = PendingPinProtectedAction.CLEAR_ALL
                                    } else {
                                        showClearDataDialog = true
                                    }
                                },
                                enabled = !state.isBusy,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("clear_business_data_button")
                            ) {
                                Text(stringResource(R.string.clear_all_data))
                            }
                        }
                    }
                }

                item {
                    LedgerCard(
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.testTag("settings_about_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.about_license), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.about_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.about_license),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingPinAction?.let { action ->
        val title = when (action) {
            PendingPinProtectedAction.DISABLE_PIN -> stringResource(R.string.disable)
            PendingPinProtectedAction.CHANGE_PIN -> stringResource(R.string.change_pin)
            PendingPinProtectedAction.RESET_DEMO -> stringResource(R.string.reset_demo_confirm_title)
            PendingPinProtectedAction.CLEAR_ALL -> stringResource(R.string.clear_business_confirm_title)
        }
        val message = when (action) {
            PendingPinProtectedAction.DISABLE_PIN -> LocalizationHelper.localizedMsg(
                "Enter your current PIN to disable App Lock.",
                "অ্যাপ লক বন্ধ করতে আপনার বর্তমান পিন লিখুন।",
                isBengali
            )
            PendingPinProtectedAction.CHANGE_PIN -> LocalizationHelper.localizedMsg(
                "Enter your current PIN to set a new PIN.",
                "নতুন পিন সেট করতে আপনার বর্তমান পিন লিখুন।",
                isBengali
            )
            PendingPinProtectedAction.RESET_DEMO -> stringResource(R.string.reset_demo_confirm_msg)
            PendingPinProtectedAction.CLEAR_ALL -> stringResource(R.string.clear_business_confirm_msg)
        }
        PinVerificationDialog(
            title = title,
            message = message,
            confirmLabel = stringResource(R.string.ok_label),
            errorText = pinVerifyError,
            onConfirm = { enteredPin ->
                if (viewModel.verifyCurrentPin(enteredPin)) {
                    pinVerifyError = null
                    pendingPinAction = null
                    when (action) {
                        PendingPinProtectedAction.DISABLE_PIN -> viewModel.disablePin()
                        PendingPinProtectedAction.CHANGE_PIN -> showPinDialog = true
                        PendingPinProtectedAction.RESET_DEMO -> showResetDemoDialog = true
                        PendingPinProtectedAction.CLEAR_ALL -> showClearDataDialog = true
                    }
                } else {
                    pinVerifyError = incorrectPinMsg
                }
            },
            onDismiss = {
                pinVerifyError = null
                pendingPinAction = null
            }
        )
    }

    if (showOwnerDialog) {
        var name by remember { mutableStateOf(state.ownerProfile?.name ?: "") }
        var phone by remember { mutableStateOf(state.ownerProfile?.phone ?: "") }
        var email by remember { mutableStateOf(state.ownerProfile?.email ?: "") }
        var business by remember { mutableStateOf(state.ownerProfile?.businessName ?: "") }
        var address by remember { mutableStateOf(state.ownerProfile?.address ?: "") }

        AlertDialog(
            onDismissRequest = { showOwnerDialog = false },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.owner_profile)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.full_name_required)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(stringResource(R.string.phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(stringResource(R.string.email)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = business, onValueChange = { business = it }, label = { Text(stringResource(R.string.business_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(stringResource(R.string.office_address)) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveOwnerProfile(name, phone, email, business, address)
                        showOwnerDialog = false
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton(onClick = { showOwnerDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        val mismatch = confirmPin.isNotEmpty() && pin != confirmPin
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.set_pin_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecretOutlinedTextField(
                        value = pin,
                        onValueChange = {
                            val ascii = MoneyFormatter.toAsciiDigits(it)
                            if (ascii.length <= 8 && ascii.all { ch -> ch in '0'..'9' }) pin = ascii
                        },
                        label = stringResource(R.string.pin_hint),
                        keyboardType = KeyboardType.NumberPassword
                    )
                    SecretOutlinedTextField(
                        value = confirmPin,
                        onValueChange = {
                            val ascii = MoneyFormatter.toAsciiDigits(it)
                            if (ascii.length <= 8 && ascii.all { ch -> ch in '0'..'9' }) confirmPin = ascii
                        },
                        label = stringResource(R.string.confirm_pin_label),
                        keyboardType = KeyboardType.NumberPassword,
                        isError = mismatch,
                        supportingText = if (mismatch) stringResource(R.string.pin_mismatch) else null
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setupPin(pin)
                        showPinDialog = false
                    },
                    enabled = pin.length in 4..8 && pin == confirmPin
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showAuditDialog) {
        val countLabel = LocalizationHelper.toDisplayDigits(state.auditLogs.size.toString(), bengaliNumerals)
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
            title = { Text("${stringResource(R.string.immutable_audit_log)} ($countLabel)") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.auditLogs, key = { it.id }) { log ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = LocalizationHelper.auditActionLabel(log.action, isBengali),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = LocalizationHelper.readableAuditDetails(log.detailsJson, isBengali),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = LocalizationHelper.formatTimestamp(log.createdAt, isBengali, bengaliNumerals),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                            Spacer(Modifier.height(4.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { showAuditDialog = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    if (showResetDemoDialog) {
        AlertDialog(
            onDismissRequest = { showResetDemoDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.reset_demo_confirm_title)) },
            text = {
                Text(
                    stringResource(R.string.reset_demo_confirm_msg),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDemoDialog = false
                        viewModel.resetDemoData()
                    },
                    modifier = Modifier.testTag("confirm_reset_demo_button")
                ) {
                    Text(stringResource(R.string.load_demo_data))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDemoDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.clear_business_confirm_title)) },
            text = {
                Text(
                    stringResource(R.string.clear_business_confirm_msg),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDataDialog = false
                        viewModel.clearAllBusinessData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_data_button")
                ) {
                    Text(stringResource(R.string.clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showAboutDialog) {
        val githubUrl = stringResource(R.string.developer_github_url)
        val githubDisplay = stringResource(R.string.developer_github_display)
        val developerEmail = stringResource(R.string.developer_email)
        val openLinkError = stringResource(R.string.open_link_error)
        val openEmailError = stringResource(R.string.open_email_error)

        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 520.dp),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(R.string.about_version_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.about_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.developer_credit_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.developer_name_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = stringResource(R.string.developer_name),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Surface(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(githubUrl)))
                                    }.onFailure {
                                        Toast.makeText(context, openLinkError, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("about_github_link")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Code,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.developer_github_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = githubDisplay,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.developer_github_label),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$developerEmail")))
                                    }.onFailure {
                                        Toast.makeText(context, openEmailError, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("about_email_link")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Email,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.developer_email_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = developerEmail,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.developer_email_label),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { showAboutDialog = false }) { Text(stringResource(R.string.close)) } }
        )
    }
}
