package com.personalos.app.ui.screens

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

enum class WalletSectionTab { ACCOUNTS, TRANSACTIONS, DEBTS, BILLS }

private data class PendingWalletDelete(
    val title: String,
    val kind: TrashItemKind,
    val id: String,
    val onConfirm: () -> Unit
)

@Composable
fun WalletScreen(
    viewModel: MainViewModel,
    onShowUndoSnackbar: suspend (label: String, onUndo: () -> Unit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val accounts by viewModel.walletAccountsFlow.collectAsStateWithLifecycle()
    val transactions by viewModel.walletTransactionsFlow.collectAsStateWithLifecycle()
    val debts by viewModel.walletDebtsFlow.collectAsStateWithLifecycle()
    val bills by viewModel.walletBillsFlow.collectAsStateWithLifecycle()
    val accountsTotalMinor by viewModel.walletBalanceFlow.collectAsStateWithLifecycle()

    val isAr = settings.language == AppLanguage.ARABIC
    val currencyCode = settings.currencyCode
    val fabBottomPadding = LocalBottomContentPadding.current.calculateBottomPadding()

    var activeTab by remember { mutableStateOf(WalletSectionTab.ACCOUNTS) }
    var txFilter by remember { mutableStateOf<TransactionType?>(null) }
    var debtFilter by remember { mutableStateOf<DebtKind?>(null) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<WalletAccountEntity?>(null) }
    var showTxSheet by remember { mutableStateOf(false) }
    var showDebtSheet by remember { mutableStateOf(false) }
    var settlingDebt by remember { mutableStateOf<WalletDebtEntity?>(null) }
    var showBillSheet by remember { mutableStateOf(false) }
    var payingBill by remember { mutableStateOf<WalletBillEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingWalletDelete?>(null) }

    val currentYm = remember { YearMonth.now(ZoneId.systemDefault()) }
    val monthlyIncome = transactions
        .filter { it.type == TransactionType.INCOME && isInMonth(it.occurredAtEpochMillis, currentYm) }
        .sumOf { it.amountMinorUnits }
    val monthlyExpenses = transactions
        .filter { it.type == TransactionType.EXPENSE && isInMonth(it.occurredAtEpochMillis, currentYm) }
        .sumOf { it.amountMinorUnits }
    val totalReceivables = debts
        .filter { it.kind == DebtKind.RECEIVABLE && !it.isSettled }
        .sumOf { it.amountMinorUnits }
    val totalDebts = debts
        .filter { it.kind == DebtKind.PAYABLE && !it.isSettled }
        .sumOf { it.amountMinorUnits }

    fun triggerSoftDeleteWithUndo(target: PendingWalletDelete) {
        target.onConfirm()
        coroutineScope.launch {
            onShowUndoSnackbar(target.title) {
                viewModel.restoreFromTrash(target.kind, target.id)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                title = if (isAr) "المحفظة" else "Wallet",
                subtitle = if (isAr) "الحسابات والمعاملات والديون والفواتير" else "Wallets, ledger, debts & recurring bills"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = rememberScreenListPadding(hasFab = true),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    WalletSummaryCard(
                        totalNetMinor = accountsTotalMinor,
                        monthlyIncomeMinor = monthlyIncome,
                        monthlyExpenseMinor = monthlyExpenses,
                        receivablesMinor = totalReceivables,
                        debtsMinor = totalDebts,
                        currencyCode = currencyCode,
                        isAr = isAr
                    )
                }

                item {
                    FilterChipRow(
                        items = WalletSectionTab.entries,
                        selected = activeTab,
                        labelFor = { tab ->
                            when (tab) {
                                WalletSectionTab.ACCOUNTS -> if (isAr) "الحسابات (${accounts.size})" else "Wallets (${accounts.size})"
                                WalletSectionTab.TRANSACTIONS -> if (isAr) "المعاملات (${transactions.size})" else "Transactions (${transactions.size})"
                                WalletSectionTab.DEBTS -> if (isAr) "الديون (${debts.size})" else "Debts (${debts.size})"
                                WalletSectionTab.BILLS -> if (isAr) "الفواتير (${bills.size})" else "Bills (${bills.size})"
                            }
                        },
                        onSelect = { activeTab = it }
                    )
                }

                when (activeTab) {
                    WalletSectionTab.ACCOUNTS -> {
                        if (accounts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    title = if (isAr) "لا توجد محافظ بعد" else "No Wallets Added",
                                    description = if (isAr) {
                                        "أضف محفظتك النقدية أو البنك أو فودافون كاش أو البطاقة."
                                    } else {
                                        "Add your Cash, Bank, Mobile Wallet, or Card accounts to track balances."
                                    },
                                    actionLabel = if (isAr) "إضافة محفظة" else "Add Wallet",
                                    onAction = {
                                        editingAccount = null
                                        showAccountSheet = true
                                    }
                                )
                            }
                        } else {
                            items(accounts, key = { it.id }) { account ->
                                WalletAccountCard(
                                    account = account,
                                    isAr = isAr,
                                    onEdit = {
                                        editingAccount = account
                                        showAccountSheet = true
                                    },
                                    onRequestDelete = {
                                        pendingDelete = PendingWalletDelete(
                                            title = account.name,
                                            kind = TrashItemKind.WALLET_ACCOUNT,
                                            id = account.id,
                                            onConfirm = { viewModel.deleteWalletAccount(account) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    WalletSectionTab.TRANSACTIONS -> {
                        item {
                            FilterChipRow(
                                items = listOf<TransactionType?>(null) + TransactionType.entries,
                                selected = txFilter,
                                labelFor = { type ->
                                    when (type) {
                                        null -> if (isAr) "الكل" else "All"
                                        TransactionType.INCOME -> if (isAr) "دخل" else "Income"
                                        TransactionType.EXPENSE -> if (isAr) "مصروف" else "Expense"
                                    }
                                },
                                onSelect = { txFilter = it }
                            )
                        }
                        val visibleTxs = if (txFilter == null) transactions else transactions.filter { it.type == txFilter }
                        if (visibleTxs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.SwapHoriz,
                                    title = if (isAr) "لا توجد معاملات" else "No Transactions Yet",
                                    description = if (isAr) {
                                        "سجّل دخلاً أو مصروفاً لتحديث الأرصدة تلقائياً في قاعدة البيانات."
                                    } else {
                                        "Log income or expenses with automatic persistent balance updates."
                                    },
                                    actionLabel = if (isAr) "إضافة معاملة" else "Add Transaction",
                                    onAction = { showTxSheet = true }
                                )
                            }
                        } else {
                            items(visibleTxs, key = { it.id }) { tx ->
                                val accountName = accounts.firstOrNull { it.id == tx.accountId }?.name
                                TransactionLedgerCard(
                                    tx = tx,
                                    accountName = accountName,
                                    isAr = isAr,
                                    onRequestDelete = {
                                        pendingDelete = PendingWalletDelete(
                                            title = tx.title,
                                            kind = TrashItemKind.WALLET_TX,
                                            id = tx.id,
                                            onConfirm = { viewModel.deleteWalletTransaction(tx) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    WalletSectionTab.DEBTS -> {
                        item {
                            FilterChipRow(
                                items = listOf<DebtKind?>(null, DebtKind.RECEIVABLE, DebtKind.PAYABLE),
                                selected = debtFilter,
                                labelFor = { kind ->
                                    when (kind) {
                                        null -> if (isAr) "الكل" else "All"
                                        DebtKind.RECEIVABLE -> if (isAr) "لي (مستحقات)" else "Receivables (لي)"
                                        DebtKind.PAYABLE -> if (isAr) "عليّ (ديون)" else "Debts (عليّ)"
                                    }
                                },
                                onSelect = { debtFilter = it }
                            )
                        }
                        val visibleDebts = if (debtFilter == null) debts else debts.filter { it.kind == debtFilter }
                        if (visibleDebts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Person,
                                    title = if (isAr) "لا توجد ديون أو مستحقات" else "No Debts or Receivables",
                                    description = if (isAr) {
                                        "تابع ما لك وما عليك مع تاريخ الاستحقاق والتسوية السريعة."
                                    } else {
                                        "Track amounts owed to you and by you with quick settlement."
                                    },
                                    actionLabel = if (isAr) "إضافة سجل" else "Add Entry",
                                    onAction = { showDebtSheet = true }
                                )
                            }
                        } else {
                            items(visibleDebts, key = { it.id }) { debt ->
                                DebtCard(
                                    debt = debt,
                                    isAr = isAr,
                                    onSettle = { settlingDebt = debt },
                                    onRequestDelete = {
                                        pendingDelete = PendingWalletDelete(
                                            title = debt.personOrEntity,
                                            kind = TrashItemKind.WALLET_DEBT,
                                            id = debt.id,
                                            onConfirm = { viewModel.deleteWalletDebt(debt) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    WalletSectionTab.BILLS -> {
                        if (bills.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Repeat,
                                    title = if (isAr) "لا توجد فواتير شهرية" else "No Recurring Bills",
                                    description = if (isAr) {
                                        "أضف فواتيرك الدورية لمتابعة الاستحقاق وتأكيد الدفع من أي محفظة."
                                    } else {
                                        "Track recurring bills with reminders and one-tap Confirm Paid."
                                    },
                                    actionLabel = if (isAr) "إضافة فاتورة" else "Add Monthly Bill",
                                    onAction = { showBillSheet = true }
                                )
                            }
                        } else {
                            items(bills, key = { it.id }) { bill ->
                                RecurringBillCard(
                                    bill = bill,
                                    isAr = isAr,
                                    onConfirmPaid = { payingBill = bill },
                                    onSnoozeDays = { days ->
                                        val nextDue = bill.dueAtEpochMillis + TimeUnit.DAYS.toMillis(days.toLong())
                                        viewModel.saveWalletBill(
                                            existing = bill,
                                            title = bill.title,
                                            amountMinorUnits = bill.amountMinorUnits,
                                            currencyCode = bill.currencyCode,
                                            dueAtEpochMillis = nextDue,
                                            repeatRule = bill.repeatRule,
                                            isPaid = false
                                        )
                                    },
                                    onRequestDelete = {
                                        pendingDelete = PendingWalletDelete(
                                            title = bill.title,
                                            kind = TrashItemKind.WALLET_BILL,
                                            id = bill.id,
                                            onConfirm = { viewModel.deleteWalletBill(bill) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                when (activeTab) {
                    WalletSectionTab.ACCOUNTS -> {
                        editingAccount = null
                        showAccountSheet = true
                    }
                    WalletSectionTab.TRANSACTIONS -> showTxSheet = true
                    WalletSectionTab.DEBTS -> showDebtSheet = true
                    WalletSectionTab.BILLS -> showBillSheet = true
                }
            },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (isAr) "إضافة" else "Add"
            )
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(if (isAr) "نقل إلى سلة المهملات؟" else "Move to Trash?") },
            text = {
                Text(
                    if (isAr) {
                        "سيتم نقل \"${target.title}\" إلى سلة المهملات ويمكنك استعادته خلال 30 يوماً."
                    } else {
                        "\"${target.title}\" will be moved to Trash and can be restored within 30 days."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        triggerSoftDeleteWithUndo(target)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isAr) "نقل للسلة" else "Move to Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showAccountSheet) {
        AccountEditorSheet(
            existing = editingAccount,
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { showAccountSheet = false },
            onSave = { name, kind, balanceMinor, subtitle ->
                viewModel.saveWalletAccount(
                    existing = editingAccount,
                    name = name,
                    subtitle = subtitle,
                    kind = kind,
                    balanceMinorUnits = balanceMinor,
                    currencyCode = editingAccount?.currencyCode ?: currencyCode
                )
                showAccountSheet = false
            }
        )
    }

    if (showTxSheet) {
        TransactionEditorSheet(
            accounts = accounts,
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { showTxSheet = false },
            onSave = { title, type, amountMinor, category, accountId, note ->
                viewModel.saveWalletTransaction(
                    existing = null,
                    title = title,
                    amountMinorUnits = amountMinor,
                    currencyCode = currencyCode,
                    type = type,
                    category = category,
                    accountId = accountId,
                    note = note
                )
                showTxSheet = false
            }
        )
    }

    if (showDebtSheet) {
        DebtEditorSheet(
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { showDebtSheet = false },
            onSave = { person, kind, totalMinor, dueDays, note ->
                val dueMillis = dueDays?.let {
                    System.currentTimeMillis() + TimeUnit.DAYS.toMillis(it.toLong())
                }
                viewModel.saveWalletDebt(
                    existing = null,
                    person = person,
                    amountMinorUnits = totalMinor,
                    currencyCode = currencyCode,
                    kind = kind,
                    dueAtEpochMillis = dueMillis,
                    isSettled = false,
                    note = note
                )
                showDebtSheet = false
            }
        )
    }

    settlingDebt?.let { debt ->
        SettleDebtSheet(
            debt = debt,
            accounts = accounts,
            isAr = isAr,
            onDismiss = { settlingDebt = null },
            onConfirmSettle = { settleMinor, walletId ->
                val remainingAfter = (debt.amountMinorUnits - settleMinor).coerceAtLeast(0L)
                viewModel.saveWalletDebt(
                    existing = debt,
                    person = debt.personOrEntity,
                    amountMinorUnits = remainingAfter,
                    currencyCode = debt.currencyCode,
                    kind = debt.kind,
                    dueAtEpochMillis = debt.dueAtEpochMillis,
                    isSettled = remainingAfter == 0L,
                    note = debt.note
                )
                val txType = if (debt.kind == DebtKind.RECEIVABLE) TransactionType.INCOME else TransactionType.EXPENSE
                val title = if (isAr) "تسوية: ${debt.personOrEntity}" else "Settlement: ${debt.personOrEntity}"
                viewModel.saveWalletTransaction(
                    existing = null,
                    title = title,
                    amountMinorUnits = settleMinor,
                    currencyCode = debt.currencyCode,
                    type = txType,
                    category = if (isAr) "تسوية دين" else "Settlement",
                    accountId = walletId,
                    note = ""
                )
                settlingDebt = null
            }
        )
    }

    if (showBillSheet) {
        RecurringBillEditorSheet(
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { showBillSheet = false },
            onSave = { title, amountMinor, dueDay ->
                val today = LocalDate.now(ZoneId.systemDefault())
                val ym = YearMonth.from(today)
                val clamped = dueDay.coerceIn(1, ym.lengthOfMonth())
                var dueDate = ym.atDay(clamped)
                if (dueDate.isBefore(today)) {
                    dueDate = dueDate.plusMonths(1)
                }
                val dueMillis = dueDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                viewModel.saveWalletBill(
                    existing = null,
                    title = title,
                    amountMinorUnits = amountMinor,
                    currencyCode = currencyCode,
                    dueAtEpochMillis = dueMillis,
                    repeatRule = RepeatRule.MONTHLY,
                    isPaid = false
                )
                showBillSheet = false
            }
        )
    }

    payingBill?.let { bill ->
        ConfirmPayBillSheet(
            bill = bill,
            accounts = accounts,
            isAr = isAr,
            onDismiss = { payingBill = null },
            onConfirmPaid = { walletId ->
                viewModel.saveWalletTransaction(
                    existing = null,
                    title = bill.title,
                    amountMinorUnits = bill.amountMinorUnits,
                    currencyCode = bill.currencyCode,
                    type = TransactionType.EXPENSE,
                    category = if (isAr) "فواتير شهرية" else "Monthly Bill",
                    accountId = walletId,
                    note = ""
                )
                val nextDueMillis = Instant.ofEpochMilli(bill.dueAtEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .plusMonths(1)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                viewModel.saveWalletBill(
                    existing = bill,
                    title = bill.title,
                    amountMinorUnits = bill.amountMinorUnits,
                    currencyCode = bill.currencyCode,
                    dueAtEpochMillis = nextDueMillis,
                    repeatRule = bill.repeatRule,
                    isPaid = false
                )
                payingBill = null
            }
        )
    }
}

@Composable
private fun WalletSummaryCard(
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
private fun SummaryMetricBox(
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
private fun WalletAccountCard(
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
private fun TransactionLedgerCard(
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
                        text = "${accountName ?: tx.category} • ${BidiUtils.formatShortDate(tx.occurredAtEpochMillis)}",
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
private fun DebtCard(
    debt: WalletDebtEntity,
    isAr: Boolean,
    onSettle: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var menuExpanded by remember { mutableStateOf(false) }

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

            LinearProgressIndicator(
                progress = { if (debt.isSettled) 1f else 0.25f },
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
                        "$prefix ${BidiUtils.formatShortDate(it)}"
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
private fun RecurringBillCard(
    bill: WalletBillEntity,
    isAr: Boolean,
    onConfirmPaid: () -> Unit,
    onSnoozeDays: (Int) -> Unit,
    onRequestDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var showSnoozeMenu by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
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
                        text = "${if (isAr) "الاستحقاق:" else "Due:"} ${BidiUtils.formatShortDate(bill.dueAtEpochMillis)}",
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

@Composable
private fun AccountEditorSheet(
    existing: WalletAccountEntity?,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, AccountKind, Long, String) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing) { mutableStateOf(existing?.kind ?: AccountKind.CASH) }
    var balanceText by remember(existing) {
        mutableStateOf(existing?.let { formatMinorAsInput(it.balanceMinorUnits) } ?: "0")
    }
    var subtitle by remember(existing) { mutableStateOf(existing?.subtitle ?: "") }

    val parsedBalance = parseAmountMinorUnits(balanceText)

    FormModalSheet(
        title = if (existing == null) (if (isAr) "محفظة جديدة" else "New Wallet") else (if (isAr) "تعديل المحفظة" else "Edit Wallet"),
        saveLabel = if (isAr) "حفظ المحفظة" else "Save Wallet",
        saveEnabled = name.isNotBlank() && parsedBalance != null,
        onDismiss = onDismiss,
        onSave = { onSave(name.trim(), kind, parsedBalance ?: 0L, subtitle.trim()) }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(if (isAr) "اسم الحساب / المحفظة" else "Wallet name") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FilterChipRow(
            items = AccountKind.entries,
            selected = kind,
            labelFor = { k ->
                when (k) {
                    AccountKind.CASH -> if (isAr) "نقدي" else "Cash"
                    AccountKind.BANK -> if (isAr) "بنك" else "Bank"
                    AccountKind.MOBILE_WALLET -> if (isAr) "محفظة إلكترونية" else "Mobile Wallet"
                    AccountKind.CARD -> if (isAr) "بطاقة" else "Card"
                }
            },
            onSelect = { kind = it }
        )
        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it },
            label = { Text(if (isAr) "الرصيد الحالي ($currencyCode)" else "Balance ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = subtitle,
            onValueChange = { subtitle = it },
            label = { Text(if (isAr) "ملاحظة اختيارية" else "Optional note") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TransactionEditorSheet(
    accounts: List<WalletAccountEntity>,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, TransactionType, Long, String, String?, String) -> Unit
) {
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(if (isAr) "عام" else "General") }
    var accountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf("") }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }

    FormModalSheet(
        title = if (isAr) "معاملة جديدة" else "New Transaction",
        saveLabel = if (isAr) "حفظ المعاملة" else "Save Transaction",
        saveEnabled = title.isNotBlank() && parsedAmount != null,
        onDismiss = onDismiss,
        onSave = { onSave(title.trim(), type, parsedAmount ?: 0L, category.trim(), accountId, note.trim()) }
    ) {
        FilterChipRow(
            items = TransactionType.entries,
            selected = type,
            labelFor = { t ->
                when (t) {
                    TransactionType.INCOME -> if (isAr) "دخل" else "Income"
                    TransactionType.EXPENSE -> if (isAr) "مصروف" else "Expense"
                }
            },
            onSelect = { type = it }
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "الوصف" else "Description") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "المبلغ ($currencyCode)" else "Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (accounts.isNotEmpty()) {
            Text(
                text = if (isAr) "المحفظة" else "Wallet",
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == accountId } ?: accounts.first(),
                labelFor = { it.name },
                onSelect = { accountId = it.id }
            )
        }
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text(if (isAr) "التصنيف" else "Category") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DebtEditorSheet(
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, DebtKind, Long, Int?, String) -> Unit
) {
    var kind by remember { mutableStateOf(DebtKind.RECEIVABLE) }
    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDays by remember { mutableStateOf<Int?>(7) }
    var note by remember { mutableStateOf("") }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }

    FormModalSheet(
        title = if (isAr) "دين أو مستحق جديد" else "New Debt / Receivable",
        saveLabel = if (isAr) "حفظ السجل" else "Save Entry",
        saveEnabled = personName.isNotBlank() && parsedAmount != null,
        onDismiss = onDismiss,
        onSave = { onSave(personName.trim(), kind, parsedAmount ?: 0L, dueDays, note.trim()) }
    ) {
        FilterChipRow(
            items = DebtKind.entries,
            selected = kind,
            labelFor = { k ->
                if (k == DebtKind.RECEIVABLE) (if (isAr) "لي (مستحقات)" else "Receivable (لي)")
                else (if (isAr) "عليّ (دين)" else "Debt (عليّ)")
            },
            onSelect = { kind = it }
        )
        OutlinedTextField(
            value = personName,
            onValueChange = { personName = it },
            label = { Text(if (isAr) "اسم الشخص / الجهة" else "Person or Entity") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "المبلغ ($currencyCode)" else "Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "موعد الاستحقاق" else "Due Timeline",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf<Int?>(null, 3, 7, 30),
            selected = dueDays,
            labelFor = { d ->
                when (d) {
                    null -> if (isAr) "بدون" else "None"
                    3 -> if (isAr) "3 أيام" else "3 Days"
                    7 -> if (isAr) "أسبوع" else "1 Week"
                    else -> if (isAr) "شهر" else "1 Month"
                }
            },
            onSelect = { dueDays = it }
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(if (isAr) "ملاحظة" else "Note") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SettleDebtSheet(
    debt: WalletDebtEntity,
    accounts: List<WalletAccountEntity>,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onConfirmSettle: (Long, String?) -> Unit
) {
    var amountText by remember(debt) { mutableStateOf(formatMinorAsInput(debt.amountMinorUnits)) }
    var selectedWalletId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }

    val parsedAmount = parseAmountMinorUnits(amountText)
        ?.takeIf { it > 0L && it <= debt.amountMinorUnits }

    FormModalSheet(
        title = if (isAr) "تسوية مع ${debt.personOrEntity}" else "Settle with ${debt.personOrEntity}",
        saveLabel = if (isAr) "حفظ التسوية" else "Save Settlement",
        saveEnabled = parsedAmount != null,
        onDismiss = onDismiss,
        onSave = { onConfirmSettle(parsedAmount ?: debt.amountMinorUnits, selectedWalletId) }
    ) {
        Text(
            text = if (isAr) {
                "المتبقي حالياً: ${formatWalletCurrency(debt.amountMinorUnits, debt.currencyCode, isAr)}"
            } else {
                "Remaining: ${formatWalletCurrency(debt.amountMinorUnits, debt.currencyCode, isAr)}"
            },
            style = TabularTextStyles.inlineNumeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "مبلغ التسوية (${debt.currencyCode})" else "Settlement Amount (${debt.currencyCode})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (accounts.isNotEmpty()) {
            Text(
                text = if (isAr) "ربط بمحفظة" else "Link to Wallet",
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == selectedWalletId } ?: accounts.first(),
                labelFor = { it.name },
                onSelect = { selectedWalletId = it.id }
            )
        }
    }
}

@Composable
private fun RecurringBillEditorSheet(
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Long, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDay by remember { mutableStateOf(1) }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }

    FormModalSheet(
        title = if (isAr) "فاتورة شهرية جديدة" else "New Monthly Bill",
        saveLabel = if (isAr) "حفظ الفاتورة" else "Save Bill",
        saveEnabled = title.isNotBlank() && parsedAmount != null,
        onDismiss = onDismiss,
        onSave = { onSave(title.trim(), parsedAmount ?: 0L, dueDay) }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "اسم الفاتورة" else "Bill title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "القيمة ($currencyCode)" else "Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "يوم الاستحقاق بالشهر" else "Due Day of Month",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(1, 5, 10, 15, 20, 25, 28),
            selected = dueDay,
            labelFor = { BidiUtils.isolateLtr("$it") },
            onSelect = { dueDay = it }
        )
    }
}

@Composable
private fun ConfirmPayBillSheet(
    bill: WalletBillEntity,
    accounts: List<WalletAccountEntity>,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onConfirmPaid: (String?) -> Unit
) {
    var selectedWalletId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }

    FormModalSheet(
        title = if (isAr) "تأكيد دفع: ${bill.title}" else "Confirm Paid: ${bill.title}",
        saveLabel = if (isAr) "تأكيد الدفع للشهر" else "Confirm Paid",
        saveEnabled = true,
        onDismiss = onDismiss,
        onSave = { onConfirmPaid(selectedWalletId) }
    ) {
        Text(
            text = formatWalletCurrency(bill.amountMinorUnits, bill.currencyCode, isAr),
            style = TabularTextStyles.heroMetric,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = if (isAr) {
                "سيتم خصم المبلغ من المحفظة المختارة وترحيل الفاتورة تلقائياً للشهر القادم."
            } else {
                "Deducts from the chosen wallet, logs an expense, and rolls due date to next month."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (accounts.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = if (isAr) "اختر محفظة الدفع" else "Pay From Wallet",
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == selectedWalletId } ?: accounts.first(),
                labelFor = { "${it.name} (${formatWalletCurrency(it.balanceMinorUnits, bill.currencyCode, isAr)})" },
                onSelect = { selectedWalletId = it.id }
            )
        }
    }
}

private fun formatWalletCurrency(
    amountMinorUnits: Long,
    currencyCode: String,
    isAr: Boolean,
    signed: Boolean = false
): String {
    val negative = amountMinorUnits < 0L
    val absMajor = abs(amountMinorUnits) / 100.0
    val formatter = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
    val sign = when {
        negative -> "-"
        signed && amountMinorUnits > 0L -> "+"
        else -> ""
    }
    val displayCurrency = if (isAr && currencyCode.equals("EGP", ignoreCase = true)) {
        "ج.م"
    } else {
        currencyCode
    }
    return BidiUtils.isolateLtr("$sign${formatter.format(absMajor)} $displayCurrency")
}

private fun formatMinorAsInput(minorUnits: Long): String {
    val major = minorUnits / 100.0
    return DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).format(major)
}

private fun parseAmountMinorUnits(raw: String): Long? {
    val normalized = raw
        .trim()
        .replace('٫', '.')
        .replace('٬', ',')
        .replace(",", "")
        .map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            }
        }
        .joinToString("")
    val parsed = normalized.toDoubleOrNull() ?: return null
    return (parsed * 100.0).roundToLong()
}

private fun isInMonth(epochMillis: Long, yearMonth: YearMonth): Boolean {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.year == yearMonth.year && date.monthValue == yearMonth.monthValue
}