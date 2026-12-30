package com.example.feature.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.FormDialogProperties
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.SecretOutlinedTextField
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor

@Composable
fun BackupRestoreScreen(
    viewModel: BackupViewModel,
    onBack: () -> Unit,
    bengaliNumerals: Boolean = false
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var exportPassword by remember { mutableStateOf("") }
    var showExportPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val effectivePass = viewModel.consumePendingExportPassword().ifBlank { exportPassword }
        exportPassword = ""
        if (uri != null && effectivePass.length >= 6) {
            val fileName = "RentLedger_${DateUtil.todayIso()}.rledger"
            viewModel.exportBackup(context, uri, effectivePass, fileName, bengaliNumerals)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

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
                title = stringResource(R.string.backup_screen_title),
                subtitle = stringResource(R.string.backup_screen_subtitle),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(stringResource(R.string.offline_data_responsibility), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.offline_data_responsibility_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    LedgerCard {
                        Text(stringResource(R.string.create_encrypted_backup), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.create_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { showExportPasswordDialog = true },
                            enabled = !state.isBusy,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().testTag("create_backup_button")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.export_backup_button))
                        }
                    }
                }

                item {
                    LedgerCard {
                        Text(stringResource(R.string.restore_from_backup), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.restore_from_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                            enabled = !state.isBusy,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.select_file_to_restore))
                        }
                    }
                }

                item {
                    Text(stringResource(R.string.backup_history_title), style = MaterialTheme.typography.titleMedium)
                }

                if (state.history.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Security,
                            title = stringResource(R.string.no_backup_history),
                            description = stringResource(R.string.no_backup_history_desc)
                        )
                    }
                } else {
                    items(state.history, key = { it.id }) { h ->
                        val isBn = LocalizationHelper.isCurrentLocaleBengali()
                        val datePattern = LocalDatePattern.current
                        val opLabel = when (h.operationType.uppercase()) {
                            "EXPORT" -> stringResource(R.string.backup_op_export)
                            "RESTORE" -> stringResource(R.string.backup_op_restore)
                            else -> h.operationType
                        }
                        val statusLabel = when (h.status.uppercase()) {
                            "VERIFIED" -> stringResource(R.string.backup_status_verified)
                            "SUCCESS" -> stringResource(R.string.backup_status_success)
                            "FAILED" -> stringResource(R.string.backup_status_failed)
                            else -> h.status
                        }
                        val timestampStr = LocalizationHelper.formatTimestamp(
                            millis = h.createdAt,
                            isBengali = isBn,
                            bengaliNumerals = bengaliNumerals,
                            pattern = datePattern
                        )
                        val kbStr = LocalizationHelper.toDisplayDigits(
                            maxOf(1L, h.sizeBytes / 1024L).toString(),
                            bengaliNumerals
                        )
                        val verStr = LocalizationHelper.toDisplayDigits(
                            h.schemaVersion.toString(),
                            bengaliNumerals
                        )
                        LedgerCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(h.fileName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        timestampStr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "$opLabel • $kbStr KB • v$verStr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        stringResource(R.string.backup_integrity_code, h.checksumSha256.take(16)),
                                        style = MonoTextStyles.Small,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusTag(
                                    text = statusLabel,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportPasswordDialog) {
        var pass1 by remember { mutableStateOf("") }
        var pass2 by remember { mutableStateOf("") }
        val mismatch = pass2.isNotEmpty() && pass1 != pass2
        AlertDialog(
            onDismissRequest = { showExportPasswordDialog = false },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.set_backup_password)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.backup_password_lost_warning),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Text(stringResource(R.string.backup_password_hint), style = MaterialTheme.typography.bodySmall)
                    SecretOutlinedTextField(
                        value = pass1,
                        onValueChange = { pass1 = it },
                        label = stringResource(R.string.backup_password_label),
                        isError = pass1.isNotEmpty() && pass1.length < 6,
                        supportingText = if (pass1.isNotEmpty() && pass1.length < 6) {
                            stringResource(R.string.backup_password_hint)
                        } else null
                    )
                    SecretOutlinedTextField(
                        value = pass2,
                        onValueChange = { pass2 = it },
                        label = stringResource(R.string.confirm_password_label),
                        isError = mismatch,
                        supportingText = if (mismatch) stringResource(R.string.password_mismatch) else null
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        exportPassword = pass1
                        viewModel.setPendingExportPassword(pass1)
                        showExportPasswordDialog = false
                        createBackupLauncher.launch("RentLedger_${DateUtil.todayIso()}.rledger")
                    },
                    enabled = pass1.length >= 6 && pass1 == pass2
                ) {
                    Text(stringResource(R.string.choose_save_location))
                }
            },
            dismissButton = { TextButton(onClick = { showExportPasswordDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    pendingRestoreUri?.let { uri ->
        var restorePass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            properties = FormDialogProperties,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 520.dp),
            title = { Text(stringResource(R.string.decrypt_restore_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.decrypt_restore_desc),
                        style = MaterialTheme.typography.bodySmall
                    )
                    SecretOutlinedTextField(
                        value = restorePass,
                        onValueChange = { restorePass = it },
                        label = stringResource(R.string.backup_password_label)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fileName = resolveDisplayName(context, uri)
                        viewModel.restoreBackup(context, uri, restorePass, fileName)
                        pendingRestoreUri = null
                    },
                    enabled = restorePass.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.verify_and_restore))
                }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "backup.rledger"
}
