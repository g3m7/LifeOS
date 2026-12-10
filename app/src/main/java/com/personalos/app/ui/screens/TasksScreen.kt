package com.personalos.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.TaskEntity
import com.personalos.app.data.local.TaskPriority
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
import java.util.concurrent.TimeUnit

@Composable
fun TasksScreen(
    state: TasksUiState,
    language: AppLanguage,
    onSelectPriority: (TaskPriority?) -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onToggleSubtask: (TaskEntity, Int) -> Unit,
    onQuickReschedule: (TaskEntity, Long?) -> Unit,
    onSaveTask: (TaskEntity?, String, String, TaskPriority, Long?, String) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    val isAr = language == AppLanguage.ARABIC
    val fabBottomPadding = LocalBottomContentPadding.current.calculateBottomPadding()
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                title = if (isAr) "المهام" else "Tasks",
                subtitle = if (isAr) {
                    "مجمّعة حسب الأولوية والموعد (${BidiUtils.isolateLtr(state.totalCount.toString())})"
                } else {
                    "Grouped with subtasks & quick reschedule (${state.totalCount})"
                }
            )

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
                            TaskCard(
                                task = task,
                                isAr = isAr,
                                onToggleComplete = { onToggleComplete(task) },
                                onToggleSubtask = { lineIdx -> onToggleSubtask(task, lineIdx) },
                                onQuickReschedule = { due -> onQuickReschedule(task, due) },
                                onEdit = {
                                    editingTask = task
                                    showSheet = true
                                },
                                onDelete = { onDeleteTask(task) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showSheet = true
            },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = if (isAr) "إضافة مهمة" else "Add Task")
        }
    }

    if (showSheet) {
        TaskEditorBottomSheet(
            existing = editingTask,
            isAr = isAr,
            onDismiss = { showSheet = false },
            onSave = { title, notes, priority, dueMillis, tags ->
                onSaveTask(editingTask, title, notes, priority, dueMillis, tags)
                showSheet = false
            }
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
    isAr: Boolean,
    onToggleComplete: () -> Unit,
    onToggleSubtask: (Int) -> Unit,
    onQuickReschedule: (Long?) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    var showRescheduleMenu by remember { mutableStateOf(false) }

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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                                    text = "${BidiUtils.formatShortDate(due)} ${BidiUtils.formatTime24h(due)}",
                                    style = TabularTextStyles.compactNumeric,
                                    color = if (isOverdue) semantic.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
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
                            Icons.Rounded.Schedule,
                            contentDescription = if (isAr) "إعادة جدولة" else "Reschedule"
                        )
                    }
                    DropdownMenu(
                        expanded = showRescheduleMenu,
                        onDismissRequest = { showRescheduleMenu = false }
                    ) {
                        val now = System.currentTimeMillis()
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
                            text = { Text(if (isAr) "حذف" else "Delete", color = semantic.error) },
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
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, TaskPriority, Long?, String) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var subtasksText by remember(existing) {
        mutableStateOf(existing?.notes ?: "[ ] ")
    }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM) }
    var dueOption by remember(existing) {
        mutableIntStateOf(
            if (existing?.dueAtEpochMillis == null) 0 else 1
        )
    }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }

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
            onSave(title, subtasksText, priority, resolvedDue, tagsCsv)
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
        Text(
            text = if (isAr) "الأولوية" else "Priority",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = TaskPriority.entries,
            selected = priority,
            labelFor = { it.name },
            onSelect = { priority = it }
        )
        Text(
            text = if (isAr) "الموعد" else "Schedule",
            style = MaterialTheme.typography.labelMedium
        )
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
        OutlinedTextField(
            value = tagsCsv,
            onValueChange = { tagsCsv = it },
            label = { Text(if (isAr) "الوسوم (مفصولة بفاصلة)" else "Tags (comma-separated)") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}