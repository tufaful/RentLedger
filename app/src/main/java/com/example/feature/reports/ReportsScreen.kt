package com.example.feature.reports

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LoadingStateView
import com.example.core.designsystem.MonoTextStyles
import com.example.core.designsystem.TaskFlowTopBar
import com.example.core.designsystem.ledgerScaffoldContainerColor
import com.example.core.export.ExportFormat

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    initialPropertyId: String? = null,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(initialPropertyId) {
        if (!initialPropertyId.isNullOrBlank()) {
            viewModel.selectProperty(initialPropertyId)
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(state.lastExportedFile?.second?.mimeType ?: "*/*")
    ) { uri ->
        if (uri != null) {
            viewModel.saveExportedToUri(context, uri)
        }
    }

    Scaffold(
        containerColor = ledgerScaffoldContainerColor(),
        snackbarHost = {
            if (state.errorMessage != null || state.statusMessage != null) {
                Snackbar(
                    action = { TextButton(onClick = viewModel::clearMessages) { Text(stringResource(R.string.ok_label)) } },
                    modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 12.dp)
                ) {
                    val displayMsg = state.errorMessage?.let {
                        com.example.core.common.ErrorMessageFormatter.format(it, state.isBengali, state.bengaliNumerals)
                    } ?: state.statusMessage ?: ""
                    Text(displayMsg)
                }
            }
        },
        topBar = {
            TaskFlowTopBar(
                title = stringResource(R.string.financial_reports_title),
                subtitle = stringResource(R.string.reports_subtitle),
                onBack = onBack
            )
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingStateView(modifier = Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }

        val isBn = state.isBengali
        val bnDigits = state.bengaliNumerals
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.SectionGap)
            ) {
                item {
                    val reportCount = LocalizationHelper.toDisplayDigits(ReportType.entries.size.toString(), bnDigits)
                    Text("${stringResource(R.string.select_report)} ($reportCount)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReportType.entries.forEach { rType ->
                            FilterChip(
                                selected = state.selectedReport == rType,
                                onClick = { viewModel.selectReport(rType) },
                                label = { Text(rType.localizedTitle(isBn)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("report_chip_${rType.name.lowercase()}")
                            )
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
                    LedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = viewModel::previousMonth) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_month))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text(state.reportData.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    state.reportData.subtitle.ifBlank {
                                        DateUtil.formatMonthYear(state.selectedMonth, isBengali = isBn, bengaliNumerals = bnDigits)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = viewModel::nextMonth,
                                enabled = state.selectedMonth < DateUtil.currentYearMonth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next_month))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.exportReport(ExportFormat.PDF) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f).testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.export_pdf))
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportReport(ExportFormat.CSV) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f).testTag("export_csv_button")
                            ) {
                                Text(stringResource(R.string.export_csv))
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportReport(ExportFormat.XLSX) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f).testTag("export_xlsx_button")
                            ) {
                                Text(stringResource(R.string.export_xlsx))
                            }
                        }

                        state.lastExportedFile?.let { (file, fmt) ->
                            val shareTitle = stringResource(R.string.share_chooser_title, file.name)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { saveLauncher.launch(file.name) },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f).testTag("save_report_button")
                                ) {
                                    Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.save_to_device))
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = fmt.mimeType
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, shareTitle))
                                        }.onFailure { err ->
                                            viewModel.showError(
                                                err.message ?: LocalizationHelper.localizedMsg(
                                                    "Could not open share menu.",
                                                    "শেয়ার মেনু খোলা যায়নি।",
                                                    isBn
                                                )
                                            )
                                        }
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.weight(1f).testTag("share_report_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.share_report, fmt.extension.uppercase()))
                                }
                            }
                        }
                    }
                }

                if (state.reportData.rows.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.TableChart,
                            title = stringResource(R.string.no_records_for_report),
                            description = stringResource(R.string.no_records_for_report_desc)
                        )
                    }
                } else {
                    item {
                        LedgerCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)) {
                                    state.reportData.headers.forEach { header ->
                                        Text(
                                            text = header,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.width(120.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                state.reportData.rows.forEachIndexed { idx, row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell,
                                                style = MonoTextStyles.Small,
                                                modifier = Modifier.width(120.dp)
                                            )
                                        }
                                    }
                                    if (idx < state.reportData.rows.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.reportData.footerSummary.isNotEmpty()) {
                    item {
                        LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            state.reportData.footerSummary.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(k, style = MaterialTheme.typography.labelLarge)
                                    Text(v, style = MonoTextStyles.Medium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
