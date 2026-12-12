package com.personalos.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.TransactionType
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.components.ScreenTopHeader
import com.personalos.app.ui.components.rememberScreenListPadding
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.TabularTextStyles
import com.personalos.app.ui.theme.semanticColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private data class WeekDay(val date: LocalDate, val startMillis: Long, val endMillis: Long)

private fun DayOfWeek.shortLabel(isAr: Boolean): String = if (isAr) {
    when (this) {
        DayOfWeek.MONDAY -> "ن"
        DayOfWeek.TUESDAY -> "ث"
        DayOfWeek.WEDNESDAY -> "ر"
        DayOfWeek.THURSDAY -> "خ"
        DayOfWeek.FRIDAY -> "ج"
        DayOfWeek.SATURDAY -> "س"
        DayOfWeek.SUNDAY -> "ح"
    }
} else {
    when (this) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "T"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "S"
    }
}

/** Weekly report: last 7 days of tasks, focus, habits and spending, from the local Room data. */
@Composable
fun ReportsScreen(viewModel: MainViewModel) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val tasks by viewModel.allTasksFlow.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessionsFlow.collectAsStateWithLifecycle()
    val habits by viewModel.habitsFlow.collectAsStateWithLifecycle()
    val habitLogs by viewModel.habitLogsRecentFlow.collectAsStateWithLifecycle()
    val transactions by viewModel.walletTransactionsFlow.collectAsStateWithLifecycle()

    val isAr = settings.language == AppLanguage.ARABIC
    val semantic = MaterialTheme.semanticColors
    val zone = ZoneId.systemDefault()

    val days = remember {
        val today = LocalDate.now(zone)
        (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            val start = d.atStartOfDay(zone).toInstant().toEpochMilli()
            WeekDay(d, start, d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L)
        }
    }

    val tasksDone = remember(tasks, days) {
        days.map { day ->
            tasks.count { (it.completedAtEpochMillis ?: -1L) in day.startMillis..day.endMillis }.toFloat()
        }
    }
    val focusMinutes = remember(focusSessions, days) {
        days.map { day ->
            focusSessions
                .filter { it.completed && it.startedAtEpochMillis in day.startMillis..day.endMillis }
                .sumOf { it.actualMinutes }
                .toFloat()
        }
    }
    val habitChecks = remember(habitLogs, days) {
        days.map { day -> habitLogs.count { it.epochDay == day.date.toEpochDay() }.toFloat() }
    }
    val spending = remember(transactions, days) {
        days.map { day ->
            transactions
                .filter { it.type == TransactionType.EXPENSE && it.occurredAtEpochMillis in day.startMillis..day.endMillis }
                .sumOf { it.amountMinorUnits } / 100f
        }
    }
    val incomeTotalMinor = remember(transactions, days) {
        transactions
            .filter { it.type == TransactionType.INCOME && it.occurredAtEpochMillis in days.first().startMillis..days.last().endMillis }
            .sumOf { it.amountMinorUnits }
    }
    val expenseTotalMinor = remember(transactions, days) {
        transactions
            .filter { it.type == TransactionType.EXPENSE && it.occurredAtEpochMillis in days.first().startMillis..days.last().endMillis }
            .sumOf { it.amountMinorUnits }
    }

    val habitRate = if (habits.isEmpty()) 0 else {
        ((habitChecks.sum() / (habits.size * 7f)) * 100f).toInt().coerceIn(0, 100)
    }
    val rangeLabel = "${BidiUtils.formatFriendlyDate(days.first().startMillis, isAr)} – ${BidiUtils.formatFriendlyDate(days.last().startMillis, isAr)}"

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopHeader(
            title = if (isAr) "التقارير الأسبوعية" else "Weekly Reports",
            subtitle = rangeLabel,
            isAr = isAr,
            themeSection = "REPORTS"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = rememberScreenListPadding(hasFab = false),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryTile(
                        label = if (isAr) "مهام منجزة" else "Tasks done",
                        value = BidiUtils.isolateLtr("${tasksDone.sum().toInt()}"),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryTile(
                        label = if (isAr) "ساعات تركيز" else "Focus hours",
                        value = BidiUtils.isolateLtr(String.format(Locale.US, "%.1f", focusMinutes.sum() / 60f)),
                        accent = semantic.info,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryTile(
                        label = if (isAr) "التزام العادات" else "Habit rate",
                        value = BidiUtils.isolateLtr("$habitRate%"),
                        accent = semantic.success,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                ChartCard(
                    title = if (isAr) "المهام المنجزة يومياً" else "Tasks completed per day",
                    values = tasksDone,
                    days = days.map { it.date.dayOfWeek.shortLabel(isAr) },
                    color = MaterialTheme.colorScheme.primary
                )
            }
            item {
                ChartCard(
                    title = if (isAr) "دقائق التركيز يومياً" else "Focus minutes per day",
                    values = focusMinutes,
                    days = days.map { it.date.dayOfWeek.shortLabel(isAr) },
                    color = semantic.info
                )
            }
            item {
                ChartCard(
                    title = if (isAr) "إنجاز العادات يومياً" else "Habit check-ins per day",
                    values = habitChecks,
                    days = days.map { it.date.dayOfWeek.shortLabel(isAr) },
                    color = semantic.success
                )
            }
            item {
                ChartCard(
                    title = if (isAr) "المصروفات يومياً (${settings.currencyCode})" else "Spending per day (${settings.currencyCode})",
                    values = spending,
                    days = days.map { it.date.dayOfWeek.shortLabel(isAr) },
                    color = semantic.warning,
                    footer = (if (isAr) "دخل: " else "Income: ") +
                        BidiUtils.formatCurrency(incomeTotalMinor, settings.currencyCode) +
                        "   •   " + (if (isAr) "مصروف: " else "Expenses: ") +
                        BidiUtils.formatCurrency(expenseTotalMinor, settings.currencyCode)
                )
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = value, style = TabularTextStyles.cardMetric, color = accent)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    values: List<Float>,
    days: List<String>,
    color: Color,
    footer: String? = null
) {
    val maxValue = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                values.forEachIndexed { index, value ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = if (value > 0f) BidiUtils.isolateLtr(formatChartValue(value)) else "",
                            style = TabularTextStyles.compactNumeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((70f * (value / maxValue)).coerceAtLeast(3f).dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(if (value > 0f) color else MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (footer != null) {
                Text(
                    text = footer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatChartValue(value: Float): String =
    if (value >= 100f || value % 1f == 0f) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
