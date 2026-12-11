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
import com.personalos.app.ui.FocusTimerMode
import com.personalos.app.ui.navigation.Destination

enum class GrowthHubTab { GOALS, HABITS, FOCUS }

@Composable
fun GoalsHabitsFocusScreen(
    viewModel: MainViewModel,
    initialTab: GrowthHubTab = GrowthHubTab.GOALS,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val goals by viewModel.goalsFlow.collectAsStateWithLifecycle()
    val habits by viewModel.habitsFlow.collectAsStateWithLifecycle()
    val habitLogsToday by viewModel.habitLogsTodayFlow.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessionsFlow.collectAsStateWithLifecycle()
    val todayState by viewModel.todayUiState.collectAsStateWithLifecycle()

    val isAr = settings.language == AppLanguage.ARABIC
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)
    val completedHabitIdsToday = remember(habitLogsToday) {
        habitLogsToday.map { it.habitId }.toSet()
    }

    val activeTab = initialTab

    // Goal milestones/notes keyed by goal.id for inline checklist milestones
    val goalMilestonesMap = remember { mutableStateMapOf<String, String>() }

    // Modal bottom sheets state
    var showGoalSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var showHabitSheet by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }

    // Focus timer state (preserved across tab switching within screen)
    // Focus timer state lives in the ViewModel (survives navigation); ticking runs in AppScaffold.
    val timer = viewModel.focusTimer
    var focusMode by timer::mode
    var presetMinutes by timer::presetMinutes
    var countdownRemainingSeconds by timer::countdownRemainingSeconds
    var stopwatchElapsedSeconds by timer::stopwatchElapsedSeconds
    var timerRunning by timer::running
    var focusLabel by timer::label
    var selectedTaskId by timer::selectedTaskId

    val hasFab = activeTab != GrowthHubTab.FOCUS

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                title = when (activeTab) {
                    GrowthHubTab.GOALS -> if (isAr) "الأهداف" else "Goals"
                    GrowthHubTab.HABITS -> if (isAr) "العادات" else "Habits"
                    GrowthHubTab.FOCUS -> if (isAr) "التركيز" else "Focus Timer"
                },
                subtitle = when (activeTab) {
                    GrowthHubTab.GOALS -> if (isAr) {
                        "تتبع الأهداف المرحلية والتقدم"
                    } else {
                        "Targets, milestones & measurable progress"
                    }
                    GrowthHubTab.HABITS -> if (isAr) {
                        "الالتزام اليومي وسلاسل الإنجاز"
                    } else {
                        "Daily check-ins, streaks & weekly cadence"
                    }
                    GrowthHubTab.FOCUS -> if (isAr) {
                        "مؤقت بومودورو وساعة إيقاف مرتبطة بالمهام"
                    } else {
                        "Countdown & stopwatch saved offline to Room"
                    }
                }
            )

            FilterChipRow(
                items = GrowthHubTab.entries,
                selected = activeTab,
                labelFor = { tab ->
                    when (tab) {
                        GrowthHubTab.GOALS -> if (isAr) "الأهداف (${goals.size})" else "Goals (${goals.size})"
                        GrowthHubTab.HABITS -> if (isAr) "العادات (${habits.size})" else "Habits (${habits.size})"
                        GrowthHubTab.FOCUS -> if (isAr) "التركيز" else "Focus"
                    }
                },
                onSelect = { tab ->
                    viewModel.navigateTo(
                        when (tab) {
                            GrowthHubTab.GOALS -> Destination.GOALS
                            GrowthHubTab.HABITS -> Destination.HABITS
                            GrowthHubTab.FOCUS -> Destination.FOCUS
                        }
                    )
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = rememberScreenListPadding(hasFab = hasFab),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    GrowthHubTab.GOALS -> {
                        if (goals.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Flag,
                                    title = if (isAr) "لا توجد أهداف نشطة" else "No Active Goals Yet",
                                    description = if (isAr) {
                                        "حدّد هدفاً قابلاً للقياس مع قيمة مستهدفة وملاحظات مرحلية."
                                    } else {
                                        "Define a measurable study, career, or financial goal with milestones."
                                    },
                                    actionLabel = if (isAr) "إضافة هدف" else "Add Goal",
                                    onAction = {
                                        editingGoal = null
                                        showGoalSheet = true
                                    }
                                )
                            }
                            item {
                                OutlinedButton(
                                    onClick = { viewModel.loadSampleDataset(replaceExisting = false) },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data")
                                }
                            }
                        } else {
                            item {
                                GoalsOverviewCard(
                                    goals = goals,
                                    isAr = isAr
                                )
                            }
                            items(goals, key = { it.id }) { goal ->
                                GoalProgressCard(
                                    goal = goal,
                                    milestonesText = goalMilestonesMap[goal.id].orEmpty(),
                                    isAr = isAr,
                                    onIncrement = { delta ->
                                        coroutineScope.launch {
                                            val next = (goal.currentValue + delta)
                                                .coerceIn(0.0, goal.targetValue.coerceAtLeast(1.0))
                                            database.goalDao().upsert(goal.copy(currentValue = next))
                                        }
                                    },
                                    onToggleMilestoneLine = { lineIdx ->
                                        val current = goalMilestonesMap[goal.id].orEmpty()
                                        val lines = current.lines().toMutableList()
                                        if (lineIdx in lines.indices) {
                                            val line = lines[lineIdx]
                                            lines[lineIdx] = when {
                                                line.trimStart().startsWith("[ ] ") -> line.replaceFirst("[ ] ", "[x] ")
                                                line.trimStart().startsWith("[x] ") -> line.replaceFirst("[x] ", "[ ] ")
                                                else -> line
                                            }
                                            goalMilestonesMap[goal.id] = lines.joinToString("\n")
                                        }
                                    },
                                    onEdit = {
                                        editingGoal = goal
                                        showGoalSheet = true
                                    },
                                    onDelete = {
                                        coroutineScope.launch {
                                            database.goalDao().delete(goal)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    GrowthHubTab.HABITS -> {
                        if (habits.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Repeat,
                                    title = if (isAr) "لا توجد عادات يومية" else "No Habits Tracked Yet",
                                    description = if (isAr) {
                                        "أضف عادة يومية أو أسبوعية لمتابعة السلسلة والالتزام."
                                    } else {
                                        "Build daily consistency with streak tracking and weekly frequency targets."
                                    },
                                    actionLabel = if (isAr) "إضافة عادة" else "Add Habit",
                                    onAction = {
                                        editingHabit = null
                                        showHabitSheet = true
                                    }
                                )
                            }
                            item {
                                OutlinedButton(
                                    onClick = { viewModel.loadSampleDataset(replaceExisting = false) },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data")
                                }
                            }
                        } else {
                            item {
                                HabitsOverviewCard(
                                    habits = habits,
                                    completedTodayIds = completedHabitIdsToday,
                                    isAr = isAr
                                )
                            }
                            items(habits, key = { it.id }) { habit ->
                                val completedToday = habit.id in completedHabitIdsToday
                                HabitTrackerCard(
                                    habit = habit,
                                    completedToday = completedToday,
                                    isAr = isAr,
                                    onToggleToday = { viewModel.toggleHabitForToday(habit) },
                                    onEdit = {
                                        editingHabit = habit
                                        showHabitSheet = true
                                    },
                                    onArchive = {
                                        coroutineScope.launch {
                                            database.habitDao().upsertHabit(habit.copy(isArchived = true))
                                        }
                                    }
                                )
                            }
                        }
                    }

                    GrowthHubTab.FOCUS -> {
                        item {
                            FocusTimerCard(
                                mode = focusMode,
                                presetMinutes = presetMinutes,
                                countdownRemainingSeconds = countdownRemainingSeconds,
                                stopwatchElapsedSeconds = stopwatchElapsedSeconds,
                                running = timerRunning,
                                label = focusLabel,
                                openTasks = todayState.openTasks,
                                selectedTaskId = selectedTaskId,
                                todayFocusMinutes = todayState.todayFocusMinutes,
                                isAr = isAr,
                                onModeChange = { nextMode ->
                                    timerRunning = false
                                    focusMode = nextMode
                                },
                                onSelectPreset = { mins ->
                                    timerRunning = false
                                    presetMinutes = mins
                                    countdownRemainingSeconds = mins * 60
                                },
                                onLabelChange = { focusLabel = it },
                                onSelectTask = { task ->
                                    if (selectedTaskId == task.id) {
                                        selectedTaskId = null
                                    } else {
                                        selectedTaskId = task.id
                                        focusLabel = task.title
                                    }
                                },
                                onToggleRun = { timerRunning = !timerRunning },
                                onReset = {
                                    timerRunning = false
                                    if (focusMode == FocusTimerMode.COUNTDOWN) {
                                        countdownRemainingSeconds = presetMinutes * 60
                                    } else {
                                        stopwatchElapsedSeconds = 0
                                    }
                                },
                                onCompleteAndSave = {
                                    timerRunning = false
                                    val elapsedMinutes = if (focusMode == FocusTimerMode.COUNTDOWN) {
                                        val spentSec = (presetMinutes * 60 - countdownRemainingSeconds).coerceAtLeast(60)
                                        (spentSec / 60).coerceAtLeast(1)
                                    } else {
                                        (stopwatchElapsedSeconds / 60).coerceAtLeast(1)
                                    }
                                    val resolvedLabel = focusLabel.ifBlank {
                                        if (isAr) "جلسة تركيز" else "Focus Session"
                                    }
                                    val now = System.currentTimeMillis()
                                    if (selectedTaskId != null) {
                                        coroutineScope.launch {
                                            database.focusDao().upsert(
                                                FocusSessionEntity(
                                                    label = resolvedLabel,
                                                    plannedMinutes = if (focusMode == FocusTimerMode.COUNTDOWN) presetMinutes else elapsedMinutes,
                                                    actualMinutes = elapsedMinutes,
                                                    completed = true,
                                                    linkedTaskId = selectedTaskId,
                                                    startedAtEpochMillis = now - TimeUnit.MINUTES.toMillis(elapsedMinutes.toLong()),
                                                    endedAtEpochMillis = now
                                                )
                                            )
                                        }
                                    } else {
                                        viewModel.logCompletedFocusSession(resolvedLabel, elapsedMinutes)
                                    }
                                    countdownRemainingSeconds = presetMinutes * 60
                                    stopwatchElapsedSeconds = 0
                                }
                            )
                        }

                        item {
                            Text(
                                text = if (isAr) "الجلسات المحفوظة" else "Saved Sessions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (focusSessions.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Timer,
                                    title = if (isAr) "لا توجد جلسات مسجلة" else "No Focus Sessions Logged",
                                    description = if (isAr) {
                                        "ابدأ المؤقت بالأعلى واحفظ جلساتك لإحصاء دقائق التركيز اليومية."
                                    } else {
                                        "Start the timer above and complete a session to build your focus history."
                                    }
                                )
                            }
                        } else {
                            items(focusSessions, key = { it.id }) { session ->
                                FocusSessionHistoryCard(session = session, isAr = isAr)
                            }
                        }
                    }
                }
            }
        }

        if (hasFab) {
            AppFab(
                onClick = {
                    when (activeTab) {
                        GrowthHubTab.GOALS -> {
                            editingGoal = null
                            showGoalSheet = true
                        }
                        GrowthHubTab.HABITS -> {
                            editingHabit = null
                            showHabitSheet = true
                        }
                        GrowthHubTab.FOCUS -> Unit
                    }
                },
                icon = Icons.Rounded.Add,
                contentDescription = if (isAr) "إضافة" else "Add",
                visible = fabVisible,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }

    if (showGoalSheet) {
        GoalEditorBottomSheet(
            existing = editingGoal,
            existingMilestones = editingGoal?.let { goalMilestonesMap[it.id].orEmpty() }.orEmpty(),
            isAr = isAr,
            onDismiss = { showGoalSheet = false },
            onSave = { title, unit, current, target, dueDays, milestones ->
                coroutineScope.launch {
                    val dueMillis = dueDays?.let {
                        System.currentTimeMillis() + TimeUnit.DAYS.toMillis(it.toLong())
                    }
                    val saved = editingGoal?.copy(
                        title = title,
                        metricUnit = unit,
                        currentValue = current,
                        targetValue = target,
                        targetDateEpochMillis = dueMillis ?: editingGoal?.targetDateEpochMillis
                    ) ?: GoalEntity(
                        title = title,
                        metricUnit = unit,
                        currentValue = current,
                        targetValue = target,
                        targetDateEpochMillis = dueMillis
                    )
                    database.goalDao().upsert(saved)
                    if (milestones.isNotBlank()) {
                        goalMilestonesMap[saved.id] = milestones.trim()
                    } else {
                        goalMilestonesMap.remove(saved.id)
                    }
                    showGoalSheet = false
                }
            }
        )
    }

    if (showHabitSheet) {
        HabitEditorBottomSheet(
            existing = editingHabit,
            isAr = isAr,
            onDismiss = { showHabitSheet = false },
            onSave = { title, targetPerWeek ->
                coroutineScope.launch {
                    val saved = editingHabit?.copy(
                        title = title,
                        targetPerWeek = targetPerWeek
                    ) ?: HabitEntity(
                        title = title,
                        targetPerWeek = targetPerWeek
                    )
                    database.habitDao().upsertHabit(saved)
                    showHabitSheet = false
                }
            }
        )
    }
}

@Composable
private fun GoalsOverviewCard(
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
private fun GoalProgressCard(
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = if (isAr) "تعديل" else "Edit",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun HabitsOverviewCard(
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
private fun HabitTrackerCard(
    habit: HabitEntity,
    completedToday: Boolean,
    isAr: Boolean,
    onToggleToday: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit
) {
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
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onArchive()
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
}

@Composable
private fun FocusTimerCard(
    mode: FocusTimerMode,
    presetMinutes: Int,
    countdownRemainingSeconds: Int,
    stopwatchElapsedSeconds: Int,
    running: Boolean,
    label: String,
    openTasks: List<TaskEntity>,
    selectedTaskId: String?,
    todayFocusMinutes: Int,
    isAr: Boolean,
    onModeChange: (FocusTimerMode) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onLabelChange: (String) -> Unit,
    onSelectTask: (TaskEntity) -> Unit,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onCompleteAndSave: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val displaySeconds = if (mode == FocusTimerMode.COUNTDOWN) {
        countdownRemainingSeconds
    } else {
        stopwatchElapsedSeconds
    }
    val countdownRatio = if (mode == FocusTimerMode.COUNTDOWN && presetMinutes > 0) {
        (countdownRemainingSeconds.toFloat() / (presetMinutes * 60f)).coerceIn(0f, 1f)
    } else {
        1f
    }

    AccentGradientCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isAr) "إجمالي اليوم" else "Today Focused",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(shape = PillShape, color = semantic.infoContainer) {
                Text(
                    text = BidiUtils.isolateLtr("${todayFocusMinutes}m"),
                    style = TabularTextStyles.compactNumeric,
                    color = semantic.onInfoContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FilterChipRow(
            items = FocusTimerMode.entries,
            selected = mode,
            labelFor = { m ->
                when (m) {
                    FocusTimerMode.COUNTDOWN -> if (isAr) "عد تنازلي" else "Countdown"
                    FocusTimerMode.STOPWATCH -> if (isAr) "ساعة إيقاف" else "Stopwatch"
                }
            },
            onSelect = onModeChange
        )

        if (mode == FocusTimerMode.COUNTDOWN) {
            Spacer(modifier = Modifier.height(8.dp))
            FilterChipRow(
                items = listOf(15, 25, 45, 60),
                selected = presetMinutes,
                labelFor = { mins -> BidiUtils.isolateLtr("${mins}m") },
                onSelect = onSelectPreset
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val ringTrack = MaterialTheme.colorScheme.surfaceVariant
        val ringColor = semantic.info
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                    val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(
                        color = ringTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * countdownRatio,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = stroke,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    )
                }
                Text(
                    text = BidiUtils.formatTimer(displaySeconds),
                    style = TabularTextStyles.heroMetric.copy(fontSize = 48.sp, lineHeight = 56.sp),
                    color = semantic.info,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = label,
            onValueChange = onLabelChange,
            label = { Text(if (isAr) "المهمة أو التصنيف" else "Task or focus category") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (openTasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isAr) "ربط بمهمة مفتوحة" else "Link Open Task",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            FilterChipRow(
                items = openTasks.take(5),
                selected = openTasks.firstOrNull { it.id == selectedTaskId },
                labelFor = { it?.title ?: "" },
                onSelect = { task -> if (task != null) onSelectTask(task) }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onToggleRun,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        running && isAr -> "إيقاف"
                        running -> "Pause"
                        isAr -> "ابدأ"
                        else -> "Start"
                    }
                )
            }

            OutlinedButton(
                onClick = onReset,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = if (isAr) "إعادة" else "Reset",
                    modifier = Modifier.size(18.dp)
                )
            }

            FilledTonalButton(
                onClick = onCompleteAndSave,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isAr) "حفظ" else "Complete")
            }
        }
    }
}

@Composable
private fun FocusSessionHistoryCard(
    session: FocusSessionEntity,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${BidiUtils.formatFriendlyDateTime(session.startedAtEpochMillis, isAr)}",
                    style = TabularTextStyles.compactNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(shape = PillShape, color = semantic.infoContainer) {
                Text(
                    text = if (isAr) {
                        "${BidiUtils.isolateLtr("${session.actualMinutes}")} د"
                    } else {
                        BidiUtils.isolateLtr("${session.actualMinutes}m")
                    },
                    style = TabularTextStyles.inlineNumeric,
                    color = semantic.onInfoContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun GoalEditorBottomSheet(
    existing: GoalEntity?,
    existingMilestones: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Int?, String) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var unit by remember(existing) { mutableStateOf(existing?.metricUnit ?: "%") }
    var currentText by remember(existing) {
        mutableStateOf(existing?.let { formatCleanNumber(it.currentValue) } ?: "0")
    }
    var targetText by remember(existing) {
        mutableStateOf(existing?.let { formatCleanNumber(it.targetValue) } ?: "100")
    }
    var dueDays by remember(existing) { mutableStateOf<Int?>(30) }
    var milestonesText by remember(existing, existingMilestones) {
        mutableStateOf(existingMilestones.ifBlank { "[ ] " })
    }

    val parsedCurrent = parseDoubleSafe(currentText)
    val parsedTarget = parseDoubleSafe(targetText)?.takeIf { it > 0.0 }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "هدف جديد" else "New Goal"
        } else {
            if (isAr) "تعديل الهدف" else "Edit Goal"
        },
        saveLabel = if (isAr) "حفظ الهدف" else "Save Goal",
        saveEnabled = title.isNotBlank() && parsedCurrent != null && parsedTarget != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(
                title.trim(),
                unit.trim().ifEmpty { "%" },
                (parsedCurrent ?: 0.0).coerceAtLeast(0.0),
                parsedTarget ?: 100.0,
                dueDays,
                milestonesText
            )
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "عنوان الهدف" else "Goal title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = currentText,
                onValueChange = { currentText = it },
                label = { Text(if (isAr) "الحالي" else "Current") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it },
                label = { Text(if (isAr) "المستهدف" else "Target") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it },
                label = { Text(if (isAr) "الوحدة" else "Unit") },
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }
        Text(
            text = if (isAr) "الإطار الزمني" else "Target Horizon",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf<Int?>(null, 30, 90, 180),
            selected = dueDays,
            labelFor = { d ->
                when (d) {
                    null -> if (isAr) "مفتوح" else "Open"
                    30 -> if (isAr) "30 يوماً" else "30 Days"
                    90 -> if (isAr) "90 يوماً" else "90 Days"
                    else -> if (isAr) "6 أشهر" else "6 Months"
                }
            },
            onSelect = { dueDays = it }
        )
        OutlinedTextField(
            value = milestonesText,
            onValueChange = { milestonesText = it },
            label = { Text(if (isAr) "مراحل / ملاحظات ([ ] مرحلة)" else "Milestones / notes ([ ] step)") },
            shape = MaterialTheme.shapes.small,
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun HabitEditorBottomSheet(
    existing: HabitEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var targetPerWeek by remember(existing) { mutableIntStateOf(existing?.targetPerWeek ?: 7) }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "عادة جديدة" else "New Habit"
        } else {
            if (isAr) "تعديل العادة" else "Edit Habit"
        },
        saveLabel = if (isAr) "حفظ العادة" else "Save Habit",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = { onSave(title.trim(), targetPerWeek) }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "اسم العادة" else "Habit title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "الهدف الأسبوعي (أيام في الأسبوع)" else "Weekly Frequency Target",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(3, 4, 5, 6, 7),
            selected = targetPerWeek,
            labelFor = { days ->
                if (isAr) {
                    "${BidiUtils.isolateLtr("$days")}/أسبوع"
                } else {
                    "$days / week"
                }
            },
            onSelect = { targetPerWeek = it }
        )
    }
}

private fun formatCleanNumber(value: Double): String {
    val formatter = DecimalFormat("0.##", DecimalFormatSymbols(Locale.US))
    return formatter.format(value)
}

private fun parseDoubleSafe(raw: String): Double? {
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
    return normalized.toDoubleOrNull()
}