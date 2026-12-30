package com.example.core.designsystem

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.common.DateUtil
import com.example.core.common.ErrorMessageFormatter
import com.example.core.common.LocalizationHelper
import com.example.core.common.MoneyFormatter
import com.example.core.export.ReportExportEngine
import com.example.domain.model.TransactionVoucher
import com.example.domain.model.VoucherDirection
import kotlinx.coroutines.launch

@Composable
fun TransactionVoucherModal(
    voucher: TransactionVoucher,
    exportEngine: ReportExportEngine,
    isBengali: Boolean,
    bengaliNumerals: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var feedbackMessage by remember(voucher.journalEntryId) { mutableStateOf<String?>(null) }
    var isBusy by remember(voucher.journalEntryId) { mutableStateOf(false) }

    val copiedMsg = stringResource(R.string.copied_to_clipboard)
    val savedMsg = stringResource(R.string.pdf_saved_success)
    val pdfSaveFailedMsg = stringResource(R.string.voucher_pdf_save_failed)
    val shareFailedMsg = stringResource(R.string.voucher_share_failed)
    val pdfShareFailedMsg = stringResource(R.string.voucher_pdf_share_failed)
    val voucherTitle = if (isBengali) voucher.titleBn else voucher.titleEn

    val safeDocName = remember(voucher.documentNumber) {
        voucher.documentNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        if (targetUri != null) {
            scope.launch {
                isBusy = true
                runCatching {
                    val tempFile = exportEngine.exportVoucherPdf(
                        voucher = voucher,
                        isBengali = isBengali,
                        bengaliNumerals = bengaliNumerals
                    )
                    exportEngine.saveFileToUri(tempFile, targetUri)
                }.onSuccess {
                    feedbackMessage = savedMsg
                }.onFailure { err ->
                    feedbackMessage = ErrorMessageFormatter.format(
                        err.message ?: pdfSaveFailedMsg,
                        isBengali,
                        bengaliNumerals
                    )
                }
                isBusy = false
            }
        }
    }

    val accentBg = when {
        voucher.isReversed || voucher.isReversalEntry || voucher.direction == VoucherDirection.OUTFLOW ->
            MaterialTheme.colorScheme.errorContainer
        voucher.direction == VoucherDirection.INFLOW ->
            MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val accentFg = when {
        voucher.isReversed || voucher.isReversalEntry || voucher.direction == VoucherDirection.OUTFLOW ->
            MaterialTheme.colorScheme.onErrorContainer
        voucher.direction == VoucherDirection.INFLOW ->
            MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val amountColor = when {
        voucher.direction == VoucherDirection.INFLOW -> MaterialTheme.colorScheme.tertiary
        voucher.direction == VoucherDirection.OUTFLOW -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 540.dp)
            .testTag("transaction_voucher_modal"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (voucher.direction) {
                                VoucherDirection.INFLOW -> Icons.Filled.ArrowDownward
                                VoucherDirection.OUTFLOW -> Icons.Filled.ArrowUpward
                                VoucherDirection.NEUTRAL -> Icons.AutoMirrored.Filled.ReceiptLong
                            },
                            contentDescription = null,
                            tint = accentFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBengali) voucher.titleBn else voucher.titleEn,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = voucher.documentNumber,
                            style = MonoTextStyles.Small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("voucher_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Amount & Status Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateUtil.formatDisplayDate(
                                    isoDate = voucher.transactionDateIso,
                                    pattern = LocalDatePattern.current,
                                    isBengali = isBengali,
                                    bengaliNumerals = bengaliNumerals
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val localizedStatus = when (voucher.statusLabel.uppercase()) {
                                "POSTED" -> stringResource(R.string.status_posted)
                                "REVERSED" -> stringResource(R.string.status_reversed)
                                "REVERSAL" -> stringResource(R.string.status_reversal)
                                "DRAFT" -> stringResource(R.string.status_draft)
                                else -> voucher.statusLabel
                            }
                            StatusTag(
                                text = localizedStatus,
                                containerColor = accentBg,
                                contentColor = accentFg
                            )
                        }
                        MoneyText(
                            formatted = MoneyFormatter.formatBdt(
                                amountPoisha = voucher.amountPoisha,
                                showSign = voucher.direction == VoucherDirection.INFLOW,
                                bengaliNumerals = bengaliNumerals
                            ),
                            style = MonoTextStyles.Large,
                            color = amountColor,
                            modifier = Modifier.testTag("voucher_hero_amount")
                        )
                        if (voucher.description.isNotBlank()) {
                            Text(
                                text = voucher.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Business & Party Metadata
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.transaction_details),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        VoucherKeyValueRow(
                            label = stringResource(R.string.voucher_landlord_business),
                            value = voucher.ownerBusinessName
                        )
                        voucher.tenantName?.let { t ->
                            val value = voucher.tenantMobile?.takeIf { it.isNotBlank() }?.let { "$t ($it)" } ?: t
                            VoucherKeyValueRow(
                                label = stringResource(R.string.voucher_tenant),
                                value = value
                            )
                        }
                        voucher.propertyName?.let { p ->
                            VoucherKeyValueRow(
                                label = stringResource(R.string.voucher_property),
                                value = p
                            )
                        }
                        voucher.unitNumber?.let { u ->
                            VoucherKeyValueRow(
                                label = stringResource(R.string.voucher_unit),
                                value = u
                            )
                        }
                        voucher.paymentMethod?.let { m ->
                            VoucherKeyValueRow(
                                label = stringResource(R.string.voucher_payment_method),
                                value = LocalizationHelper.paymentMethodLabel(m, isBengali)
                            )
                        }
                        voucher.referenceNumber?.let { ref ->
                            VoucherKeyValueRow(
                                label = stringResource(R.string.voucher_reference),
                                value = ref
                            )
                        }
                        voucher.metadataRows.forEach { row ->
                            VoucherKeyValueRow(
                                label = if (isBengali) row.labelBn else row.labelEn,
                                value = row.value
                            )
                        }
                        voucher.notes?.let { n ->
                            VoucherKeyValueRow(
                                label = stringResource(R.string.voucher_notes),
                                value = n
                            )
                        }
                    }
                }

                // Itemized Breakdown
                if (voucher.breakdownRows.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.itemized_breakdown),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            voucher.breakdownRows.forEach { row ->
                                VoucherKeyValueRow(
                                    label = if (isBengali) row.labelBn else row.labelEn,
                                    value = row.value
                                )
                            }
                        }
                    }
                }

                // Double-Entry Accounting Breakdown (Dr / Cr)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voucher_double_entry_card"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.double_entry_breakdown),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (voucher.isBalanced) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.balanced_verified),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.voucher_internal_audit_note, voucher.entryNumber),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.voucher_account_col),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1.3f)
                            )
                            Text(
                                text = stringResource(R.string.debit_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.7f)
                            )
                            Text(
                                text = stringResource(R.string.credit_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        voucher.journalLines.forEach { jl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${jl.accountCode} ${LocalizationHelper.accountName(jl.accountCode, jl.accountName, isBengali)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.3f)
                                )
                                Text(
                                    text = if (jl.debitPoisha > 0L) {
                                        MoneyFormatter.formatBdt(jl.debitPoisha, bengaliNumerals = bengaliNumerals)
                                    } else {
                                        "-"
                                    },
                                    style = MonoTextStyles.Small,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.7f)
                                )
                                Text(
                                    text = if (jl.creditPoisha > 0L) {
                                        MoneyFormatter.formatBdt(jl.creditPoisha, bengaliNumerals = bengaliNumerals)
                                    } else {
                                        "-"
                                    },
                                    style = MonoTextStyles.Small,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 1,
                                    modifier = Modifier.weight(0.7f)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.voucher_total_label),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1.3f)
                            )
                            Text(
                                text = MoneyFormatter.formatBdt(voucher.totalDebitPoisha, bengaliNumerals = bengaliNumerals),
                                style = MonoTextStyles.Small.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(0.7f)
                            )
                            Text(
                                text = MoneyFormatter.formatBdt(voucher.totalCreditPoisha, bengaliNumerals = bengaliNumerals),
                                style = MonoTextStyles.Small.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }

                feedbackMessage?.let { msg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Share & Export Action Buttons (all >= 48.dp touch targets via standard Material Buttons)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val text = exportEngine.buildVoucherShareText(
                                    voucher = voucher,
                                    isBengali = isBengali,
                                    bengaliNumerals = bengaliNumerals
                                )
                                runCatching {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "${voucher.documentNumber} - $voucherTitle")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, voucher.documentNumber))
                                }.onFailure { err ->
                                    feedbackMessage = ErrorMessageFormatter.format(
                                        err.message ?: shareFailedMsg,
                                        isBengali,
                                        bengaliNumerals
                                    )
                                }
                            },
                            enabled = !isBusy,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voucher_share_text_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.share_text),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching {
                                        val file = exportEngine.exportVoucherPdf(
                                            voucher = voucher,
                                            isBengali = isBengali,
                                            bengaliNumerals = bengaliNumerals
                                        )
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, file.name)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, file.name))
                                    }.onFailure { err ->
                                        feedbackMessage = ErrorMessageFormatter.format(
                                            err.message ?: pdfShareFailedMsg,
                                            isBengali,
                                            bengaliNumerals
                                        )
                                    }
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voucher_share_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.share_pdf),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                savePdfLauncher.launch("RentLedger_${safeDocName}.pdf")
                            },
                            enabled = !isBusy,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voucher_save_pdf_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.save_pdf),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val text = exportEngine.buildVoucherShareText(
                                    voucher = voucher,
                                    isBengali = isBengali,
                                    bengaliNumerals = bengaliNumerals
                                )
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("RentLedger Voucher", text))
                                feedbackMessage = copiedMsg
                            },
                            enabled = !isBusy,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voucher_copy_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.copy_summary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.testTag("voucher_done_button")
            ) {
                Text(stringResource(R.string.done))
            }
        }
    )
}

@Composable
private fun VoucherKeyValueRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.1f)
        )
    }
}
