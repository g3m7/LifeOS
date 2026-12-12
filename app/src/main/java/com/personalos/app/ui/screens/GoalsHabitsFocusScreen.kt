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
import com.personalos.app.ui.components.modeItems
import com.personalos.app.ui.components.rememberViewMode
import com.personalos.app.ui.components.ViewMode
import com.personalos.app.ui.components.CardOverflowMenu
import com.personalos.app.ui.components.ConfirmDeleteDialog
import androidx.compose.material.icons.rounded.Archive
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
    val trash = com.personalos.app.ui.components.LocalTrash.current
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
    val viewMode = rememberViewMode(activeTab.name)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                viewSection = if (activeTab == GrowthHubTab.FOCUS) null else activeTab.name,
                themeSection = activeTab.name,
                showTrashMenu = true,
                isAr = isAr,
                trashKinds = when (activeTab) {
                    GrowthHubTab.GOALS -> setOf(com.personalos.app.ui.TrashItemKind.GOAL)
                    GrowthHubTab.HABITS -> setOf(com.personalos.app.ui.TrashItemKind.HABIT)
                    GrowthHubTab.FOCUS -> emptySet()
                },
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
                            modeItems(viewMode, goals, key = { it.id }) { goal ->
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
                                        trash?.moveToTrash?.invoke(com.personalos.app.ui.TrashItemKind.GOAL, goal.id, goal.title)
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
                            modeItems(viewMode, habits, key = { it.id }) { habit ->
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
                                    },
                                    onDelete = { trash?.moveToTrash?.invoke(com.personalos.app.ui.TrashItemKind.HABIT, habit.id, habit.title) }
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
