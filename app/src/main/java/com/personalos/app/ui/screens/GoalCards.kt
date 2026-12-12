package com.personalos.app.ui.screens

import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.local.FocusSessionEntity
import com.personalos.app.data.local.GoalEntity
import com.personalos.app.data.local.HabitEntity
import com.personalos.app.data.local.TaskEntity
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import com.personalos.app.ui.components.AppProgressBar
import com.personalos.app.ui.components.CardOverflowMenu
import com.personalos.app.ui.components.ConfirmDeleteDialog
import androidx.compose.material.icons.rounded.Archive
import com.personalos.app.ui.FocusTimerMode
import com.personalos.app.ui.navigation.Destination


@Composable
internal fun GoalsOverviewCard(
    goals: List<GoalEntity>,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
    val avgPercent = remember(goals) {
        if (goals.isEmpty()) 0 else {
            val sum = goals.sumOf { g ->
                if (g.targetValue > 0.0) ((g.currentValue / g.targetValue) * 100.0).coerceIn(0.0, 100.0) else 0.0
            }
            (sum / goals.size).roundToInt()
        }
    }
    val completedCount = goals.count { it.targetValue > 0.0 && it.currentValue >= it.targetValue }

    AccentGradientCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isAr) "متوسط إنجاز الأهداف" else "Overall Goal Progress",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = BidiUtils.isolateLtr("$avgPercent%"),
                    style = TabularTextStyles.heroMetric,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Surface(
                shape = PillShape,
                color = semantic.successContainer
            ) {
                Text(
                    text = if (isAr) {
                        "مكتمل: ${BidiUtils.isolateLtr("$completedCount/${goals.size}")}"
                    } else {
                        "${completedCount}/${goals.size} Done"
                    },
                    style = TabularTextStyles.compactNumeric,
                    color = semantic.onSuccessContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        AppProgressBar(
                progress = (avgPercent / 100f).coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoalProgressCard(
    goal: GoalEntity,
    milestonesText: String,
    isAr: Boolean,
    onIncrement: (Double) -> Unit,
    onToggleMilestoneLine: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val ratio = if (goal.targetValue > 0.0) {
        (goal.currentValue / goal.targetValue).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val percent = (ratio * 100f).roundToInt()
    val isDone = goal.targetValue > 0.0 && goal.currentValue >= goal.targetValue

    Card(
        onClick = onEdit,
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
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                CardOverflowMenu(isAr = isAr, onEdit = onEdit, onDelete = onDelete, notify = com.personalos.app.ui.components.NotifySource("GOAL", goal.id, goal.title, goal.targetDateEpochMillis))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = BidiUtils.isolateLtr(
                        "${formatCleanNumber(goal.currentValue)} / ${formatCleanNumber(goal.targetValue)} ${goal.metricUnit}"
                    ),
                    style = TabularTextStyles.inlineNumeric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = BidiUtils.isolateLtr("$percent%"),
                    style = TabularTextStyles.cardMetric,
                    color = if (isDone) semantic.success else MaterialTheme.colorScheme.primary
                )
            }

            AppProgressBar(
                progress = ratio,
                modifier = Modifier.fillMaxWidth(),
                color = if (isDone) semantic.success else MaterialTheme.colorScheme.primary
            )

            // Milestone checkpoints + optional custom notes
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(25, 50, 75, 100).forEach { milestone ->
                    val reached = percent >= milestone
                    Surface(
                        shape = PillShape,
                        color = if (reached) semantic.successContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = BidiUtils.isolateLtr("$milestone%"),
                            style = TabularTextStyles.compactNumeric,
                            color = if (reached) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                goal.targetDateEpochMillis?.let { targetDate ->
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = BidiUtils.formatFriendlyDate(targetDate, isAr),
                            style = TabularTextStyles.compactNumeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (milestonesText.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                milestonesText.lines().forEachIndexed { idx, raw ->
                    val trimmed = raw.trimStart()
                    val isUnchecked = trimmed.startsWith("[ ] ")
                    val isChecked = trimmed.startsWith("[x] ")
                    if (isUnchecked || isChecked) {
                        val label = trimmed.removePrefix("[ ] ").removePrefix("[x] ")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleMilestoneLine(idx) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isChecked) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else if (raw.isNotBlank()) {
                        Text(
                            text = raw,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val stepSmall = if (goal.targetValue >= 500.0) 100.0 else 1.0
            val stepLarge = if (goal.targetValue >= 500.0) 500.0 else 5.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onIncrement(-stepSmall) },
                    enabled = goal.currentValue > 0.0,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(BidiUtils.isolateLtr("-${formatCleanNumber(stepSmall)}"))
                }
                FilledTonalButton(
                    onClick = { onIncrement(stepSmall) },
                    enabled = !isDone,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(BidiUtils.isolateLtr("+${formatCleanNumber(stepSmall)}"))
                }
                FilledTonalButton(
                    onClick = { onIncrement(stepLarge) },
                    enabled = !isDone,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(BidiUtils.isolateLtr("+${formatCleanNumber(stepLarge)}"))
                }
            }
        }
    }
}

@Composable
internal fun HabitsOverviewCard(
    habits: List<HabitEntity>,
    completedTodayIds: Set<String>,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
    val doneToday = habits.count { it.id in completedTodayIds }
    val ratio = if (habits.isNotEmpty()) doneToday.toFloat() / habits.size.toFloat() else 0f
    val topStreak = habits.maxOfOrNull { it.currentStreak } ?: 0

    AccentGradientCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isAr) "إنجاز عادات اليوم" else "Today's Habit Completion",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = BidiUtils.isolateLtr("$doneToday / ${habits.size}"),
                    style = TabularTextStyles.heroMetric,
                    color = semantic.success
                )
            }
            Surface(
                shape = PillShape,
                color = semantic.warningContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = semantic.onWarningContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isAr) {
                            "أعلى سلسلة ${BidiUtils.isolateLtr("${topStreak}d")}"
                        } else {
                            "Top ${topStreak}d"
                        },
                        style = TabularTextStyles.compactNumeric,
                        color = semantic.onWarningContainer
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        AppProgressBar(
            progress = ratio.coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth(),
            color = semantic.success
        )
    }
}

@Composable
internal fun HabitTrackerCard(
    habit: HabitEntity,
    completedToday: Boolean,
    isAr: Boolean,
    onToggleToday: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val semantic = MaterialTheme.semanticColors
    val weeklyProgress = if (habit.targetPerWeek > 0) {
        ((habit.currentStreak % habit.targetPerWeek).let {
            if (habit.currentStreak > 0 && it == 0) habit.targetPerWeek else it
        }.toFloat() / habit.targetPerWeek.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (completedToday) semantic.success.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleToday)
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (completedToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (completedToday) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = habit.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isAr) {
                                "الهدف: ${BidiUtils.isolateLtr("${habit.targetPerWeek}/أسبوع")} • الأفضل: ${BidiUtils.isolateLtr("${habit.bestStreak}d")}"
                            } else {
                                "Target: ${habit.targetPerWeek}/wk • Best: ${habit.bestStreak}d"
                            },
                            style = TabularTextStyles.compactNumeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = PillShape,
                        color = if (completedToday) semantic.successContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = BidiUtils.isolateLtr("${habit.currentStreak}d"),
                            style = TabularTextStyles.inlineNumeric,
                            color = if (completedToday) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    var menuOpen by remember { mutableStateOf(false) }
                    val sendNotify = com.personalos.app.ui.components.LocalSendToNotifications.current
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = if (isAr) "المزيد" else "More",
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (isAr) "تعديل" else "Edit") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isAr) "أرشفة" else "Archive") },
                                leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onArchive()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isAr) "إرسال لمركز الإشعارات" else "Send to Notification Center") },
                                onClick = { menuOpen = false; sendNotify(com.personalos.app.ui.components.NotifySource("HABIT", habit.id, habit.title, null)) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isAr) "نقل إلى السلة" else "Move to Trash", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                }
                            )
                        }
                    }
                }
            }

            AppProgressBar(
                progress = weeklyProgress,
                modifier = Modifier.fillMaxWidth(),
                color = if (completedToday) semantic.success else MaterialTheme.colorScheme.primary
            )
        }
    }
    if (confirmDelete) {
        ConfirmDeleteDialog(isAr = isAr, onConfirm = onDelete, onDismiss = { confirmDelete = false })
    }
}
