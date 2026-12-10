package com.personalos.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personalos.app.core.scheduler.AndroidReminderScheduler
import com.personalos.app.core.scheduler.ReminderScheduler
import com.personalos.app.data.backup.BackupRepository
import com.personalos.app.data.local.*
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.data.security.UserSettingsState
import com.personalos.app.ui.navigation.Destination
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit

data class TodayUiState(
    val openTasks: List<TaskEntity> = emptyList(),
    val overdueCount: Int = 0,
    val todayEvents: List<ScheduleEventEntity> = emptyList(),
    val pendingReminders: List<ReminderEntity> = emptyList(),
    val todayFocusMinutes: Int = 0,
    val netBalanceMinor: Long = 0L,
    val currencyCode: String = "EGP",
    val habits: List<HabitEntity> = emptyList(),
    val completedHabitIdsToday: Set<String> = emptySet(),
    val goals: List<GoalEntity> = emptyList()
)

enum class TaskGroupKind { OVERDUE, TODAY, UPCOMING, NO_DATE, COMPLETED }

data class TaskGroupUi(
    val kind: TaskGroupKind,
    val items: List<TaskEntity>
)

data class TasksUiState(
    val selectedPriorityFilter: TaskPriority? = null,
    val groups: List<TaskGroupUi> = emptyList(),
    val totalCount: Int = 0,
    val projects: List<ProjectEntity> = emptyList()
)

enum class NoteFilterKind { ALL, PINNED, CHECKLISTS }

data class NotesUiState(
    val filter: NoteFilterKind = NoteFilterKind.ALL,
    val selectedTag: String? = null,
    val availableTags: List<String> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val totalNotesCount: Int = 0
)

enum class ReminderFilterKind { ACTIVE, OVERDUE, COMPLETED }

data class RemindersUiState(
    val filter: ReminderFilterKind = ReminderFilterKind.ACTIVE,
    val reminders: List<ReminderEntity> = emptyList(),
    val activeCount: Int = 0,
    val overdueCount: Int = 0
)

data class BackupFeedback(
    val message: String,
    val isError: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database: AppDatabase = AppDatabase.getInstance(application)
    private val preferencesStore = SecurePreferencesStore(application)
    private val reminderScheduler: ReminderScheduler = AndroidReminderScheduler(application)
    val backupRepository = BackupRepository(
        database = database,
        preferencesStore = preferencesStore,
        reminderScheduler = reminderScheduler
    )

    val settingsState: StateFlow<UserSettingsState> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettingsState())

    private val _currentDestination = MutableStateFlow(Destination.TODAY)
    val currentDestination: StateFlow<Destination> = _currentDestination.asStateFlow()

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private val _feedback = MutableSharedFlow<BackupFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<BackupFeedback> = _feedback.asSharedFlow()

    // Filter states
    private val taskPriorityFilter = MutableStateFlow<TaskPriority?>(null)
    private val noteFilter = MutableStateFlow(NoteFilterKind.ALL)
    private val noteTagFilter = MutableStateFlow<String?>(null)
    private val reminderFilter = MutableStateFlow(ReminderFilterKind.ACTIVE)

    private val todayEpochDay: Long
        get() = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

    private val dayStartMillis: Long
        get() = LocalDate.now(ZoneId.systemDefault())
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private val dayEndMillis: Long
        get() = dayStartMillis + TimeUnit.DAYS.toMillis(1) - 1L

    val todayUiState: StateFlow<TodayUiState> = combine(
        database.taskDao().observeOpenTasks(),
        database.scheduleDao().observeBetween(dayStartMillis, dayEndMillis),
        database.reminderDao().observeAll(),
        database.focusDao().observeTodayMinutes(dayStartMillis),
        database.walletDao().observeNetBalanceMinor(),
        settingsState,
        database.habitDao().observeHabits(),
        database.habitDao().observeLogsForDay(todayEpochDay),
        database.goalDao().observeActive()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val openTasks = values[0] as List<TaskEntity>
        @Suppress("UNCHECKED_CAST")
        val todayEvents = values[1] as List<ScheduleEventEntity>
        @Suppress("UNCHECKED_CAST")
        val allReminders = values[2] as List<ReminderEntity>
        val focusMinutes = values[3] as Int
        val netBalance = values[4] as Long
        val settings = values[5] as UserSettingsState
        @Suppress("UNCHECKED_CAST")
        val habits = values[6] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val todayLogs = values[7] as List<HabitLogEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = values[8] as List<GoalEntity>

        val now = System.currentTimeMillis()
        val overdue = openTasks.count { it.dueAtEpochMillis != null && it.dueAtEpochMillis < now }
        val activeReminders = allReminders.filter { !it.isCompleted && it.isEnabled }

        TodayUiState(
            openTasks = openTasks,
            overdueCount = overdue,
            todayEvents = todayEvents,
            pendingReminders = activeReminders,
            todayFocusMinutes = focusMinutes,
            netBalanceMinor = netBalance,
            currencyCode = settings.currencyCode,
            habits = habits,
            completedHabitIdsToday = todayLogs.map { it.habitId }.toSet(),
            goals = goals
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    val tasksUiState: StateFlow<TasksUiState> = combine(
        database.taskDao().observeAll(),
        database.projectDao().observeAll(),
        taskPriorityFilter
    ) { tasks, projects, priority ->
        val filtered = if (priority == null) tasks else tasks.filter { it.priority == priority }
        val now = System.currentTimeMillis()
        val endToday = dayEndMillis

        val overdue = mutableListOf<TaskEntity>()
        val today = mutableListOf<TaskEntity>()
        val upcoming = mutableListOf<TaskEntity>()
        val noDate = mutableListOf<TaskEntity>()
        val completed = mutableListOf<TaskEntity>()

        filtered.forEach { task ->
            when {
                task.isCompleted -> completed.add(task)
                task.dueAtEpochMillis == null -> noDate.add(task)
                task.dueAtEpochMillis < now -> overdue.add(task)
                task.dueAtEpochMillis <= endToday -> today.add(task)
                else -> upcoming.add(task)
            }
        }

        val groups = buildList {
            if (overdue.isNotEmpty()) add(TaskGroupUi(TaskGroupKind.OVERDUE, overdue))
            if (today.isNotEmpty()) add(TaskGroupUi(TaskGroupKind.TODAY, today))
            if (upcoming.isNotEmpty()) add(TaskGroupUi(TaskGroupKind.UPCOMING, upcoming))
            if (noDate.isNotEmpty()) add(TaskGroupUi(TaskGroupKind.NO_DATE, noDate))
            if (completed.isNotEmpty()) add(TaskGroupUi(TaskGroupKind.COMPLETED, completed))
        }

        TasksUiState(
            selectedPriorityFilter = priority,
            groups = groups,
            totalCount = tasks.size,
            projects = projects
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    val notesUiState: StateFlow<NotesUiState> = combine(
        database.noteDao().observeAll(),
        noteFilter,
        noteTagFilter
    ) { notes, filter, selectedTag ->
        val allTags = notes
            .flatMap { it.tagsCsv.split(',') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val filteredByKind = when (filter) {
            NoteFilterKind.ALL -> notes
            NoteFilterKind.PINNED -> notes.filter { it.isPinned }
            NoteFilterKind.CHECKLISTS -> notes.filter {
                it.body.contains("- [ ]") || it.body.contains("- [x]")
            }
        }

        val finalNotes = if (selectedTag == null) {
            filteredByKind
        } else {
            filteredByKind.filter { note ->
                note.tagsCsv.split(',').any { it.trim().equals(selectedTag, ignoreCase = true) }
            }
        }

        NotesUiState(
            filter = filter,
            selectedTag = selectedTag,
            availableTags = allTags,
            notes = finalNotes,
            totalNotesCount = notes.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    val remindersUiState: StateFlow<RemindersUiState> = combine(
        database.reminderDao().observeAll(),
        reminderFilter
    ) { all, filter ->
        val now = System.currentTimeMillis()
        val active = all.filter { !it.isCompleted }
        val overdue = active.filter { it.triggerAtEpochMillis < now }
        val completed = all.filter { it.isCompleted }

        val visible = when (filter) {
            ReminderFilterKind.ACTIVE -> active
            ReminderFilterKind.OVERDUE -> overdue
            ReminderFilterKind.COMPLETED -> completed
        }

        RemindersUiState(
            filter = filter,
            reminders = visible,
            activeCount = active.size,
            overdueCount = overdue.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RemindersUiState())

    // Live flows for secondary section shells
    val projectsFlow = database.projectDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val scheduleFlow = database.scheduleDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val focusSessionsFlow = database.focusDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val goalsFlow = database.goalDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val habitsFlow = database.habitDao().observeHabits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val habitLogsTodayFlow = database.habitDao().observeLogsForDay(todayEpochDay)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val resourcesFlow = database.resourceDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletTransactionsFlow = database.walletDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletBalanceFlow = database.walletDao().observeNetBalanceMinor()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    fun navigateTo(destination: Destination) {
        _currentDestination.value = destination
    }

    // --- Task actions ---
    fun setTaskPriorityFilter(priority: TaskPriority?) {
        taskPriorityFilter.value = priority
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val next = !task.isCompleted
            database.taskDao().setCompleted(
                id = task.id,
                completed = next,
                completedAt = if (next) now else null,
                updatedAt = now
            )
        }
    }

    fun toggleTaskSubtask(task: TaskEntity, lineIndex: Int) {
        viewModelScope.launch {
            val lines = task.notes.lines().toMutableList()
            if (lineIndex !in lines.indices) return@launch
            val line = lines[lineIndex]
            lines[lineIndex] = when {
                line.trimStart().startsWith("[ ] ") -> line.replaceFirst("[ ] ", "[x] ")
                line.trimStart().startsWith("[x] ") -> line.replaceFirst("[x] ", "[ ] ")
                line.trimStart().startsWith("- [ ] ") -> line.replaceFirst("- [ ] ", "- [x] ")
                line.trimStart().startsWith("- [x] ") -> line.replaceFirst("- [x] ", "- [ ] ")
                else -> line
            }
            database.taskDao().upsert(
                task.copy(
                    notes = lines.joinToString("\n"),
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun quickRescheduleTask(task: TaskEntity, newDueMillis: Long?) {
        viewModelScope.launch {
            database.taskDao().upsert(
                task.copy(
                    dueAtEpochMillis = newDueMillis,
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveTask(
        existing: TaskEntity?,
        title: String,
        subtasksAndNotes: String,
        priority: TaskPriority,
        dueAtEpochMillis: Long?,
        tagsCsv: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = existing?.copy(
                title = title.trim(),
                notes = subtasksAndNotes.trim(),
                priority = priority,
                dueAtEpochMillis = dueAtEpochMillis,
                tagsCsv = tagsCsv.trim(),
                updatedAtEpochMillis = now
            ) ?: TaskEntity(
                title = title.trim(),
                notes = subtasksAndNotes.trim(),
                priority = priority,
                dueAtEpochMillis = dueAtEpochMillis,
                tagsCsv = tagsCsv.trim(),
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            )
            database.taskDao().upsert(entity)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch { database.taskDao().delete(task) }
    }

    // --- Note actions ---
    fun setNoteFilter(filter: NoteFilterKind) {
        noteFilter.value = filter
    }

    fun setNoteTagFilter(tag: String?) {
        noteTagFilter.value = if (noteTagFilter.value == tag) null else tag
    }

    fun toggleNotePinned(note: NoteEntity) {
        viewModelScope.launch {
            database.noteDao().upsert(
                note.copy(
                    isPinned = !note.isPinned,
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleNoteChecklistLine(note: NoteEntity, lineIndex: Int) {
        viewModelScope.launch {
            val lines = note.body.lines().toMutableList()
            if (lineIndex !in lines.indices) return@launch
            val line = lines[lineIndex]
            lines[lineIndex] = when {
                line.trimStart().startsWith("- [ ] ") -> line.replaceFirst("- [ ] ", "- [x] ")
                line.trimStart().startsWith("- [x] ") -> line.replaceFirst("- [x] ", "- [ ] ")
                line.trimStart().startsWith("[ ] ") -> line.replaceFirst("[ ] ", "[x] ")
                line.trimStart().startsWith("[x] ") -> line.replaceFirst("[x] ", "[ ] ")
                else -> line
            }
            database.noteDao().upsert(
                note.copy(
                    body = lines.joinToString("\n"),
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveNote(
        existing: NoteEntity?,
        title: String,
        body: String,
        tagsCsv: String,
        isPinned: Boolean
    ) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = existing?.copy(
                title = title.trim().ifEmpty { "Untitled" },
                body = body.trimEnd(),
                tagsCsv = tagsCsv.trim(),
                isPinned = isPinned,
                updatedAtEpochMillis = now
            ) ?: NoteEntity(
                title = title.trim().ifEmpty { "Untitled" },
                body = body.trimEnd(),
                tagsCsv = tagsCsv.trim(),
                isPinned = isPinned,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            )
            database.noteDao().upsert(entity)
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { database.noteDao().delete(note) }
    }

    // --- Reminder actions ---
    fun setReminderFilter(filter: ReminderFilterKind) {
        reminderFilter.value = filter
    }

    fun markReminderDone(reminder: ReminderEntity) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(reminder.id, reminder.notificationId)
            val nextDone = !reminder.isCompleted
            database.reminderDao().updateStatus(
                id = reminder.id,
                completed = nextDone,
                enabled = !nextDone
            )
        }
    }

    fun snoozeReminder(reminder: ReminderEntity, addMillis: Long) {
        viewModelScope.launch {
            val base = maxOf(System.currentTimeMillis(), reminder.triggerAtEpochMillis)
            val newTrigger = base + addMillis
            val updated = reminder.copy(
                triggerAtEpochMillis = newTrigger,
                isCompleted = false,
                isEnabled = true
            )
            database.reminderDao().upsert(updated)
            reminderScheduler.scheduleReminder(
                reminderId = updated.id,
                notificationId = updated.notificationId,
                title = updated.title,
                body = updated.body,
                triggerAtEpochMillis = newTrigger
            )
        }
    }

    fun rescheduleReminder(reminder: ReminderEntity, newTriggerMillis: Long) {
        viewModelScope.launch {
            val updated = reminder.copy(
                triggerAtEpochMillis = newTriggerMillis,
                isCompleted = false,
                isEnabled = true
            )
            database.reminderDao().upsert(updated)
            reminderScheduler.scheduleReminder(
                reminderId = updated.id,
                notificationId = updated.notificationId,
                title = updated.title,
                body = updated.body,
                triggerAtEpochMillis = newTriggerMillis
            )
        }
    }

    fun saveReminder(
        existing: ReminderEntity?,
        title: String,
        body: String,
        triggerAtEpochMillis: Long,
        repeatRule: RepeatRule
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val entity = existing?.copy(
                title = title.trim(),
                body = body.trim(),
                triggerAtEpochMillis = triggerAtEpochMillis,
                repeatRule = repeatRule,
                isCompleted = false,
                isEnabled = true
            ) ?: ReminderEntity(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                body = body.trim(),
                triggerAtEpochMillis = triggerAtEpochMillis,
                repeatRule = repeatRule,
                isExactAlarm = true,
                isEnabled = true,
                isCompleted = false
            )
            database.reminderDao().upsert(entity)
            reminderScheduler.scheduleReminder(
                reminderId = entity.id,
                notificationId = entity.notificationId,
                title = entity.title,
                body = entity.body,
                triggerAtEpochMillis = entity.triggerAtEpochMillis
            )
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(reminder.id, reminder.notificationId)
            database.reminderDao().delete(reminder)
        }
    }

    // --- Quick Habit & Focus actions ---
    fun toggleHabitForToday(habit: HabitEntity) {
        viewModelScope.launch {
            val day = todayEpochDay
            val existingToday = habitLogsTodayFlow.value.any { it.habitId == habit.id }
            if (existingToday) {
                database.habitDao().removeLog(habit.id, day)
                database.habitDao().upsertHabit(
                    habit.copy(currentStreak = (habit.currentStreak - 1).coerceAtLeast(0))
                )
            } else {
                database.habitDao().upsertLog(
                    HabitLogEntity(habitId = habit.id, epochDay = day)
                )
                val nextStreak = habit.currentStreak + 1
                database.habitDao().upsertHabit(
                    habit.copy(
                        currentStreak = nextStreak,
                        bestStreak = maxOf(habit.bestStreak, nextStreak)
                    )
                )
            }
        }
    }

    fun logCompletedFocusSession(label: String, minutes: Int) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            database.focusDao().upsert(
                FocusSessionEntity(
                    label = label.ifBlank { "Deep Focus" },
                    plannedMinutes = minutes,
                    actualMinutes = minutes,
                    completed = true,
                    startedAtEpochMillis = now - TimeUnit.MINUTES.toMillis(minutes.toLong()),
                    endedAtEpochMillis = now
                )
            )
        }
    }

    // --- Settings, Sample Data & Encrypted Backup ---
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesStore.setLanguage(language) }
    }

    fun setCurrencyCode(code: String) {
        if (code.isBlank()) return
        viewModelScope.launch { preferencesStore.setCurrencyCode(code) }
    }

    fun saveGithubConfig(gistId: String, plainToken: String?) {
        viewModelScope.launch {
            preferencesStore.setGithubGistId(gistId)
            if (!plainToken.isNullOrBlank()) {
                preferencesStore.saveGithubToken(plainToken)
            }
            _feedback.tryEmit(BackupFeedback("GitHub sync settings updated securely"))
        }
    }

    fun clearGithubToken() {
        viewModelScope.launch {
            preferencesStore.saveGithubToken(null)
            _feedback.tryEmit(BackupFeedback("Stored GitHub token removed"))
        }
    }

    fun loadSampleDataset(replaceExisting: Boolean) {
        viewModelScope.launch {
            SampleDataSeeder.loadSampleData(
                database = database,
                reminderScheduler = reminderScheduler,
                replaceExisting = replaceExisting
            )
            _feedback.tryEmit(BackupFeedback("Sample data (including Goals & Habits) loaded"))
        }
    }

    fun exportEncryptedBackup(outputStream: OutputStream, passphrase: String) {
        if (passphrase.length < 6) {
            _feedback.tryEmit(BackupFeedback("Use a passphrase of at least 6 characters", isError = true))
            return
        }
        viewModelScope.launch {
            _backupBusy.value = true
            val result = backupRepository.exportToStream(outputStream, passphrase.toCharArray())
            _backupBusy.value = false
            result.fold(
                onSuccess = { _feedback.tryEmit(BackupFeedback("Encrypted .json backup exported")) },
                onFailure = { _feedback.tryEmit(BackupFeedback(it.message ?: "Export failed", isError = true)) }
            )
        }
    }

    fun importEncryptedBackup(inputStream: InputStream, passphrase: String) {
        if (passphrase.isBlank()) {
            _feedback.tryEmit(BackupFeedback("Enter the backup passphrase", isError = true))
            return
        }
        viewModelScope.launch {
            _backupBusy.value = true
            val result = backupRepository.importFromStream(inputStream, passphrase.toCharArray())
            _backupBusy.value = false
            result.fold(
                onSuccess = { _feedback.tryEmit(BackupFeedback("Encrypted backup restored cleanly")) },
                onFailure = { _feedback.tryEmit(BackupFeedback(it.message ?: "Restore failed", isError = true)) }
            )
        }
    }

    fun pushBackupToGitHub(passphrase: String) {
        if (passphrase.length < 6) {
            _feedback.tryEmit(BackupFeedback("Use a passphrase of at least 6 characters", isError = true))
            return
        }
        viewModelScope.launch {
            _backupBusy.value = true
            val result = backupRepository.pushEncryptedBackupToGitHub(passphrase.toCharArray())
            _backupBusy.value = false
            result.fold(
                onSuccess = { gistId ->
                    _feedback.tryEmit(BackupFeedback("Encrypted backup pushed to Gist $gistId"))
                },
                onFailure = {
                    _feedback.tryEmit(BackupFeedback(it.message ?: "GitHub push failed", isError = true))
                }
            )
        }
    }

    fun pullBackupFromGitHub(passphrase: String) {
        if (passphrase.isBlank()) {
            _feedback.tryEmit(BackupFeedback("Enter the backup passphrase", isError = true))
            return
        }
        viewModelScope.launch {
            _backupBusy.value = true
            val result = backupRepository.pullEncryptedBackupFromGitHub(passphrase.toCharArray())
            _backupBusy.value = false
            result.fold(
                onSuccess = { _feedback.tryEmit(BackupFeedback("Encrypted backup pulled & restored")) },
                onFailure = { _feedback.tryEmit(BackupFeedback(it.message ?: "GitHub pull failed", isError = true)) }
            )
        }
    }
}