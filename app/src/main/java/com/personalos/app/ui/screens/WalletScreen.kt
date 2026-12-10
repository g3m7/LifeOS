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
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.local.TransactionType
import com.personalos.app.data.local.WalletTransactionEntity
import com.personalos.app.ui.MainViewModel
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
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong

enum class WalletSectionTab { ACCOUNTS, TRANSACTIONS, DEBTS, BILLS }

enum class WalletAccountKind { CASH, BANK, VODAFONE_CASH, CARD }

enum class WalletLedgerType { INCOME, EXPENSE, TRANSFER }

enum class DebtKind { RECEIVABLE, DEBT }

enum class BillStatus { UPCOMING, DUE_SOON, OVERDUE, PAID }

data class WalletAccountItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: WalletAccountKind,
    val balanceMinorUnits: Long,
    val note: String = ""
)

data class WalletTxItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val type: WalletLedgerType,
    val category: String,
    val sourceWalletId: String? = null,
    val targetWalletId: String? = null,
    val occurredAtEpochMillis: Long = System.currentTimeMillis()
)

data class DebtItem(
    val id: String = UUID.randomUUID().toString(),
    val personName: String,
    val kind: DebtKind,
    val totalMinorUnits: Long,
    val paidMinorUnits: Long = 0L,
    val dueAtEpochMillis: Long? = null,
    val note: String = ""
) {
    val remainingMinorUnits: Long
        get() = (totalMinorUnits - paidMinorUnits).coerceAtLeast(0L)

    val isSettled: Boolean
        get() = remainingMinorUnits == 0L
}

data class RecurringBillItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amountMinorUnits: Long,
    val dueDayOfMonth: Int,
    val advanceReminderDays: Int = 3,
    val activeMonthEpoch: Long = YearMonth.now().let { it.year * 12L + it.monthValue - 1L },
    val snoozedUntilEpochMillis: Long? = null,
    val lastPaidAtEpochMillis: Long? = null
) {
    fun effectiveDueDate(zoneId: ZoneId = ZoneId.systemDefault()): LocalDate {
        val snoozed = snoozedUntilEpochMillis
        if (snoozed != null) {
            return Instant.ofEpochMilli(snoozed).atZone(zoneId).toLocalDate()
        }
        val year = (activeMonthEpoch / 12L).toInt()
        val month = (activeMonthEpoch % 12L).toInt() + 1
        val ym = YearMonth.of(year, month)
        val clampedDay = dueDayOfMonth.coerceIn(1, ym.lengthOfMonth())
        return ym.atDay(clampedDay)
    }

    fun computeStatus(
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): BillStatus {
        val dueDate = effectiveDueDate()
        val currentMonthEpoch = today.year * 12L + today.monthValue - 1L
        if (lastPaidAtEpochMillis != null && activeMonthEpoch > currentMonthEpoch) {
            return BillStatus.PAID
        }
        return when {
            dueDate.isBefore(today) -> BillStatus.OVERDUE
            !dueDate.isAfter(today.plusDays(advanceReminderDays.toLong().coerceAtLeast(0L))) -> BillStatus.DUE_SOON
            else -> BillStatus.UPCOMING
        }
    }
}

@Composable
fun WalletScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val transactions by viewModel.walletTransactionsFlow.collectAsStateWithLifecycle()
    val netBalanceMinor by viewModel.walletBalanceFlow.collectAsStateWithLifecycle()

    WalletScreen(
        transactions = transactions,
        netBalanceMinor = netBalanceMinor,
        currencyCode = settings.currencyCode,
        language = settings.language,
        onLoadSample = { viewModel.loadSampleDataset(replaceExisting = false) },
        onRecordTransaction = { entity ->
            coroutineScope.launch {
                database.walletDao().upsert(entity)
            }
        },
        modifier = modifier
    )
}

@Composable
fun WalletScreen(
    transactions: List<WalletTransactionEntity>,
    netBalanceMinor: Long,
    currencyCode: String,
    language: AppLanguage,
    onLoadSample: () -> Unit,
    onRecordTransaction: ((WalletTransactionEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isAr = language == AppLanguage.ARABIC
    val fabBottomPadding = LocalBottomContentPadding.current.calculateBottomPadding()

    var activeTab by remember { mutableStateOf(WalletSectionTab.ACCOUNTS) }
    var txFilter by remember { mutableStateOf<WalletLedgerType?>(null) }
    var debtFilter by remember { mutableStateOf<DebtKind?>(null) }

    val accounts = remember { mutableStateListOf<WalletAccountItem>() }
    val txItems = remember { mutableStateListOf<WalletTxItem>() }
    val debtItems = remember { mutableStateListOf<DebtItem>() }
    val billItems = remember { mutableStateListOf<RecurringBillItem>() }
    var hydratedFromSample by remember { mutableStateOf(false) }

    LaunchedEffect(transactions) {
        val existingIds = txItems.map { it.id }.toSet()
        val incoming = transactions.filter { it.id !in existingIds }
        if (incoming.isNotEmpty()) {
            if (!hydratedFromSample && accounts.isEmpty()) {
                val sampleCashId = "wallet-cash"
                val sampleBankId = "wallet-bank"
                val sampleVfId = "wallet-vf"
                accounts.addAll(
                    listOf(
                        WalletAccountItem(
                            id = sampleBankId,
                            name = if (isAr) "الحساب البنكي" else "Bank Account",
                            kind = WalletAccountKind.BANK,
                            balanceMinorUnits = netBalanceMinor,
                            note = if (isAr) "حساب رئيسي" else "Primary"
                        ),
                        WalletAccountItem(
                            id = sampleCashId,
                            name = if (isAr) "النقدي" else "Cash Wallet",
                            kind = WalletAccountKind.CASH,
                            balanceMinorUnits = 120_000L
                        ),
                        WalletAccountItem(
                            id = sampleVfId,
                            name = if (isAr) "فودافون كاش" else "Vodafone Cash",
                            kind = WalletAccountKind.VODAFONE_CASH,
                            balanceMinorUnits = 85_000L
                        )
                    )
                )
                if (debtItems.isEmpty()) {
                    val now = System.currentTimeMillis()
                    val dayMs = TimeUnit.DAYS.toMillis(1)
                    debtItems.addAll(
                        listOf(
                            DebtItem(
                                personName = if (isAr) "عمر حسن" else "Omar Hassan",
                                kind = DebtKind.RECEIVABLE,
                                totalMinorUnits = 150_000L,
                                paidMinorUnits = 50_000L,
                                dueAtEpochMillis = now + 5 * dayMs
                            ),
                            DebtItem(
                                personName = if (isAr) "مكتبة النهضة" else "Tech Bookshop",
                                kind = DebtKind.DEBT,
                                totalMinorUnits = 45_000L,
                                paidMinorUnits = 0L,
                                dueAtEpochMillis = now + 2 * dayMs
                            )
                        )
                    )
                }
                if (billItems.isEmpty()) {
                    val today = LocalDate.now(ZoneId.systemDefault())
                    billItems.addAll(
                        listOf(
                            RecurringBillItem(
                                title = if (isAr) "فاتورة الإنترنت المنزلي" else "Home Fiber Internet",
                                amountMinorUnits = 45_000L,
                                dueDayOfMonth = today.dayOfMonth,
                                advanceReminderDays = 3
                            ),
                            RecurringBillItem(
                                title = if (isAr) "اشتراك الجيم" else "Gym Membership",
                                amountMinorUnits = 60_000L,
                                dueDayOfMonth = (today.dayOfMonth + 6).coerceAtMost(28),
                                advanceReminderDays = 3
                            )
                        )
                    )
                }
                hydratedFromSample = true
            }
            incoming.forEach { entity ->
                txItems.add(
                    WalletTxItem(
                        id = entity.id,
                        title = entity.title,
                        amountMinorUnits = entity.amountMinorUnits,
                        currencyCode = entity.currencyCode,
                        type = if (entity.type == TransactionType.INCOME) {
                            WalletLedgerType.INCOME
                        } else {
                            WalletLedgerType.EXPENSE
                        },
                        category = entity.category,
                        occurredAtEpochMillis = entity.occurredAtEpochMillis
                    )
                )
            }
            txItems.sortByDescending { it.occurredAtEpochMillis }
        }
    }

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<WalletAccountItem?>(null) }
    var showTxSheet by remember { mutableStateOf(false) }
    var showDebtSheet by remember { mutableStateOf(false) }
    var settlingDebt by remember { mutableStateOf<DebtItem?>(null) }
    var showBillSheet by remember { mutableStateOf(false) }
    var payingBill by remember { mutableStateOf<RecurringBillItem?>(null) }

    val totalWalletBalance = if (accounts.isNotEmpty()) {
        accounts.sumOf { it.balanceMinorUnits }
    } else {
        netBalanceMinor
    }
    val currentYm = remember { YearMonth.now(ZoneId.systemDefault()) }
    val monthlyIncome = txItems
        .filter { it.type == WalletLedgerType.INCOME && isInMonth(it.occurredAtEpochMillis, currentYm) }
        .sumOf { it.amountMinorUnits }
    val monthlyExpenses = txItems
        .filter { it.type == WalletLedgerType.EXPENSE && isInMonth(it.occurredAtEpochMillis, currentYm) }
        .sumOf { it.amountMinorUnits }
    val totalReceivables = debtItems
        .filter { it.kind == DebtKind.RECEIVABLE }
        .sumOf { it.remainingMinorUnits }
    val totalDebts = debtItems
        .filter { it.kind == DebtKind.DEBT }
        .sumOf { it.remainingMinorUnits }

    fun adjustWalletBalance(walletId: String?, deltaMinor: Long) {
        if (walletId == null) return
        val idx = accounts.indexOfFirst { it.id == walletId }
        if (idx >= 0) {
            val current = accounts[idx]
            accounts[idx] = current.copy(balanceMinorUnits = current.balanceMinorUnits + deltaMinor)
        }
    }

    fun appendTransaction(tx: WalletTxItem) {
        txItems.add(0, tx)
        when (tx.type) {
            WalletLedgerType.INCOME -> {
                adjustWalletBalance(tx.sourceWalletId, tx.amountMinorUnits)
                onRecordTransaction?.invoke(
                    WalletTransactionEntity(
                        id = tx.id,
                        title = tx.title,
                        amountMinorUnits = tx.amountMinorUnits,
                        currencyCode = tx.currencyCode,
                        type = TransactionType.INCOME,
                        category = tx.category,
                        occurredAtEpochMillis = tx.occurredAtEpochMillis
                    )
                )
            }

            WalletLedgerType.EXPENSE -> {
                adjustWalletBalance(tx.sourceWalletId, -tx.amountMinorUnits)
                onRecordTransaction?.invoke(
                    WalletTransactionEntity(
                        id = tx.id,
                        title = tx.title,
                        amountMinorUnits = tx.amountMinorUnits,
                        currencyCode = tx.currencyCode,
                        type = TransactionType.EXPENSE,
                        category = tx.category,
                        occurredAtEpochMillis = tx.occurredAtEpochMillis
                    )
                )
            }

            WalletLedgerType.TRANSFER -> {
                adjustWalletBalance(tx.sourceWalletId, -tx.amountMinorUnits)
                adjustWalletBalance(tx.targetWalletId, tx.amountMinorUnits)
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
                        totalNetMinor = totalWalletBalance,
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
                                WalletSectionTab.ACCOUNTS -> if (isAr) "الحسابات" else "Wallets"
                                WalletSectionTab.TRANSACTIONS -> if (isAr) "المعاملات" else "Transactions"
                                WalletSectionTab.DEBTS -> if (isAr) "الديون" else "Debts"
                                WalletSectionTab.BILLS -> if (isAr) "الفواتير" else "Bills"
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
                                        "Add your Cash, Bank, Vodafone Cash, or Card accounts to track balances."
                                    },
                                    actionLabel = if (isAr) "إضافة محفظة" else "Add Wallet",
                                    onAction = {
                                        editingAccount = null
                                        showAccountSheet = true
                                    }
                                )
                            }
                            item {
                                OutlinedButton(
                                    onClick = onLoadSample,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data")
                                }
                            }
                        } else {
                            items(accounts, key = { it.id }) { account ->
                                WalletAccountCard(
                                    account = account,
                                    currencyCode = currencyCode,
                                    isAr = isAr,
                                    onEdit = {
                                        editingAccount = account
                                        showAccountSheet = true
                                    },
                                    onDelete = { accounts.remove(account) }
                                )
                            }
                        }
                    }

                    WalletSectionTab.TRANSACTIONS -> {
                        item {
                            FilterChipRow(
                                items = listOf<WalletLedgerType?>(null) + WalletLedgerType.entries,
                                selected = txFilter,
                                labelFor = { type ->
                                    when (type) {
                                        null -> if (isAr) "الكل" else "All"
                                        WalletLedgerType.INCOME -> if (isAr) "دخل" else "Income"
                                        WalletLedgerType.EXPENSE -> if (isAr) "مصروف" else "Expense"
                                        WalletLedgerType.TRANSFER -> if (isAr) "تحويل" else "Transfer"
                                    }
                                },
                                onSelect = { txFilter = it }
                            )
                        }
                        val visibleTxs = if (txFilter == null) txItems else txItems.filter { it.type == txFilter }
                        if (visibleTxs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.SwapHoriz,
                                    title = if (isAr) "لا توجد معاملات" else "No Transactions Yet",
                                    description = if (isAr) {
                                        "سجّل دخلاً أو مصروفاً أو تحويلاً بين المحافظ لتحديث الأرصدة تلقائياً."
                                    } else {
                                        "Log income, expenses, or transfers between wallets with automatic balance updates."
                                    },
                                    actionLabel = if (isAr) "إضافة معاملة" else "Add Transaction",
                                    onAction = { showTxSheet = true }
                                )
                            }
                        } else {
                            items(visibleTxs, key = { it.id }) { tx ->
                                val sourceName = accounts.firstOrNull { it.id == tx.sourceWalletId }?.name
                                val targetName = accounts.firstOrNull { it.id == tx.targetWalletId }?.name
                                TransactionLedgerCard(
                                    tx = tx,
                                    sourceWalletName = sourceName,
                                    targetWalletName = targetName,
                                    isAr = isAr
                                )
                            }
                        }
                    }

                    WalletSectionTab.DEBTS -> {
                        item {
                            FilterChipRow(
                                items = listOf<DebtKind?>(null, DebtKind.RECEIVABLE, DebtKind.DEBT),
                                selected = debtFilter,
                                labelFor = { kind ->
                                    when (kind) {
                                        null -> if (isAr) "الكل" else "All"
                                        DebtKind.RECEIVABLE -> if (isAr) "لي (مستحقات)" else "Receivables (لي)"
                                        DebtKind.DEBT -> if (isAr) "عليّ (ديون)" else "Debts (عليّ)"
                                    }
                                },
                                onSelect = { debtFilter = it }
                            )
                        }
                        val visibleDebts = if (debtFilter == null) debtItems else debtItems.filter { it.kind == debtFilter }
                        if (visibleDebts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Person,
                                    title = if (isAr) "لا توجد ديون أو مستحقات" else "No Debts or Receivables",
                                    description = if (isAr) {
                                        "تابع ما لك وما عليك مع التقدم وتاريخ الاستحقاق والتسوية السريعة."
                                    } else {
                                        "Track amounts owed to you and by you with partial or full settlement."
                                    },
                                    actionLabel = if (isAr) "إضافة سجل" else "Add Entry",
                                    onAction = { showDebtSheet = true }
                                )
                            }
                        } else {
                            items(visibleDebts, key = { it.id }) { debt ->
                                DebtCard(
                                    debt = debt,
                                    currencyCode = currencyCode,
                                    isAr = isAr,
                                    onSettle = { settlingDebt = debt },
                                    onDelete = { debtItems.remove(debt) }
                                )
                            }
                        }
                    }

                    WalletSectionTab.BILLS -> {
                        if (billItems.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Repeat,
                                    title = if (isAr) "لا توجد فواتير شهرية" else "No Recurring Bills",
                                    description = if (isAr) {
                                        "أضف فواتيرك الشهرية لمتابعة الاستحقاق وتأكيد الدفع من أي محفظة."
                                    } else {
                                        "Track monthly recurring bills with advance reminders and one-tap Confirm Paid."
                                    },
                                    actionLabel = if (isAr) "إضافة فاتورة" else "Add Monthly Bill",
                                    onAction = { showBillSheet = true }
                                )
                            }
                        } else {
                            items(billItems, key = { it.id }) { bill ->
                                RecurringBillCard(
                                    bill = bill,
                                    currencyCode = currencyCode,
                                    isAr = isAr,
                                    onConfirmPaid = { payingBill = bill },
                                    onSnoozeDays = { days ->
                                        val idx = billItems.indexOfFirst { it.id == bill.id }
                                        if (idx >= 0) {
                                            val currentDate = bill.effectiveDueDate()
                                            val snoozedMillis = currentDate
                                                .plusDays(days.toLong())
                                                .atStartOfDay(ZoneId.systemDefault())
                                                .toInstant()
                                                .toEpochMilli()
                                            billItems[idx] = bill.copy(snoozedUntilEpochMillis = snoozedMillis)
                                        }
                                    },
                                    onDelete = { billItems.remove(bill) }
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

    if (showAccountSheet) {
        AccountEditorSheet(
            existing = editingAccount,
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { showAccountSheet = false },
            onSave = { name, kind, balanceMinor, note ->
                val existing = editingAccount
                if (existing == null) {
                    accounts.add(
                        WalletAccountItem(
                            name = name,
                            kind = kind,
                            balanceMinorUnits = balanceMinor,
                            note = note
                        )
                    )
                } else {
                    val idx = accounts.indexOfFirst { it.id == existing.id }
                    if (idx >= 0) {
                        accounts[idx] = existing.copy(
                            name = name,
                            kind = kind,
                            balanceMinorUnits = balanceMinor,
                            note = note
                        )
                    }
                }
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
            onSave = { title, type, amountMinor, category, sourceId, targetId ->
                appendTransaction(
                    WalletTxItem(
                        title = title,
                        amountMinorUnits = amountMinor,
                        currencyCode = currencyCode,
                        type = type,
                        category = category,
                        sourceWalletId = sourceId,
                        targetWalletId = targetId
                    )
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
                debtItems.add(
                    0,
                    DebtItem(
                        personName = person,
                        kind = kind,
                        totalMinorUnits = totalMinor,
                        dueAtEpochMillis = dueMillis,
                        note = note
                    )
                )
                showDebtSheet = false
            }
        )
    }

    settlingDebt?.let { debt ->
        SettleDebtSheet(
            debt = debt,
            accounts = accounts,
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { settlingDebt = null },
            onConfirmSettle = { settleMinor, walletId ->
                val idx = debtItems.indexOfFirst { it.id == debt.id }
                if (idx >= 0) {
                    val nextPaid = (debt.paidMinorUnits + settleMinor).coerceAtMost(debt.totalMinorUnits)
                    debtItems[idx] = debt.copy(paidMinorUnits = nextPaid)
                }
                val ledgerType = if (debt.kind == DebtKind.RECEIVABLE) {
                    WalletLedgerType.INCOME
                } else {
                    WalletLedgerType.EXPENSE
                }
                val title = if (isAr) {
                    "تسوية: ${debt.personName}"
                } else {
                    "Settlement: ${debt.personName}"
                }
                appendTransaction(
                    WalletTxItem(
                        title = title,
                        amountMinorUnits = settleMinor,
                        currencyCode = currencyCode,
                        type = ledgerType,
                        category = if (isAr) "تسوية دين" else "Settlement",
                        sourceWalletId = walletId
                    )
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
            onSave = { title, amountMinor, dueDay, advanceDays ->
                billItems.add(
                    0,
                    RecurringBillItem(
                        title = title,
                        amountMinorUnits = amountMinor,
                        dueDayOfMonth = dueDay,
                        advanceReminderDays = advanceDays
                    )
                )
                showBillSheet = false
            }
        )
    }

    payingBill?.let { bill ->
        ConfirmPayBillSheet(
            bill = bill,
            accounts = accounts,
            currencyCode = currencyCode,
            isAr = isAr,
            onDismiss = { payingBill = null },
            onConfirmPaid = { walletId ->
                appendTransaction(
                    WalletTxItem(
                        title = bill.title,
                        amountMinorUnits = bill.amountMinorUnits,
                        currencyCode = currencyCode,
                        type = WalletLedgerType.EXPENSE,
                        category = if (isAr) "فواتير شهرية" else "Monthly Bill",
                        sourceWalletId = walletId
                    )
                )
                val idx = billItems.indexOfFirst { it.id == bill.id }
                if (idx >= 0) {
                    billItems[idx] = bill.copy(
                        activeMonthEpoch = bill.activeMonthEpoch + 1L,
                        snoozedUntilEpochMillis = null,
                        lastPaidAtEpochMillis = System.currentTimeMillis()
                    )
                }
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
    account: WalletAccountItem,
    currencyCode: String,
    isAr: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val (kindLabel, icon, tintStart) = when (account.kind) {
        WalletAccountKind.CASH -> Triple(
            if (isAr) "نقدي" else "Cash",
            Icons.Rounded.Payments,
            semantic.successContainer.copy(alpha = 0.35f)
        )
        WalletAccountKind.BANK -> Triple(
            if (isAr) "بنك" else "Bank",
            Icons.Rounded.AccountBalance,
            semantic.infoContainer.copy(alpha = 0.35f)
        )
        WalletAccountKind.VODAFONE_CASH -> Triple(
            if (isAr) "فودافون كاش" else "Vodafone Cash",
            Icons.Rounded.Smartphone,
            semantic.errorContainer.copy(alpha = 0.32f)
        )
        WalletAccountKind.CARD -> Triple(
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
                        if (account.note.isNotBlank()) {
                            Text(
                                text = "• ${account.note}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = if (isAr) "تعديل" else "Edit",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = formatWalletCurrency(account.balanceMinorUnits, currencyCode, isAr, signed = true),
            style = TabularTextStyles.cardMetric,
            color = if (account.balanceMinorUnits >= 0L) semantic.success else semantic.error
        )
    }
}

@Composable
private fun TransactionLedgerCard(
    tx: WalletTxItem,
    sourceWalletName: String?,
    targetWalletName: String?,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
    val (icon, color, signedMinor) = when (tx.type) {
        WalletLedgerType.INCOME -> Triple(Icons.Rounded.ArrowDownward, semantic.success, tx.amountMinorUnits)
        WalletLedgerType.EXPENSE -> Triple(Icons.Rounded.ArrowUpward, semantic.error, -tx.amountMinorUnits)
        WalletLedgerType.TRANSFER -> Triple(Icons.Rounded.SwapHoriz, semantic.info, tx.amountMinorUnits)
    }

    val walletSubtitle = when (tx.type) {
        WalletLedgerType.TRANSFER -> {
            val from = sourceWalletName ?: if (isAr) "محفظة" else "Wallet"
            val to = targetWalletName ?: if (isAr) "محفظة" else "Wallet"
            "$from → $to"
        }
        else -> sourceWalletName ?: tx.category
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
                        text = "$walletSubtitle • ${BidiUtils.formatShortDate(tx.occurredAtEpochMillis)}",
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = formatWalletCurrency(
                    amountMinorUnits = signedMinor,
                    currencyCode = tx.currencyCode,
                    isAr = isAr,
                    signed = tx.type != WalletLedgerType.TRANSFER
                ),
                style = TabularTextStyles.inlineNumeric,
                color = color
            )
        }
    }
}

@Composable
private fun DebtCard(
    debt: DebtItem,
    currencyCode: String,
    isAr: Boolean,
    onSettle: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val progress = if (debt.totalMinorUnits > 0L) {
        (debt.paidMinorUnits.toFloat() / debt.totalMinorUnits.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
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
                        text = debt.personName,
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

                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (isAr) "المتبقي" else "Remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatWalletCurrency(debt.remainingMinorUnits, currencyCode, isAr),
                        style = TabularTextStyles.cardMetric,
                        color = if (debt.isSettled) semantic.success else MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isAr) "المدفوع / الإجمالي" else "Paid / Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatWalletCurrency(debt.paidMinorUnits, currencyCode, isAr)} / ${formatWalletCurrency(debt.totalMinorUnits, currencyCode, isAr)}",
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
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

                if (!debt.isSettled) {
                    FilledTonalButton(
                        onClick = onSettle,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(if (isAr) "تسوية جزئية / كاملة" else "Settle")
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
    bill: RecurringBillItem,
    currencyCode: String,
    isAr: Boolean,
    onConfirmPaid: () -> Unit,
    onSnoozeDays: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val status = bill.computeStatus()
    val dueDate = bill.effectiveDueDate()
    val dueEpoch = dueDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    var showSnoozeMenu by remember { mutableStateOf(false) }

    val (statusLabel, badgeBg, badgeFg) = when (status) {
        BillStatus.UPCOMING -> Triple(
            if (isAr) "قادمة" else "Upcoming",
            semantic.infoContainer,
            semantic.onInfoContainer
        )
        BillStatus.DUE_SOON -> Triple(
            if (isAr) "تستحق قريباً" else "Due Soon",
            semantic.warningContainer,
            semantic.onWarningContainer
        )
        BillStatus.OVERDUE -> Triple(
            if (isAr) "متأخرة" else "Overdue",
            semantic.errorContainer,
            semantic.onErrorContainer
        )
        BillStatus.PAID -> Triple(
            if (isAr) "مدفوعة" else "Paid",
            semantic.successContainer,
            semantic.onSuccessContainer
        )
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (status == BillStatus.OVERDUE) semantic.error.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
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
                        text = if (isAr) {
                            "يوم الاستحقاق ${BidiUtils.isolateLtr("${bill.dueDayOfMonth}")} • تذكير قبل ${BidiUtils.isolateLtr("${bill.advanceReminderDays}d")} • ${BidiUtils.formatShortDate(dueEpoch)}"
                        } else {
                            "Day ${bill.dueDayOfMonth} • Remind ${bill.advanceReminderDays}d early • ${BidiUtils.formatShortDate(dueEpoch)}"
                        },
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatWalletCurrency(bill.amountMinorUnits, currencyCode, isAr),
                    style = TabularTextStyles.cardMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(shape = PillShape, color = badgeBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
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
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+3 أيام" else "+3 days") },
                            onClick = {
                                showSnoozeMenu = false
                                onSnoozeDays(3)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+7 أيام" else "+7 days") },
                            onClick = {
                                showSnoozeMenu = false
                                onSnoozeDays(7)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+14 يوماً" else "+14 days") },
                            onClick = {
                                showSnoozeMenu = false
                                onSnoozeDays(14)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountEditorSheet(
    existing: WalletAccountItem?,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, WalletAccountKind, Long, String) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing) { mutableStateOf(existing?.kind ?: WalletAccountKind.CASH) }
    var balanceText by remember(existing) {
        mutableStateOf(
            existing?.let { formatMinorAsInput(it.balanceMinorUnits) } ?: "0"
        )
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }

    val parsedBalance = parseAmountMinorUnits(balanceText)

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "محفظة جديدة" else "New Wallet"
        } else {
            if (isAr) "تعديل المحفظة" else "Edit Wallet"
        },
        saveLabel = if (isAr) "حفظ المحفظة" else "Save Wallet",
        saveEnabled = name.isNotBlank() && parsedBalance != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(name.trim(), kind, parsedBalance ?: 0L, note.trim())
        }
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
            items = WalletAccountKind.entries,
            selected = kind,
            labelFor = { k ->
                when (k) {
                    WalletAccountKind.CASH -> if (isAr) "نقدي" else "Cash"
                    WalletAccountKind.BANK -> if (isAr) "بنك" else "Bank"
                    WalletAccountKind.VODAFONE_CASH -> if (isAr) "فودافون كاش" else "Vodafone Cash"
                    WalletAccountKind.CARD -> if (isAr) "بطاقة" else "Card"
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
            value = note,
            onValueChange = { note = it },
            label = { Text(if (isAr) "ملاحظة اختيارية" else "Optional note") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TransactionEditorSheet(
    accounts: List<WalletAccountItem>,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, WalletLedgerType, Long, String, String?, String?) -> Unit
) {
    var type by remember { mutableStateOf(WalletLedgerType.EXPENSE) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(if (isAr) "عام" else "General") }
    var sourceId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var targetId by remember(accounts) { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id) }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }
    val validTransfer = type != WalletLedgerType.TRANSFER || (sourceId != null && targetId != null && sourceId != targetId)

    FormModalSheet(
        title = if (isAr) "معاملة جديدة" else "New Transaction",
        saveLabel = if (isAr) "حفظ المعاملة" else "Save Transaction",
        saveEnabled = title.isNotBlank() && parsedAmount != null && validTransfer,
        onDismiss = onDismiss,
        onSave = {
            onSave(title.trim(), type, parsedAmount ?: 0L, category.trim(), sourceId, targetId)
        }
    ) {
        FilterChipRow(
            items = WalletLedgerType.entries,
            selected = type,
            labelFor = { t ->
                when (t) {
                    WalletLedgerType.INCOME -> if (isAr) "دخل" else "Income"
                    WalletLedgerType.EXPENSE -> if (isAr) "مصروف" else "Expense"
                    WalletLedgerType.TRANSFER -> if (isAr) "تحويل" else "Transfer"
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
                text = if (type == WalletLedgerType.TRANSFER) {
                    if (isAr) "من محفظة" else "From Wallet"
                } else {
                    if (isAr) "المحفظة" else "Wallet"
                },
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == sourceId } ?: accounts.first(),
                labelFor = { it.name },
                onSelect = { sourceId = it.id }
            )
            if (type == WalletLedgerType.TRANSFER) {
                Text(
                    text = if (isAr) "إلى محفظة" else "To Wallet",
                    style = MaterialTheme.typography.labelMedium
                )
                FilterChipRow(
                    items = accounts,
                    selected = accounts.firstOrNull { it.id == targetId } ?: accounts.first(),
                    labelFor = { it.name },
                    onSelect = { targetId = it.id }
                )
            }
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
        onSave = {
            onSave(personName.trim(), kind, parsedAmount ?: 0L, dueDays, note.trim())
        }
    ) {
        FilterChipRow(
            items = DebtKind.entries,
            selected = kind,
            labelFor = { k ->
                if (k == DebtKind.RECEIVABLE) {
                    if (isAr) "لي (مستحقات)" else "Receivable (لي)"
                } else {
                    if (isAr) "عليّ (دين)" else "Debt (عليّ)"
                }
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
    debt: DebtItem,
    accounts: List<WalletAccountItem>,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onConfirmSettle: (Long, String?) -> Unit
) {
    var amountText by remember(debt) { mutableStateOf(formatMinorAsInput(debt.remainingMinorUnits)) }
    var selectedWalletId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }

    val parsedAmount = parseAmountMinorUnits(amountText)
        ?.takeIf { it > 0L && it <= debt.remainingMinorUnits }

    FormModalSheet(
        title = if (isAr) "تسوية مع ${debt.personName}" else "Settle with ${debt.personName}",
        saveLabel = if (isAr) "حفظ التسوية" else "Save Settlement",
        saveEnabled = parsedAmount != null,
        onDismiss = onDismiss,
        onSave = {
            onConfirmSettle(parsedAmount ?: debt.remainingMinorUnits, selectedWalletId)
        }
    ) {
        Text(
            text = if (isAr) {
                "المتبقي حالياً: ${formatWalletCurrency(debt.remainingMinorUnits, currencyCode, isAr)}"
            } else {
                "Remaining: ${formatWalletCurrency(debt.remainingMinorUnits, currencyCode, isAr)}"
            },
            style = TabularTextStyles.inlineNumeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "مبلغ التسوية ($currencyCode)" else "Settlement Amount ($currencyCode)") },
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
    onSave: (String, Long, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDay by remember { mutableStateOf(1) }
    var advanceDays by remember { mutableStateOf(3) }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }

    FormModalSheet(
        title = if (isAr) "فاتورة شهرية جديدة" else "New Monthly Bill",
        saveLabel = if (isAr) "حفظ الفاتورة" else "Save Bill",
        saveEnabled = title.isNotBlank() && parsedAmount != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(title.trim(), parsedAmount ?: 0L, dueDay, advanceDays)
        }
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
        Text(
            text = if (isAr) "التذكير المسبق" else "Advance Reminder",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(1, 3, 5, 7),
            selected = advanceDays,
            labelFor = { d -> if (isAr) "${BidiUtils.isolateLtr("$d")} أيام" else "${d}d before" },
            onSelect = { advanceDays = it }
        )
    }
}

@Composable
private fun ConfirmPayBillSheet(
    bill: RecurringBillItem,
    accounts: List<WalletAccountItem>,
    currencyCode: String,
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
            text = formatWalletCurrency(bill.amountMinorUnits, currencyCode, isAr),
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
                labelFor = { "${it.name} (${formatWalletCurrency(it.balanceMinorUnits, currencyCode, isAr)})" },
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