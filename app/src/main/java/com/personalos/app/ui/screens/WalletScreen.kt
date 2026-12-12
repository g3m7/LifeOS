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
import com.personalos.app.data.local.WalletCardEntity
import com.personalos.app.ui.features.VaultUnlockDialog
import com.personalos.app.data.local.WalletDebtEntity
import com.personalos.app.data.local.WalletTransactionEntity
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.TrashItemKind
import com.personalos.app.ui.components.modeItems
import com.personalos.app.ui.components.rememberViewMode
import com.personalos.app.ui.components.ViewMode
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


enum class WalletSectionTab { ACCOUNTS, CARDS, TRANSACTIONS, DEBTS, BILLS }

internal data class PendingWalletDelete(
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
    val cards by viewModel.walletCardsFlow.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val accountsTotalMinor by viewModel.walletBalanceFlow.collectAsStateWithLifecycle()

    val isAr = settings.language == AppLanguage.ARABIC
    val currencyCode = settings.currencyCode
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)

    var activeTab by remember { mutableStateOf(WalletSectionTab.ACCOUNTS) }
    val viewMode = rememberViewMode(activeTab.name)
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
    var showCardSheet by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<WalletCardEntity?>(null) }
    var viewingCardId by remember { mutableStateOf<String?>(null) }
    var showCardUnlock by remember { mutableStateOf(false) }
    var pendingCardAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val hasVault = settings.vaultLockType.isNotBlank() && settings.vaultHash.isNotBlank()

    fun isCardHidden(c: WalletCardEntity): Boolean = c.isLocked && hasVault && !vaultUnlocked

    /** Runs [action] right away, or after the vault is unlocked when the card is locked. */
    fun withCardAccess(c: WalletCardEntity, action: () -> Unit) {
        if (isCardHidden(c)) {
            pendingCardAction = action
            showCardUnlock = true
        } else {
            action()
        }
    }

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
                viewSection = activeTab.name,
                themeSection = "WALLET",
                showTrashMenu = true,
                isAr = isAr,
                trashKinds = setOf(com.personalos.app.ui.TrashItemKind.WALLET_ACCOUNT, com.personalos.app.ui.TrashItemKind.WALLET_TX, com.personalos.app.ui.TrashItemKind.WALLET_DEBT, com.personalos.app.ui.TrashItemKind.WALLET_BILL, com.personalos.app.ui.TrashItemKind.WALLET_CARD),
                title = if (isAr) "المحفظة" else "Wallet",
                subtitle = if (isAr) "الحسابات والمعاملات والديون والفواتير" else "Wallets, ledger, debts & recurring bills"
            )

            LazyColumn(
                state = listState,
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
                                WalletSectionTab.CARDS -> if (isAr) "البطاقات (${cards.size})" else "Cards (${cards.size})"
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
                            modeItems(viewMode, accounts, key = { it.id }) { account ->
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

                    WalletSectionTab.CARDS -> {
                        if (cards.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    title = if (isAr) "لا توجد بطاقات بعد" else "No Cards Yet",
                                    description = if (isAr) {
                                        "احفظ بطاقاتك وهويتك بصور مشفّرة وحقول قابلة للنسخ وعدّاد أيام وقفل مستقل."
                                    } else {
                                        "Keep cards & IDs with encrypted photos, copyable fields, day counters and an optional lock."
                                    },
                                    actionLabel = if (isAr) "إضافة بطاقة" else "Add Card",
                                    onAction = {
                                        editingCard = null
                                        showCardSheet = true
                                    }
                                )
                            }
                        } else {
                            modeItems(viewMode, cards, key = { it.id }) { card ->
                                WalletCardTile(
                                    card = card,
                                    isAr = isAr,
                                    hidden = isCardHidden(card),
                                    onOpen = { withCardAccess(card) { viewingCardId = card.id } },
                                    onEdit = {
                                        withCardAccess(card) {
                                            editingCard = card
                                            showCardSheet = true
                                        }
                                    },
                                    onRequestDelete = {
                                        pendingDelete = PendingWalletDelete(
                                            title = card.title,
                                            kind = TrashItemKind.WALLET_CARD,
                                            id = card.id,
                                            onConfirm = { viewModel.deleteWalletCard(card) }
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
                            modeItems(viewMode, visibleTxs, key = { it.id }) { tx ->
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
                            modeItems(viewMode, visibleDebts, key = { it.id }) { debt ->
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
                            modeItems(viewMode, bills, key = { it.id }) { bill ->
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

        AppFab(
            onClick = {
                when (activeTab) {
                    WalletSectionTab.ACCOUNTS -> {
                        editingAccount = null
                        showAccountSheet = true
                    }
                    WalletSectionTab.CARDS -> {
                        editingCard = null
                        showCardSheet = true
                    }
                    WalletSectionTab.TRANSACTIONS -> showTxSheet = true
                    WalletSectionTab.DEBTS -> showDebtSheet = true
                    WalletSectionTab.BILLS -> showBillSheet = true
                }
            },
            icon = Icons.Rounded.Add,
            contentDescription = if (isAr) "إضافة" else "Add",
            visible = fabVisible,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    // Moving to trash is immediate; the Undo snackbar is the safety net.
    androidx.compose.runtime.LaunchedEffect(pendingDelete) {
        pendingDelete?.let { target ->
            pendingDelete = null
            triggerSoftDeleteWithUndo(target)
        }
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

    if (showCardSheet) {
        WalletCardEditorSheet(
            existing = editingCard,
            hasVault = hasVault,
            isAr = isAr,
            onDismiss = { showCardSheet = false },
            onSave = { card ->
                viewModel.saveWalletCard(card)
                showCardSheet = false
            }
        )
    }

    cards.firstOrNull { it.id == viewingCardId }?.let { card ->
        WalletCardViewerSheet(
            card = card,
            isAr = isAr,
            onDismiss = { viewingCardId = null },
            onEdit = {
                viewingCardId = null
                editingCard = card
                showCardSheet = true
            }
        )
    }

    if (showCardUnlock) {
        VaultUnlockDialog(
            isAr = isAr,
            lockType = settings.vaultLockType,
            onSubmit = { viewModel.unlockVault(it) },
            onSuccess = {
                showCardUnlock = false
                pendingCardAction?.invoke()
                pendingCardAction = null
            },
            onDismiss = {
                showCardUnlock = false
                pendingCardAction = null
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
