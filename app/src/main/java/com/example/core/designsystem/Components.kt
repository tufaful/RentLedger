package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun LedgerCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.CardPadding),
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalLedgerStyle.current
    val shape = MaterialTheme.shapes.medium
    val isDefaultContainer = containerColor == MaterialTheme.colorScheme.surfaceContainerLowest
    val border = if (style.isClassicIos) {
        BorderStroke(0.75.dp, style.cardBorder)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val elevation = if (style.isClassicIos) style.cardElevation else 0.dp
    val surfaceColor = if (style.isClassicIos && isDefaultContainer) style.cardBottom else containerColor
    val innerModifier = Modifier
        .glossyCardBackground(fallbackColor = containerColor, useOverride = !isDefaultContainer)
        .padding(contentPadding)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = surfaceColor,
            border = border,
            shadowElevation = elevation
        ) {
            Column(modifier = innerModifier, content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = surfaceColor,
            border = border,
            shadowElevation = elevation
        ) {
            Column(modifier = innerModifier, content = content)
        }
    }
}

@Composable
fun StatusTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val style = LocalLedgerStyle.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        border = if (style.isClassicIos) BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.20f)) else null,
        shadowElevation = if (style.isClassicIos) 2.dp else 0.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .then(if (style.isClassicIos) Modifier.glossyBadgeSheen() else Modifier)
                .padding(horizontal = 7.dp, vertical = 2.5.dp)
        )
    }
}

@Composable
fun MoneyText(
    formatted: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MonoTextStyles.Medium,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = formatted,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentLedgerShellTopBar(
    hasUnreadReminders: Boolean,
    onNotificationsClick: () -> Unit,
    onCollectClick: () -> Unit,
    onExpenseClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val style = LocalLedgerStyle.current
    val contentTint = if (style.isClassicIos) style.topBarContent else MaterialTheme.colorScheme.onSurface
    val lockTint = if (style.isClassicIos) Color(0xFFB7F0BE) else MaterialTheme.colorScheme.tertiary
    val expenseTint = if (style.isClassicIos) Color(0xFFFFD1CE) else MaterialTheme.colorScheme.error
    val dividerColor = if (style.isClassicIos) style.topBarDivider else MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth().glossyTopBarBackground()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(if (style.isClassicIos) 8.dp else 7.dp))
                            .background(
                                if (style.isClassicIos) {
                                    Brush.verticalGradient(
                                        colors = listOf(Color.White.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.22f))
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.primaryContainer
                                        )
                                    )
                                }
                            )
                            .then(
                                if (style.isClassicIos) {
                                    Modifier.border(0.75.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = if (style.isClassicIos) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = if (style.isClassicIos) {
                                MaterialTheme.typography.titleMedium.copy(
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        offset = Offset(0f, -1.5f),
                                        blurRadius = 2f
                                    )
                                )
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.offline_encrypted),
                            tint = lockTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.testTag("top_notifications_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = stringResource(R.string.due_reminders),
                            tint = contentTint,
                            modifier = Modifier.size(22.dp)
                        )
                        if (hasUnreadReminders) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.error)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onExpenseClick,
                    modifier = Modifier.testTag("top_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RequestQuote,
                        contentDescription = stringResource(R.string.add_expense),
                        tint = expenseTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (style.isClassicIos) {
                    val btnShape = MaterialTheme.shapes.small
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 48.dp)
                            .clip(btnShape)
                            .clickable(onClick = onCollectClick)
                            .testTag("top_collect_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(btnShape)
                                .glossyButtonBackground()
                                .border(0.75.dp, style.buttonBorder, btnShape)
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = stringResource(R.string.collect),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.5f),
                                        offset = Offset(0f, -1f),
                                        blurRadius = 1.5f
                                    )
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onCollectClick,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("top_collect_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = stringResource(R.string.collect),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        )
        HorizontalDivider(thickness = style.dividerThickness, color = dividerColor)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskFlowTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    val style = LocalLedgerStyle.current
    val contentTint = if (style.isClassicIos) style.topBarContent else MaterialTheme.colorScheme.onSurface
    val subContentTint = if (style.isClassicIos) style.topBarSubContent else MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = if (style.isClassicIos) style.topBarDivider else MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxWidth().glossyTopBarBackground()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("task_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = contentTint
                    )
                }
            },
            title = {
                Column {
                    Text(
                        text = title,
                        style = if (style.isClassicIos) {
                            MaterialTheme.typography.titleLarge.copy(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    offset = Offset(0f, -1.5f),
                                    blurRadius = 2f
                                )
                            )
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        color = contentTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = if (style.isClassicIos) {
                                MaterialTheme.typography.bodySmall.copy(
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.4f),
                                        offset = Offset(0f, -1f),
                                        blurRadius = 1.5f
                                    )
                                )
                            } else {
                                MaterialTheme.typography.bodySmall
                            },
                            color = subContentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            actions = {
                if (trailingBadge != null) {
                    Box(modifier = Modifier.padding(end = 16.dp)) {
                        trailingBadge()
                    }
                }
            }
        )
        HorizontalDivider(thickness = style.dividerThickness, color = dividerColor)
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val style = LocalLedgerStyle.current
    LedgerCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .then(if (style.isClassicIos) Modifier.glossyBadgeSheen() else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("empty_state_action")
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun LoadingStateView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String = stringResource(R.string.cancel),
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_dismiss_button")
            ) {
                Text(dismissLabel)
            }
        }
    )
}
