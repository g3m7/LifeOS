package com.personalos.app.ui.screens

import com.personalos.app.ui.components.SwipeActionBox
import com.personalos.app.ui.components.LocalShowUndo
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.ReminderEntity
import com.personalos.app.data.local.RepeatRule
import com.personalos.app.ui.ReminderFilterKind
import com.personalos.app.ui.RemindersUiState
import com.personalos.app.ui.components.EmptyStateCard
import com.personalos.app.ui.components.modeItems
import com.personalos.app.ui.components.rememberViewMode
import com.personalos.app.ui.components.ViewMode
import com.personalos.app.ui.components.CardOverflowMenu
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
fun RemindersScreen(
    state: RemindersUiState,
    language: AppLanguage,
    onSelectFilter: (ReminderFilterKind) -> Unit,
    onDone: (ReminderEntity) -> Unit,
    onSnooze: (ReminderEntity, Long) -> Unit,
    onReschedule: (ReminderEntity, Long) -> Unit,
    onSaveReminder: (ReminderEntity?, String, String, Long, RepeatRule) -> Unit,
    onDelete: (ReminderEntity) -> Unit,
    onRestore: (ReminderEntity) -> Unit = {}
) {
    val isAr = language == AppLanguage.ARABIC
    val viewMode = rememberViewMode("REMINDERS")
    val showUndo = LocalShowUndo.current
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                viewSection = "REMINDERS",
                themeSection = "REMINDERS",
                showTrashMenu = true,
                isAr = isAr,
                trashKinds = setOf(com.personalos.app.ui.TrashItemKind.REMINDER),
                title = if (isAr) "التنبيهات" else "Reminders",
                subtitle = if (isAr) {
                    "تنبيهات محلية دقيقة (${BidiUtils.isolateLtr("${state.activeCount}")} نشط)"
                } else {
                    "Offline alarm-ready alerts (${state.activeCount} active)"
                }
            )

            com.personalos.app.ui.navigation.TasksHubTabs(com.personalos.app.ui.navigation.Destination.REMINDERS, isAr)

            FilterChipRow(
                items = ReminderFilterKind.entries,
                selected = state.filter,
                labelFor = { kind ->
                    when (kind) {
                        ReminderFilterKind.ACTIVE -> if (isAr) "النشطة (${state.activeCount})" else "Active (${state.activeCount})"
                        ReminderFilterKind.OVERDUE -> if (isAr) "المتأخرة (${state.overdueCount})" else "Overdue (${state.overdueCount})"
                        ReminderFilterKind.COMPLETED -> if (isAr) "المكتملة" else "Completed"
                    }
                },
                onSelect = onSelectFilter,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = rememberScreenListPadding(hasFab = true),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.reminders.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.NotificationsActive,
                            title = if (isAr) "لا توجد تنبيهات" else "No Alerts in This View",
                            description = if (isAr) {
                                "أنشئ تنبيهاً جديداً للعمل دون إنترنت حتى مع قفل الشاشة."
                            } else {
                                "Create an offline reminder with repeat rules and exact alarm scheduling."
                            },
                            actionLabel = if (isAr) "تنبيه جديد" else "New Reminder",
                            onAction = {
                                editingReminder = null
                                showSheet = true
                            }
                        )
                    }
                } else {
                    modeItems(viewMode, state.reminders, key = { it.id }) { reminder ->
                        SwipeActionBox(
                            onSwipeRight = { onDone(reminder) },
                            onSwipeLeft = { onDelete(reminder)
                            showUndo(
                                if (isAr) "تم حذف التنبيه" else "Reminder deleted",
                                if (isAr) "تراجع" else "Undo"
                            ) { onRestore(reminder) } }
                        ) {
                            ReminderCard(
                            reminder = reminder,
                            isAr = isAr,
                            onDone = { onDone(reminder) },
                            onSnooze = { delta -> onSnooze(reminder, delta) },
                            onReschedule = { target -> onReschedule(reminder, target) },
                            onEdit = {
                                editingReminder = reminder
                                showSheet = true
                            },
                            onDelete = {
                                onDelete(reminder)
                                showUndo(
                                    if (isAr) "تم حذف التنبيه" else "Reminder deleted",
                                    if (isAr) "تراجع" else "Undo"
                                ) { onRestore(reminder) }
                            }
                        )
                        }
                    }
                }
            }
        }

        AppFab(
            onClick = {
                editingReminder = null
                showSheet = true
            },
            icon = Icons.Rounded.AddAlert,
            contentDescription = if (isAr) "تنبيه جديد" else "Add Reminder",
            visible = fabVisible,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    if (showSheet) {
        ReminderEditorBottomSheet(
            existing = editingReminder,
            isAr = isAr,
            onDismiss = { showSheet = false },
            onSave = { title, body, triggerAt, repeat ->
                onSaveReminder(editingReminder, title, body, triggerAt, repeat)
                showSheet = false
            }
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    isAr: Boolean,
    onDone: () -> Unit,
    onSnooze: (Long) -> Unit,
    onReschedule: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val isOverdue = !reminder.isCompleted && reminder.triggerAtEpochMillis < System.currentTimeMillis()
    var showRescheduleMenu by remember { mutableStateOf(false) }

    Card(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverdue) semantic.error.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (reminder.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (reminder.body.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = reminder.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val sourceType = reminder.linkedEntityType
                    val sourceLabel = com.personalos.app.ui.components.NotificationRules.sourceLabel(sourceType, isAr)
                    val sourceDest = com.personalos.app.ui.components.NotificationRules.destinationFor(sourceType)
                    if (sourceLabel.isNotEmpty() && sourceDest != null) {
                        val navigate = com.personalos.app.ui.components.LocalNavigate.current
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = { navigate(sourceDest) },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = (if (isAr) "فتح $sourceLabel" else "Open $sourceLabel"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                CardOverflowMenu(isAr = isAr, onDelete = onDelete)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = PillShape,
                    color = when {
                        reminder.isCompleted -> semantic.successContainer
                        isOverdue -> semantic.errorContainer
                        else -> semantic.warningContainer
                    }
                ) {
                    Text(
                        text = "${BidiUtils.formatFriendlyDateTime(reminder.triggerAtEpochMillis, isAr)}",
                        style = TabularTextStyles.compactNumeric,
                        color = when {
                            reminder.isCompleted -> semantic.onSuccessContainer
                            isOverdue -> semantic.onErrorContainer
                            else -> semantic.onWarningContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (reminder.repeatRule != RepeatRule.NONE) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = reminder.repeatRule.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onDone,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        if (reminder.isCompleted) Icons.Rounded.Replay else Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            reminder.isCompleted && isAr -> "إعادة"
                            reminder.isCompleted -> "Reopen"
                            isAr -> "تم"
                            else -> "Done"
                        }
                    )
                }

                OutlinedButton(
                    onClick = { onSnooze(TimeUnit.MINUTES.toMillis(15)) },
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (isAr) "غفوة 15د" else "Snooze 15m")
                }

                Box {
                    OutlinedButton(
                        onClick = { showRescheduleMenu = true },
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(if (isAr) "جدولة" else "Reschedule")
                    }
                    DropdownMenu(
                        expanded = showRescheduleMenu,
                        onDismissRequest = { showRescheduleMenu = false }
                    ) {
                        val now = System.currentTimeMillis()
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+1 ساعة" else "In 1 hour") },
                            onClick = {
                                showRescheduleMenu = false
                                onReschedule(now + TimeUnit.HOURS.toMillis(1))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+3 ساعات" else "In 3 hours") },
                            onClick = {
                                showRescheduleMenu = false
                                onReschedule(now + TimeUnit.HOURS.toMillis(3))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "غداً" else "Tomorrow") },
                            onClick = {
                                showRescheduleMenu = false
                                onReschedule(now + TimeUnit.DAYS.toMillis(1))
                            }
                        )
                        com.personalos.app.ui.components.NotificationRules.smartTimes(now)
                            .filter { it.third > now + TimeUnit.HOURS.toMillis(3) && it.third != now + TimeUnit.DAYS.toMillis(1) }
                            .forEach { (ar, en, time) ->
                                DropdownMenuItem(
                                    text = { Text(if (isAr) ar else en) },
                                    onClick = {
                                        showRescheduleMenu = false
                                        onReschedule(time)
                                    }
                                )
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderEditorBottomSheet(
    existing: ReminderEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, RepeatRule) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var delayHours by remember(existing) { mutableIntStateOf(1) }
    var repeatRule by remember(existing) { mutableStateOf(existing?.repeatRule ?: RepeatRule.NONE) }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "تنبيه جديد" else "New Reminder"
        } else {
            if (isAr) "تعديل التنبيه" else "Edit Reminder"
        },
        saveLabel = if (isAr) "حفظ التنبيه" else "Save Reminder",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = {
            val trigger = if (existing != null && delayHours == 0) {
                existing.triggerAtEpochMillis
            } else {
                System.currentTimeMillis() + TimeUnit.HOURS.toMillis(delayHours.toLong().coerceAtLeast(1))
            }
            onSave(title, body, trigger, repeatRule)
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "عنوان التنبيه" else "Reminder title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text(if (isAr) "تفاصيل اختيارية" else "Details (optional)") },
            shape = MaterialTheme.shapes.small,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "موعد التنبيه" else "Trigger Offset",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(1, 3, 24),
            selected = delayHours,
            labelFor = { hrs ->
                when (hrs) {
                    1 -> if (isAr) "بعد ساعة" else "+1 Hour"
                    3 -> if (isAr) "بعد 3 ساعات" else "+3 Hours"
                    else -> if (isAr) "غداً" else "+24 Hours"
                }
            },
            onSelect = { delayHours = it }
        )
        Text(
            text = if (isAr) "التكرار" else "Repeat",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = RepeatRule.entries,
            selected = repeatRule,
            labelFor = { it.name },
            onSelect = { repeatRule = it }
        )
    }
}