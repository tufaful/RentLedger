package com.example.feature.reminders

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.SettingsDataStore
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.StatusTag
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.domain.model.ReminderType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onBack: () -> Unit,
    onOpenReceivePayment: () -> Unit = {},
    onOpenBilling: () -> Unit = {},
    onOpenTenants: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settingsStore = remember(context) { SettingsDataStore(context.applicationContext) }
    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    val isBn = settings?.let { it.language == AppLanguage.BENGALI } ?: LocalizationHelper.isCurrentLocaleBengali()
    val bengaliNumerals = settings?.bengaliNumerals ?: isBn
    val datePattern = LocalDatePattern.current

    LaunchedEffect(settings != null, isBn, bengaliNumerals) {
        if (settings != null) {
            viewModel.setLanguagePrefs(isBn, bengaliNumerals)
        }
    }

    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    Scaffold(
        containerColor = ledgerScaffoldContainerColor(),
        snackbarHost = {
            if (state.statusMessage != null) {
                Snackbar(
                    action = { TextButton(onClick = viewModel::clearMessage) { Text(stringResource(R.string.ok_label)) } },
                    modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 12.dp)
                ) {
                    Text(state.statusMessage ?: "")
                }
            }
        },
        topBar = {
            TaskFlowTopBar(
                title = stringResource(R.string.reminders_title),
                subtitle = stringResource(R.string.reminders_subtitle_local),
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                    item {
                        LedgerCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(stringResource(R.string.enable_notifications_title), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.enable_notifications_desc),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.testTag("enable_notifications_button")
                                ) {
                                    Text(stringResource(R.string.allow_notifications))
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            }
                                        } else {
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                        }
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.testTag("open_notification_settings_button")
                                ) {
                                    Text(stringResource(R.string.open_app_settings))
                                }
                            }
                        }
                    }
                }

                item {
                    FilledTonalButton(
                        onClick = viewModel::refreshReminders,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().testTag("refresh_reminders_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.check_overdue_alerts))
                    }
                }

                val pending = state.reminders.filter { !it.isCompleted && !it.isDismissed }
                if (pending.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.NotificationsActive,
                            title = stringResource(R.string.no_active_reminders),
                            description = stringResource(R.string.no_reminders_desc)
                        )
                    }
                } else {
                    items(pending, key = { it.id }) { rem ->
                        val openAction: () -> Unit = when (rem.reminderType) {
                            ReminderType.DUE, ReminderType.PAYMENT -> onOpenReceivePayment
                            ReminderType.MONTHLY_RENT, ReminderType.UTILITY_BILL -> onOpenBilling
                            ReminderType.AGREEMENT_EXPIRY -> onOpenTenants
                        }
                        LedgerCard(onClick = openAction) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rem.title, style = MaterialTheme.typography.titleMedium)
                                    Text(rem.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        stringResource(
                                            R.string.target_date_info,
                                            DateUtil.formatDisplayDate(rem.targetDateIso, pattern = datePattern, isBengali = isBn, bengaliNumerals = bengaliNumerals)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusTag(
                                    text = LocalizationHelper.reminderTypeLabel(rem.reminderType),
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = openAction,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.testTag("open_reminder_${rem.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.open_reminder_action), maxLines = 1)
                                }
                                Button(
                                    onClick = { viewModel.markCompleted(rem.id) },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.mark_done), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.dismiss(rem.id) },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(stringResource(R.string.dismiss), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
