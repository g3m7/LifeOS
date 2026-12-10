package com.personalos.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.HabitEntity
import com.personalos.app.data.local.ReminderEntity
import com.personalos.app.data.local.TaskEntity
import com.personalos.app.data.security.CardThemePreset
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.data.security.UserSettingsState
import com.personalos.app.ui.TodayUiState
import com.personalos.app.ui.components.AccentGradientCard
import com.personalos.app.ui.components.EmptyStateCard
import com.personalos.app.ui.components.ScreenTopHeader
import com.personalos.app.ui.components.rememberScreenListPadding
import com.personalos.app.ui.navigation.Destination
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.TabularTextStyles
import com.personalos.app.ui.theme.semanticColors
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    state: TodayUiState,
    language: AppLanguage,
    onToggleTask: (TaskEntity) -> Unit,
    onToggleHabit: (HabitEntity) -> Unit,
    onDoneReminder: (ReminderEntity) -> Unit,
    onNavigate: (Destination) -> Unit,
    onLoadSample: () -> Unit
) {
    val isAr = language == AppLanguage.ARABIC
    val isDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val prefsStore = remember(context) { SecurePreferencesStore(context.applicationContext) }
    val settings by prefsStore.settingsFlow.collectAsState(initial = UserSettingsState())
    val scope = rememberCoroutineScope()

    var showPageThemePicker by remember { mutableStateOf(false) }

    val semantic = MaterialTheme.semanticColors
    val todayDate = BidiUtils.formatShortDate(System.currentTimeMillis())
    val pageTheme = settings.resolveThemeFor("TODAY")
    val pulseColors = pageTheme.resolveColors(isDark)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ScreenTopHeader(
                    title = if (isAr) "اليوم" else "Today",
                    subtitle = if (isAr) "ملخص يومك • $todayDate" else "Daily Command Hub • $todayDate"
                )
            }
            IconButton(
                onClick = { showPageThemePicker = !showPageThemePicker },
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = if (isAr) "ثيم الصفحة" else "Page Theme",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (showPageThemePicker) {
            ThemePresetStrip(
                title = if (isAr) "ثيم صفحة اليوم (12 ثيم)" else "Today Page Theme (12 Presets)",
                selected = settings.pageThemes["TODAY"] ?: CardThemePreset.DEFAULT,
                isAr = isAr,
                isDark = isDark,
                onSelect = { preset ->
                    scope.launch { prefsStore.setPageTheme("TODAY", preset) }
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = rememberScreenListPadding(hasFab = false),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AccentGradientCard(
                    startColor = pulseColors?.first ?: semantic.cardGradientStart,
                    endColor = pulseColors?.second ?: semantic.cardGradientEnd,
                    borderColor = pulseColors?.third ?: MaterialTheme.colorScheme.outlineVariant
                ) {
                    Text(
                        text = if (isAr) "نظرة سريعة" else "Daily Pulse",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PulseMetricTile(
                            label = if (isAr) "المهام" else "Open Tasks",
                            value = BidiUtils.isolateLtr("${state.openTasks.size}"),
                            accentColor = if (state.overdueCount > 0) semantic.error else MaterialTheme.colorScheme.primary,
                            onClick = { onNavigate(Destination.TASKS) },
                            modifier = Modifier.weight(1f)
                        )
                        PulseMetricTile(
                            label = if (isAr) "التركيز" else "Focus",
                            value = BidiUtils.isolateLtr("${state.todayFocusMinutes}m"),
                            accentColor = semantic.info,
                            onClick = { onNavigate(Destination.FOCUS) },
                            modifier = Modifier.weight(1f)
                        )
                        PulseMetricTile(
                            label = if (isAr) "التنبيهات" else "Alerts",
                            value = BidiUtils.isolateLtr("${state.pendingReminders.size}"),
                            accentColor = semantic.warning,
                            onClick = { onNavigate(Destination.REMINDERS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        onClick = { onNavigate(Destination.WALLET) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAr) "صافي المحفظة" else "Wallet Net Balance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BidiUtils.formatCurrency(
                                    state.netBalanceMinor,
                                    state.currencyCode,
                                    signed = true
                                ),
                                style = TabularTextStyles.inlineNumeric,
                                color = if (state.netBalanceMinor >= 0) semantic.success else semantic.error
                            )
                        }
                    }
                }
            }

            if (state.openTasks.isEmpty() && state.habits.isEmpty() && state.pendingReminders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.WbSunny,
                        title = if (isAr) "يومك فارغ ومنظم" else "Your Today Hub is Clean",
                        description = if (isAr) {
                            "أضف مهامك أو قم بتحميل البيانات التجريبية من الإعدادات."
                        } else {
                            "Add tasks and reminders, or load the starter dataset to explore Goals & Habits."
                        },
                        actionLabel = if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data",
                        onAction = onLoadSample
                    )
                }
            }

            if (state.openTasks.isNotEmpty()) {
                item {
                    TodaySectionHeader(
                        title = if (isAr) "أولويات المهام" else "Priority Tasks",
                        actionText = if (isAr) "الكل" else "See all",
                        onAction = { onNavigate(Destination.TASKS) }
                    )
                }
                items(state.openTasks.take(4), key = { it.id }) { task ->
                    val taskColors = settings.resolveThemeFor("TODAY", "task_${task.id}").resolveColors(isDark)
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = taskColors?.first ?: MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, taskColors?.third ?: MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        val bgMod = if (taskColors != null) {
                            Modifier.background(Brush.horizontalGradient(listOf(taskColors.first, taskColors.second)))
                        } else Modifier
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(bgMod)
                                .clickable { onToggleTask(task) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.isCompleted,
                                onCheckedChange = { onToggleTask(task) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                task.dueAtEpochMillis?.let { due ->
                                    val isLate = due < System.currentTimeMillis()
                                    Text(
                                        text = "${BidiUtils.formatShortDate(due)} ${BidiUtils.formatTime24h(due)}",
                                        style = TabularTextStyles.compactNumeric,
                                        color = if (isLate) semantic.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.habits.isNotEmpty()) {
                item {
                    TodaySectionHeader(
                        title = if (isAr) "عادات اليوم" else "Daily Habits",
                        actionText = if (isAr) "العادات" else "Manage",
                        onAction = { onNavigate(Destination.HABITS) }
                    )
                }
                items(state.habits.take(4), key = { it.id }) { habit ->
                    val doneToday = habit.id in state.completedHabitIdsToday
                    val habitColors = settings.resolveThemeFor("TODAY", "habit_${habit.id}").resolveColors(isDark)
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = habitColors?.first ?: MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, habitColors?.third ?: MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleHabit(habit) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (doneToday) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = BidiUtils.isolateLtr("${habit.currentStreak}d"),
                                style = TabularTextStyles.compactNumeric,
                                color = semantic.success
                            )
                        }
                    }
                }
            }

            if (state.pendingReminders.isNotEmpty()) {
                item {
                    TodaySectionHeader(
                        title = if (isAr) "التنبيهات القادمة" else "Upcoming Alerts",
                        actionText = if (isAr) "التنبيهات" else "Open",
                        onAction = { onNavigate(Destination.REMINDERS) }
                    )
                }
                items(state.pendingReminders.take(3), key = { it.id }) { rem ->
                    val remColors = settings.resolveThemeFor("TODAY", "rem_${rem.id}").resolveColors(isDark)
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = remColors?.first ?: MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, remColors?.third ?: MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rem.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${BidiUtils.formatShortDate(rem.triggerAtEpochMillis)} ${BidiUtils.formatTime24h(rem.triggerAtEpochMillis)}",
                                    style = TabularTextStyles.compactNumeric,
                                    color = if (rem.triggerAtEpochMillis < System.currentTimeMillis()) {
                                        semantic.error
                                    } else {
                                        semantic.warning
                                    }
                                )
                            }
                            FilledTonalButton(
                                onClick = { onDoneReminder(rem) },
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(if (isAr) "تم" else "Done")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseMetricTile(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = TabularTextStyles.cardMetric,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodaySectionHeader(
    title: String,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onAction) {
            Text(text = actionText)
        }
    }
}