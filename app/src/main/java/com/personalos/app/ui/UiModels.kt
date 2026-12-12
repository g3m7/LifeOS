package com.personalos.app.ui

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.personalos.app.core.security.VaultCrypto
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.personalos.app.core.scheduler.AndroidReminderScheduler
import com.personalos.app.core.scheduler.DailyDigestScheduler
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

enum class TrashItemKind { TASK, PROJECT, EVENT, GOAL, HABIT, NOTE, RESOURCE, WALLET_ACCOUNT, WALLET_TX, WALLET_DEBT, WALLET_BILL, WALLET_CARD, REMINDER }

data class TrashItemUi(
    val id: String,
    val kind: TrashItemKind,
    val title: String,
    val subtitle: String,
    val deletedAtEpochMillis: Long
)

data class BackupFeedback(
    val message: String,
    val isError: Boolean = false
)
