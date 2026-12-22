package com.example.feature.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.AppSpacing
import com.example.core.designsystem.LedgerCard
import com.example.core.designsystem.LocalLedgerStyle
import com.example.core.designsystem.glossyBadgeSheen

@Composable
fun MoreScreen(
    onOpenBilling: () -> Unit,
    onOpenDeposits: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("more_list"),
        contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.ScreenVertical),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.RowGap)
    ) {
        item {
            Text(
                text = stringResource(R.string.operations_settings),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.more_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            MoreMenuRow(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = stringResource(R.string.monthly_rent_utility_billing),
                subtitle = stringResource(R.string.monthly_billing_desc),
                tag = "more_billing_item",
                onClick = onOpenBilling
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Filled.VerifiedUser,
                title = stringResource(R.string.security_deposits),
                subtitle = stringResource(R.string.security_deposits_desc),
                tag = "more_deposits_item",
                onClick = onOpenDeposits
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Filled.RequestQuote,
                title = stringResource(R.string.property_expenses),
                subtitle = stringResource(R.string.property_expenses_desc),
                tag = "more_expenses_item",
                onClick = onOpenExpenses
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Filled.Assessment,
                title = stringResource(R.string.financial_reports_15),
                subtitle = stringResource(R.string.financial_reports_desc),
                tag = "more_reports_item",
                onClick = onOpenReports
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Filled.NotificationsActive,
                title = stringResource(R.string.reminders_due_alerts),
                subtitle = stringResource(R.string.reminders_desc),
                tag = "more_reminders_item",
                onClick = onOpenReminders
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Filled.CloudDownload,
                title = stringResource(R.string.encrypted_backup_restore),
                subtitle = stringResource(R.string.backup_desc),
                tag = "more_backup_item",
                onClick = onOpenBackup
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Filled.Settings,
                title = stringResource(R.string.settings_language_security),
                subtitle = stringResource(R.string.settings_desc),
                tag = "more_settings_item",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    val style = LocalLedgerStyle.current
    LedgerCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = AppSpacing.CardPadding, vertical = AppSpacing.CompactCardPadding),
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (style.isClassicIos) {
                val badgeShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(badgeShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(style.buttonGlossTop, style.buttonGlossBottom)
                            )
                        )
                        .glossyBadgeSheen()
                        .border(0.75.dp, style.buttonBorder, badgeShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
