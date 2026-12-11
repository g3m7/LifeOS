package com.personalos.app.ui.screens

import com.personalos.app.ui.components.SwipeActionBox
import com.personalos.app.ui.components.LocalShowUndo
import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.TaskEntity
import com.personalos.app.data.local.TaskPriority
import com.personalos.app.data.security.CardThemePreset
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.data.security.TrashedItemRecord
import com.personalos.app.data.security.UserSettingsState
import com.personalos.app.ui.TaskGroupKind
import com.personalos.app.ui.TasksUiState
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
import java.util.concurrent.TimeUnit
import com.personalos.app.ui.components.LocalPreferencesStore
import com.personalos.app.ui.components.LocalUserSettings
import com.personalos.app.ui.theme.LocalIsDarkTheme

@Composable
fun TasksScreen(
    state: TasksUiState,
    language: AppLanguage,
    onSelectPriority: (TaskPriority?) -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onToggleSubtask: (TaskEntity, Int) -> Unit,
    onQuickReschedule: (TaskEntity, Long?) -> Unit,
    onSaveTask: (TaskEntity?, String, String, TaskPriority, Long?, String, String) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onRestoreTask: (TaskEntity) -> Unit = {}
) {
    val isAr = language == AppLanguage.ARABIC
    val isDark = LocalIsDarkTheme.current
    val prefsStore = LocalPreferencesStore.current
    val showUndo = LocalShowUndo.current
    val settings = LocalUserSettings.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)

    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showPageThemePicker by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var itemThemeTarget by remember { mutableStateOf<TaskEntity?>(null) }

    val taskTrashItems = remember(settings.trashItems) {
        settings.trashItems.filter { it.type == "TASK" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    ScreenTopHeader(
                        title = if (isAr) "المهام" else "Tasks",
                        subtitle = if (isAr) {
                            "مجمّعة حسب الأولوية والموعد (${BidiUtils.isolateLtr(state.totalCount.toString())})"
                        } else {
                            "Grouped with subtasks & quick reschedule (${state.totalCount})"
                        }
                    )
                }
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { showPageThemePicker = !showPageThemePicker }) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = if (isAr) "ثيم الصفحة" else "Page Theme",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    BadgedBox(
                        badge = {
                            if (taskTrashItems.isNotEmpty()) {
                                Badge { Text("${taskTrashItems.size}") }
                            }
                        }
                    ) {
                        IconButton(onClick = { showTrashSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = if (isAr) "سلة المهملات" else "Trash",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (showPageThemePicker) {
                ThemePresetStrip(
                    title = if (isAr) "ثيم صفحة المهام (12 ثيم)" else "Tasks Page Theme (12 Presets)",
                    selected = settings.pageThemes["TASKS"] ?: CardThemePreset.DEFAULT,
                    isAr = isAr,
                    isDark = isDark,
                    onSelect = { preset ->
                        scope.launch { prefsStore.setPageTheme("TASKS", preset) }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            FilterChipRow(
                items = listOf<TaskPriority?>(null) + TaskPriority.entries,
                selected = state.selectedPriorityFilter,
                labelFor = { priority ->
                    when (priority) {
                        null -> if (isAr) "الكل" else "All"
                        TaskPriority.LOW -> if (isAr) "منخفضة" else "Low"
                        TaskPriority.MEDIUM -> if (isAr) "متوسطة" else "Medium"
                        TaskPriority.HIGH -> if (isAr) "عالية" else "High"
                        TaskPriority.URGENT -> if (isAr) "عاجل" else "Urgent"
                    }
                },
                onSelect = onSelectPriority,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = rememberScreenListPadding(hasFab = true),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.groups.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircleOutline,
                            title = if (isAr) "لا توجد مهام" else "No Tasks Here",
                            description = if (isAr) {
                                "أضف مهمة جديدة مع مهام فرعية وموعد استحقاق."
                            } else {
                                "Capture a task with checklist subtasks and due timing."
                            },
                            actionLabel = if (isAr) "إضافة مهمة" else "Add Task",
                            onAction = {
                                editingTask = null
                                showSheet = true
                            }
                        )
                    }
                } else {
                    state.groups.forEach { group ->
                        item(key = "header_${group.kind.name}") {
                            TaskGroupHeader(kind = group.kind, count = group.items.size, isAr = isAr)
                        }
                        items(group.items, key = { it.id }) { task ->
                            val resolvedTheme = settings.resolveThemeFor("TASKS", "task_${task.id}")
                            SwipeActionBox(
                                onSwipeRight = { onToggleComplete(task) },
                                onSwipeLeft = { val recId = "task_${task.id}_${System.currentTimeMillis()}"
                                scope.launch {
                                    prefsStore.moveToTrash(
                                        TrashedItemRecord(
                                            id = recId, type = "TASK", title = task.title, body = task.notes,
                                            tagsCsv = task.tagsCsv, extraMeta = task.priority.name,
                                            deletedAtEpochMillis = System.currentTimeMillis()
                                        )
                                    )
                                }
                                onDeleteTask(task)
                                showUndo(
                                    if (isAr) "تم حذف \"${task.title}\"" else "Deleted \"${task.title}\"",
                                    if (isAr) "تراجع" else "Undo"
                                ) {
                                    onRestoreTask(task)
                                    scope.launch { prefsStore.removeFromTrash(recId) }
                                } }
                            ) {
                                TaskCard(
                                task = task,
                                resolvedPreset = resolvedTheme,
                                isDark = isDark,
                                isAr = isAr,
                                onToggleComplete = { onToggleComplete(task) },
                                onToggleSubtask = { lineIdx -> onToggleSubtask(task, lineIdx) },
                                onQuickReschedule = { due -> onQuickReschedule(task, due) },
                                onPickTheme = { itemThemeTarget = task },
                                onEdit = {
                                    editingTask = task
                                    showSheet = true
                                },
                                onDelete = {
                                    scope.launch {
                                        prefsStore.moveToTrash(
                                            TrashedItemRecord(
                                                id = "task_${task.id}_${System.currentTimeMillis()}",
                                                type = "TASK",
                                                title = task.title,
                                                body = task.notes,
                                                tagsCsv = task.tagsCsv,
                                                extraMeta = task.priority.name,
                                                deletedAtEpochMillis = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    onDeleteTask(task)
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
                editingTask = null
                showSheet = true
            },
            icon = Icons.Rounded.Add,
            contentDescription = if (isAr) "إضافة مهمة" else "Add Task",
            visible = fabVisible,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    if (showSheet) {
        val currentItemPreset = editingTask?.let { settings.itemThemes["task_${it.id}"] } ?: CardThemePreset.DEFAULT
        TaskEditorBottomSheet(
            existing = editingTask,
            initialTheme = currentItemPreset,
            isAr = isAr,
            isDark = isDark,
            onDismiss = { showSheet = false },
            onSave = { title, notes, priority, dueMillis, tags, chosenTheme, repeat ->
                editingTask?.let { existing ->
                    scope.launch { prefsStore.setItemTheme("task_${existing.id}", chosenTheme) }
                }
                onSaveTask(editingTask, title, notes, priority, dueMillis, tags, repeat)
                showSheet = false
            }
        )
    }

    itemThemeTarget?.let { target ->
        ItemThemeDialog(
            title = if (isAr) "ثيم المهمة: ${target.title}" else "Task Theme: ${target.title}",
            selected = settings.itemThemes["task_${target.id}"] ?: CardThemePreset.DEFAULT,
            isAr = isAr,
            isDark = isDark,
            onSelect = { preset ->
                scope.launch { prefsStore.setItemTheme("task_${target.id}", preset) }
                itemThemeTarget = null
            },
            onDismiss = { itemThemeTarget = null }
        )
    }

    if (showTrashSheet) {
        TrashModalSheet(
            title = if (isAr) "سلة مهملات المهام" else "Tasks Trash",
            items = taskTrashItems,
            isAr = isAr,
            onRestore = { rec ->
                val prio = runCatching { TaskPriority.valueOf(rec.extraMeta) }.getOrDefault(TaskPriority.MEDIUM)
                onSaveTask(null, rec.title, rec.body, prio, null, rec.tagsCsv, "NONE")
                scope.launch { prefsStore.removeFromTrash(rec.id) }
            },
            onDeleteForever = { rec ->
                scope.launch { prefsStore.removeFromTrash(rec.id) }
            },
            onDismiss = { showTrashSheet = false }
        )
    }
}

@Composable
private fun TaskGroupHeader(kind: TaskGroupKind, count: Int, isAr: Boolean) {
    val semantic = MaterialTheme.semanticColors
    val (label, color) = when (kind) {
        TaskGroupKind.OVERDUE -> (if (isAr) "متأخرة" else "Overdue") to semantic.error
        TaskGroupKind.TODAY -> (if (isAr) "اليوم" else "Today") to semantic.warning
        TaskGroupKind.UPCOMING -> (if (isAr) "قادمة" else "Upcoming") to MaterialTheme.colorScheme.primary
        TaskGroupKind.NO_DATE -> (if (isAr) "بدون موعد" else "Backlog") to MaterialTheme.colorScheme.onSurfaceVariant
        TaskGroupKind.COMPLETED -> (if (isAr) "مكتملة" else "Completed") to semantic.success
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = color)
        Text(
            text = BidiUtils.isolateLtr("$count"),
            style = TabularTextStyles.compactNumeric,
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(
    task: TaskEntity,
    resolvedPreset: CardThemePreset,
    isDark: Boolean,
    isAr: Boolean,
    onToggleComplete: () -> Unit,
    onToggleSubtask: (Int) -> Unit,
    onQuickReschedule: (Long?) -> Unit,
    onPickTheme: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var showRescheduleMenu by remember { mutableStateOf(false) }

    val customColors = resolvedPreset.resolveColors(isDark)
    val cardBorder = customColors?.third ?: MaterialTheme.colorScheme.outlineVariant

    val parsedLines = remember(task.notes) {
        task.notes.lines().mapIndexedNotNull { idx, raw ->
            val trimmed = raw.trimStart()
            when {
                trimmed.startsWith("[ ] ") -> Triple(idx, false, trimmed.removePrefix("[ ] "))
                trimmed.startsWith("[x] ") -> Triple(idx, true, trimmed.removePrefix("[x] "))
                trimmed.startsWith("- [ ] ") -> Triple(idx, false, trimmed.removePrefix("- [ ] "))
                trimmed.startsWith("- [x] ") -> Triple(idx, true, trimmed.removePrefix("- [x] "))
                else -> null
            }
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = customColors?.first ?: MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, cardBorder)
    ) {
        val bgModifier = if (customColors != null) {
            Modifier.background(Brush.horizontalGradient(listOf(customColors.first, customColors.second)))
        } else {
            Modifier
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(bgModifier)
                .clickable(onClick = onEdit)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Checkbox(
                    checked = task.isCompleted,
                    onCheckedChange = { onToggleComplete() }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (task.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PriorityBadge(task.priority, isAr)
                        task.dueAtEpochMillis?.let { due ->
                            val isOverdue = !task.isCompleted && due < System.currentTimeMillis()
                            Surface(
                                shape = PillShape,
                                color = if (isOverdue) semantic.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${BidiUtils.formatFriendlyDateTime(due, isAr)}",
                                    style = TabularTextStyles.compactNumeric,
                                    color = if (isOverdue) semantic.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (task.repeatRule != "NONE") {
                            Text(
                                text = "\u21BB " + when (task.repeatRule) {
                                    "DAILY" -> if (isAr) "يومي" else "Daily"
                                    "WEEKLY" -> if (isAr) "أسبوعي" else "Weekly"
                                    else -> if (isAr) "شهري" else "Monthly"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        task.tagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                            Text(
                                text = BidiUtils.formatTag(tag),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { showRescheduleMenu = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = if (isAr) "خيارات" else "Options"
                        )
                    }
                    DropdownMenu(
                        expanded = showRescheduleMenu,
                        onDismissRequest = { showRescheduleMenu = false }
                    ) {
                        val now = System.currentTimeMillis()
                        DropdownMenuItem(
                            text = { Text(if (isAr) "تغيير ثيم البطاقة" else "Card Theme") },
                            leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                            onClick = {
                                showRescheduleMenu = false
                                onPickTheme()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+3 ساعات" else "In 3 hours") },
                            onClick = {
                                showRescheduleMenu = false
                                onQuickReschedule(now + TimeUnit.HOURS.toMillis(3))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "غداً" else "Tomorrow") },
                            onClick = {
                                showRescheduleMenu = false
                                onQuickReschedule(now + TimeUnit.DAYS.toMillis(1))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "الأسبوع القادم" else "Next week") },
                            onClick = {
                                showRescheduleMenu = false
                                onQuickReschedule(now + TimeUnit.DAYS.toMillis(7))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "إزالة الموعد" else "Clear due date") },
                            onClick = {
                                showRescheduleMenu = false
                                onQuickReschedule(null)
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (isAr) "نقل للسلة" else "Move to Trash", color = semantic.error) },
                            onClick = {
                                showRescheduleMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (parsedLines.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    parsedLines.forEach { (lineIdx, checked, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubtask(lineIdx) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (checked) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: TaskPriority, isAr: Boolean) {
    val semantic = MaterialTheme.semanticColors
    val (label, bg, fg) = when (priority) {
        TaskPriority.LOW -> Triple(if (isAr) "منخفض" else "Low", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        TaskPriority.MEDIUM -> Triple(if (isAr) "متوسط" else "Medium", semantic.infoContainer, semantic.onInfoContainer)
        TaskPriority.HIGH -> Triple(if (isAr) "مهم" else "High", semantic.warningContainer, semantic.onWarningContainer)
        TaskPriority.URGENT -> Triple(if (isAr) "عاجل" else "Urgent", semantic.errorContainer, semantic.onErrorContainer)
    }
    Surface(shape = PillShape, color = bg) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun TaskEditorBottomSheet(
    existing: TaskEntity?,
    initialTheme: CardThemePreset,
    isAr: Boolean,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, TaskPriority, Long?, String, CardThemePreset, String) -> Unit
) {
    var repeat by remember(existing) { mutableStateOf(existing?.repeatRule ?: "NONE") }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var subtasksText by remember(existing) { mutableStateOf(existing?.notes ?: "[ ] ") }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM) }
    var dueOption by remember(existing) {
        mutableIntStateOf(if (existing?.dueAtEpochMillis == null) 0 else 1)
    }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }
    var chosenTheme by remember(existing, initialTheme) { mutableStateOf(initialTheme) }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "مهمة جديدة" else "New Task"
        } else {
            if (isAr) "تعديل المهمة" else "Edit Task"
        },
        saveLabel = if (isAr) "حفظ المهمة" else "Save Task",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = {
            val now = System.currentTimeMillis()
            val resolvedDue = when (dueOption) {
                0 -> null
                1 -> existing?.dueAtEpochMillis ?: (now + TimeUnit.HOURS.toMillis(3))
                2 -> now + TimeUnit.DAYS.toMillis(1)
                else -> now + TimeUnit.DAYS.toMillis(7)
            }
            onSave(title, subtasksText, priority, resolvedDue, tagsCsv, chosenTheme, repeat)
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "عنوان المهمة" else "Task title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = subtasksText,
            onValueChange = { subtasksText = it },
            label = { Text(if (isAr) "مهام فرعية ([ ] عنصر)" else "Subtasks ([ ] item per line)") },
            shape = MaterialTheme.shapes.small,
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        Text(text = if (isAr) "الأولوية" else "Priority", style = MaterialTheme.typography.labelMedium)
        FilterChipRow(
            items = TaskPriority.entries,
            selected = priority,
            labelFor = { it.name },
            onSelect = { priority = it }
        )
        Text(text = if (isAr) "الموعد" else "Schedule", style = MaterialTheme.typography.labelMedium)
        FilterChipRow(
            items = listOf(0, 1, 2, 3),
            selected = dueOption,
            labelFor = { opt ->
                when (opt) {
                    0 -> if (isAr) "بدون" else "None"
                    1 -> if (isAr) "اليوم (+3س)" else "Today (+3h)"
                    2 -> if (isAr) "غداً" else "Tomorrow"
                    else -> if (isAr) "+7 أيام" else "+7 Days"
                }
            },
            onSelect = { dueOption = it }
        )
        Text(text = if (isAr) "التكرار" else "Repeat", style = MaterialTheme.typography.labelMedium)
        FilterChipRow(
            items = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"),
            selected = repeat,
            labelFor = { r ->
                when (r) {
                    "DAILY" -> if (isAr) "يومي" else "Daily"
                    "WEEKLY" -> if (isAr) "أسبوعي" else "Weekly"
                    "MONTHLY" -> if (isAr) "شهري" else "Monthly"
                    else -> if (isAr) "بدون" else "Never"
                }
            },
            onSelect = { repeat = it }
        )
        OutlinedTextField(
            value = tagsCsv,
            onValueChange = { tagsCsv = it },
            label = { Text(if (isAr) "الوسوم (مفصولة بفاصلة)" else "Tags (comma-separated)") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ThemePresetStrip(
            title = if (isAr) "ثيم هذه المهمة" else "Task Card Theme",
            selected = chosenTheme,
            isAr = isAr,
            isDark = isDark,
            onSelect = { chosenTheme = it }
        )
    }
}