package com.personalos.app.ui.screens

import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.AccountKind
import com.personalos.app.data.local.DebtKind
import com.personalos.app.data.local.RepeatRule
import com.personalos.app.data.local.TransactionType
import com.personalos.app.data.local.WalletAccountEntity
import com.personalos.app.data.local.WalletBillEntity
import com.personalos.app.data.local.WalletDebtEntity
import com.personalos.app.data.local.WalletTransactionEntity
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.TrashItemKind
import com.personalos.app.ui.components.AccentGradientCard
import com.personalos.app.ui.components.EmptyStateCard
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.FormModalSheet
import com.personalos.app.ui.components.ScreenTopHeader
import com.personalos.app.ui.components.rememberScreenListPadding
import com.personalos.app.ui.navigation.LocalBottomContentPadding
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.PillShape
import com.personalos.app.ui.theme.TabularTextStyles
import com.personalos.app.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong
import com.personalos.app.ui.components.AppProgressBar


@Composable
internal fun WalletSummaryCard(
    totalNetMinor: Long,
    monthlyIncomeMinor: Long,
    monthlyExpenseMinor: Long,
    receivablesMinor: Long,
    debtsMinor: Long,
    currencyCode: String,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors

    AccentGradientCard {
        Text(
            text = if (isAr) "إجمالي الرصيد الصافي" else "Total Net Balance",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formatWalletCurrency(totalNetMinor, currencyCode, isAr, signed = true),
            style = TabularTextStyles.heroMetric,
            color = if (totalNetMinor >= 0L) semantic.success else semantic.error
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricBox(
                label = if (isAr) "دخل الشهر" else "Month Income",
                value = formatWalletCurrency(monthlyIncomeMinor, currencyCode, isAr, signed = true),
                accentColor = semantic.success,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricBox(
                label = if (isAr) "مصروف الشهر" else "Month Expense",
                value = formatWalletCurrency(-monthlyExpenseMinor, currencyCode, isAr, signed = true),
                accentColor = semantic.error,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricBox(
                label = if (isAr) "لي (مستحقات)" else "Receivables (لي)",
                value = formatWalletCurrency(receivablesMinor, currencyCode, isAr),
                accentColor = semantic.info,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricBox(
                label = if (isAr) "عليّ (ديون)" else "Debts (عليّ)",
                value = formatWalletCurrency(debtsMinor, currencyCode, isAr),
                accentColor = semantic.warning,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun SummaryMetricBox(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = TabularTextStyles.inlineNumeric,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun WalletAccountCard(
    account: WalletAccountEntity,
    isAr: Boolean,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var menuExpanded by remember { mutableStateOf(false) }

    val (kindLabel, icon, tintStart) = when (account.kind) {
        AccountKind.CASH -> Triple(
            if (isAr) "نقدي" else "Cash",
            Icons.Rounded.Payments,
            semantic.successContainer.copy(alpha = 0.35f)
        )
        AccountKind.BANK -> Triple(
            if (isAr) "بنك" else "Bank",
            Icons.Rounded.AccountBalance,
            semantic.infoContainer.copy(alpha = 0.35f)
        )
        AccountKind.MOBILE_WALLET -> Triple(
            if (isAr) "محفظة إلكترونية" else "Mobile Wallet",
            Icons.Rounded.Smartphone,
            semantic.errorContainer.copy(alpha = 0.32f)
        )
        AccountKind.CARD -> Triple(
            if (isAr) "بطاقة" else "Card",
            Icons.Rounded.CreditCard,
            semantic.warningContainer.copy(alpha = 0.32f)
        )
    }

    AccentGradientCard(
        startColor = tintStart,
        endColor = MaterialTheme.colorScheme.surface,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (account.subtitle.isNotBlank()) {
                            Text(
                                text = "• ${account.subtitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = if (isAr) "خيارات" else "Options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text(if (isAr) "تعديل" else "Edit") },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        text = {
                            Text(
                                text = if (isAr) "نقل إلى السلة" else "Move to Trash",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = formatWalletCurrency(account.balanceMinorUnits, account.currencyCode, isAr, signed = true),
            style = TabularTextStyles.cardMetric,
            color = if (account.balanceMinorUnits >= 0L) semantic.success else semantic.error
        )
    }
}

@Composable
internal fun TransactionLedgerCard(
    tx: WalletTransactionEntity,
    accountName: String?,
    isAr: Boolean,
    onRequestDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, color, signedMinor) = when (tx.type) {
        TransactionType.INCOME -> Triple(Icons.Rounded.ArrowDownward, semantic.success, tx.amountMinorUnits)
        TransactionType.EXPENSE -> Triple(Icons.Rounded.ArrowUpward, semantic.error, -tx.amountMinorUnits)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = PillShape,
                    color = color.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${accountName ?: tx.category} • ${BidiUtils.formatFriendlyDate(tx.occurredAtEpochMillis, isAr)}",
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = formatWalletCurrency(
                    amountMinorUnits = signedMinor,
                    currencyCode = tx.currencyCode,
                    isAr = isAr,
                    signed = true
                ),
                style = TabularTextStyles.inlineNumeric,
                color = color
            )

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = if (isAr) "خيارات" else "Options",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        text = {
                            Text(
                                text = if (isAr) "نقل إلى السلة" else "Move to Trash",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun DebtCard(
    debt: WalletDebtEntity,
    isAr: Boolean,
    onSettle: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var menuExpanded by remember { mutableStateOf(false) }
    val sendNotify = com.personalos.app.ui.components.LocalSendToNotifications.current

    val (kindLabel, badgeBg, badgeFg) = if (debt.kind == DebtKind.RECEIVABLE) {
        Triple(if (isAr) "لي" else "Receivable (لي)", semantic.infoContainer, semantic.onInfoContainer)
    } else {
        Triple(if (isAr) "عليّ" else "Debt (عليّ)", semantic.warningContainer, semantic.onWarningContainer)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = debt.personOrEntity,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(shape = PillShape, color = badgeBg) {
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = if (isAr) "خيارات" else "Options",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isAr) "إرسال لمركز الإشعارات" else "Send to Notification Center") },
                            onClick = { menuExpanded = false; sendNotify(com.personalos.app.ui.components.NotifySource("DEBT", debt.id, debt.personOrEntity, debt.dueAtEpochMillis)) }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = if (isAr) "نقل إلى السلة" else "Move to Trash",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            }

            Text(
                text = formatWalletCurrency(debt.amountMinorUnits, debt.currencyCode, isAr),
                style = TabularTextStyles.cardMetric,
                color = if (debt.isSettled) semantic.success else MaterialTheme.colorScheme.onSurface
            )

            AppProgressBar(
                progress = if (debt.isSettled) 1f else 0.25f,
                modifier = Modifier.fillMaxWidth(),
                color = if (debt.isSettled) semantic.success else MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = debt.dueAtEpochMillis?.let {
                        val prefix = if (isAr) "الاستحقاق:" else "Due:"
                        "$prefix ${BidiUtils.formatFriendlyDate(it, isAr)}"
                    } ?: if (isAr) "بدون تاريخ استحقاق" else "No due date",
                    style = TabularTextStyles.compactNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!debt.isSettled && debt.amountMinorUnits > 0L) {
                    FilledTonalButton(
                        onClick = onSettle,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(if (isAr) "تسوية" else "Settle")
                    }
                } else {
                    Surface(shape = PillShape, color = semantic.successContainer) {
                        Text(
                            text = if (isAr) "مُسوّى" else "Settled",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onSuccessContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecurringBillCard(
    bill: WalletBillEntity,
    isAr: Boolean,
    onConfirmPaid: () -> Unit,
    onSnoozeDays: (Int) -> Unit,
    onRequestDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var showSnoozeMenu by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val sendNotify = com.personalos.app.ui.components.LocalSendToNotifications.current
    val now = System.currentTimeMillis()
    val isOverdue = !bill.isPaid && bill.dueAtEpochMillis < now

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverdue) semantic.error.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bill.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (isAr) "الاستحقاق:" else "Due:"} ${BidiUtils.formatFriendlyDate(bill.dueAtEpochMillis, isAr)}",
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = if (isAr) "خيارات" else "Options",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isAr) "إرسال لمركز الإشعارات" else "Send to Notification Center") },
                            onClick = { menuExpanded = false; sendNotify(com.personalos.app.ui.components.NotifySource("BILL", bill.id, bill.title, bill.dueAtEpochMillis)) }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = if (isAr) "نقل إلى السلة" else "Move to Trash",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatWalletCurrency(bill.amountMinorUnits, bill.currencyCode, isAr),
                    style = TabularTextStyles.cardMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = PillShape,
                    color = if (isOverdue) semantic.errorContainer else semantic.infoContainer
                ) {
                    Text(
                        text = if (isOverdue) (if (isAr) "متأخرة" else "Overdue") else (if (isAr) "قادمة" else "Upcoming"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue) semantic.onErrorContainer else semantic.onInfoContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConfirmPaid,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isAr) "تأكيد الدفع" else "Confirm Paid")
                }

                Box {
                    OutlinedButton(
                        onClick = { showSnoozeMenu = true },
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isAr) "تأجيل" else "Snooze")
                    }
                    DropdownMenu(
                        expanded = showSnoozeMenu,
                        onDismissRequest = { showSnoozeMenu = false }
                    ) {
                        listOf(3, 7, 14).forEach { days ->
                            DropdownMenuItem(
                                text = { Text(if (isAr) "+$days أيام" else "+$days days") },
                                onClick = {
                                    showSnoozeMenu = false
                                    onSnoozeDays(days)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
