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


internal fun formatWalletCurrency(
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

internal fun formatMinorAsInput(minorUnits: Long): String {
    val major = minorUnits / 100.0
    return DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).format(major)
}

internal fun parseAmountMinorUnits(raw: String): Long? {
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

internal fun isInMonth(epochMillis: Long, yearMonth: YearMonth): Boolean {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.year == yearMonth.year && date.monthValue == yearMonth.monthValue
}
