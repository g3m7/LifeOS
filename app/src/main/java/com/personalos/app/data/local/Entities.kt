package com.personalos.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class TaskPriority { LOW, MEDIUM, HIGH, URGENT }
enum class ProjectStatus { ACTIVE, ON_HOLD, COMPLETED, ARCHIVED }
enum class TransactionType { INCOME, EXPENSE }
enum class RepeatRule { NONE, DAILY, WEEKLY, MONTHLY }
enum class ResourceKind { COURSE, BOOK, ARTICLE, LINK, VIDEO }

@Entity(
    tableName = "projects",
    indices = [Index("status")]
)
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val colorHex: Long = 0xFF0F766E,
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val progressPercent: Int = 0,
    val deadlineEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("projectId"), Index("dueAtEpochMillis"), Index("isCompleted")]
)
data class TaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val projectId: String? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val dueAtEpochMillis: Long? = null,
    val reminderAtEpochMillis: Long? = null,
    val notificationId: Int = id.hashCode(),
    val tagsCsv: String = "",
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "schedule_events",
    indices = [Index("startAtEpochMillis")]
)
data class ScheduleEventEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val location: String = "",
    val categoryTag: String = "study",
    val startAtEpochMillis: Long,
    val endAtEpochMillis: Long,
    val isAllDay: Boolean = false,
    val reminderMinutesBefore: Int? = 15,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "focus_sessions",
    indices = [Index("startedAtEpochMillis")]
)
data class FocusSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String,
    val plannedMinutes: Int = 25,
    val actualMinutes: Int = 25,
    val completed: Boolean = true,
    val linkedTaskId: String? = null,
    val startedAtEpochMillis: Long = System.currentTimeMillis(),
    val endedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val metricUnit: String = "%",
    val targetValue: Double = 100.0,
    val currentValue: Double = 0.0,
    val targetDateEpochMillis: Long? = null,
    val isArchived: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetPerWeek: Int = 7,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val isArchived: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["habitId", "epochDay"], unique = true)]
)
data class HabitLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val habitId: String,
    val epochDay: Long,
    val completedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String,
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "resources")
data class ResourceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val urlOrPath: String = "",
    val kind: ResourceKind = ResourceKind.ARTICLE,
    val tagsCsv: String = "",
    val progressPercent: Int = 0,
    val isFavorite: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallet_transactions",
    indices = [Index("occurredAtEpochMillis"), Index("type")]
)
data class WalletTransactionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amountMinorUnits: Long, // Stored in minor units (e.g. piasters/cents) to avoid float drift
    val currencyCode: String = "EGP",
    val type: TransactionType = TransactionType.EXPENSE,
    val category: String = "General",
    val occurredAtEpochMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)

/**
 * Alarm & Widget-ready reminder entity:
 * Supports exact offline alarms (AlarmManager), repeat rules, and source deep-linking.
 */
@Entity(
    tableName = "reminders",
    indices = [Index("triggerAtEpochMillis"), Index("isEnabled"), Index("isCompleted")]
)
data class ReminderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String = "",
    val triggerAtEpochMillis: Long,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val isExactAlarm: Boolean = true,
    val isEnabled: Boolean = true,
    val isCompleted: Boolean = false,
    val notificationId: Int = id.hashCode(),
    val linkedEntityType: String? = null, // "TASK", "EVENT", "HABIT"
    val linkedEntityId: String? = null,
    val lastTriggeredAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)