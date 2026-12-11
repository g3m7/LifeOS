package com.personalos.app.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.data.local.RepeatRule
import com.personalos.app.data.local.TaskPriority
import com.personalos.app.data.local.TransactionType
import com.personalos.app.data.local.WalletAccountEntity
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.FormModalSheet
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

private enum class QuickKind { TASK, NOTE, REMINDER, EXPENSE }
private enum class ReminderPreset { IN_30_MIN, IN_1_HOUR, TOMORROW_9AM }

private fun ReminderPreset.triggerMillis(): Long {
    val now = System.currentTimeMillis()
    return when (this) {
        ReminderPreset.IN_30_MIN -> now + TimeUnit.MINUTES.toMillis(30)
        ReminderPreset.IN_1_HOUR -> now + TimeUnit.HOURS.toMillis(1)
        ReminderPreset.TOMORROW_9AM -> LocalDate.now(ZoneId.systemDefault()).plusDays(1)
            .atTime(LocalTime.of(9, 0))
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}

/** One sheet to capture a task / note / reminder / expense in a few taps, from any screen. */
@Composable
fun QuickAddSheet(
    viewModel: MainViewModel,
    isAr: Boolean,
    currencyCode: String,
    onDismiss: () -> Unit
) {
    val accounts by viewModel.walletAccountsFlow.collectAsStateWithLifecycle()
    var kind by remember { mutableStateOf(QuickKind.TASK) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf(ReminderPreset.IN_1_HOUR) }
    var account by remember { mutableStateOf<WalletAccountEntity?>(null) }

    val amountMinor: Long = amountText.replace(',', '.').toDoubleOrNull()
        ?.let { (it * 100.0).roundToLong() } ?: 0L
    val canSave = title.isNotBlank() && (kind != QuickKind.EXPENSE || amountMinor > 0L)

    FormModalSheet(
        title = if (isAr) "إضافة سريعة" else "Quick add",
        saveLabel = if (isAr) "حفظ" else "Save",
        saveEnabled = canSave,
        onDismiss = onDismiss,
        onSave = {
            when (kind) {
                QuickKind.TASK -> viewModel.saveTask(null, title, "", TaskPriority.MEDIUM, null, "")
                QuickKind.NOTE -> viewModel.saveNote(null, title, "", "", false)
                QuickKind.REMINDER -> viewModel.saveReminder(null, title, "", preset.triggerMillis(), RepeatRule.NONE)
                QuickKind.EXPENSE -> viewModel.saveWalletTransaction(
                    existing = null,
                    title = title,
                    amountMinorUnits = amountMinor,
                    currencyCode = currencyCode,
                    type = TransactionType.EXPENSE,
                    category = "General",
                    accountId = account?.id,
                    note = ""
                )
            }
            onDismiss()
        }
    ) {
        FilterChipRow(
            items = QuickKind.entries,
            selected = kind,
            labelFor = { k ->
                when (k) {
                    QuickKind.TASK -> if (isAr) "مهمة" else "Task"
                    QuickKind.NOTE -> if (isAr) "ملاحظة" else "Note"
                    QuickKind.REMINDER -> if (isAr) "تنبيه" else "Reminder"
                    QuickKind.EXPENSE -> if (isAr) "مصروف" else "Expense"
                }
            },
            onSelect = { kind = it }
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "العنوان" else "Title") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        )

        when (kind) {
            QuickKind.REMINDER -> {
                FilterChipRow(
                    items = ReminderPreset.entries,
                    selected = preset,
                    labelFor = { p ->
                        when (p) {
                            ReminderPreset.IN_30_MIN -> if (isAr) "بعد 30 د" else "In 30 min"
                            ReminderPreset.IN_1_HOUR -> if (isAr) "بعد ساعة" else "In 1 hour"
                            ReminderPreset.TOMORROW_9AM -> if (isAr) "غداً 9:00" else "Tomorrow 9:00"
                        }
                    },
                    onSelect = { preset = it }
                )
            }

            QuickKind.EXPENSE -> {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12) },
                    label = { Text(if (isAr) "المبلغ ($currencyCode)" else "Amount ($currencyCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
                if (accounts.isNotEmpty()) {
                    FilterChipRow(
                        items = listOf<WalletAccountEntity?>(null) + accounts,
                        selected = account,
                        labelFor = { acc -> acc?.name ?: if (isAr) "بدون حساب" else "No account" },
                        onSelect = { account = it }
                    )
                }
            }

            else -> Unit
        }
    }
}
