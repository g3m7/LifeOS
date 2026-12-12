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
internal fun AccountEditorSheet(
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
internal fun TransactionEditorSheet(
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
internal fun DebtEditorSheet(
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
internal fun SettleDebtSheet(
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
internal fun RecurringBillEditorSheet(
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
internal fun ConfirmPayBillSheet(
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
