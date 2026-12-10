package com.personalos.app.data.backup

import com.personalos.app.data.local.*
import kotlinx.serialization.Serializable

/**
 * Outer encrypted JSON envelope written to `.json` backup files or GitHub Gist.
 * Contains zero plaintext secrets, tokens, or passwords.
 */
@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "PERSONAL_OS_ENCRYPTED_BACKUP",
    val version: Int = 1,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int,
    val saltBase64: String,
    val ivBase64: String,
    val cipherTextBase64: String,
    val createdAtEpochMillis: Long
)

/**
 * Plaintext payload serialized strictly in memory before AES-GCM encryption.
 * Notice: no passwords, master keys, or GitHub tokens are included here.
 */
@Serializable
data class PersonalOsBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMillis: Long,
    val themeMode: String,
    val languageCode: String,
    val currencyCode: String,
    val projects: List<ProjectBackupDto> = emptyList(),
    val tasks: List<TaskBackupDto> = emptyList(),
    val scheduleEvents: List<ScheduleEventBackupDto> = emptyList(),
    val focusSessions: List<FocusSessionBackupDto> = emptyList(),
    val goals: List<GoalBackupDto> = emptyList(),
    val habits: List<HabitBackupDto> = emptyList(),
    val habitLogs: List<HabitLogBackupDto> = emptyList(),
    val notes: List<NoteBackupDto> = emptyList(),
    val resources: List<ResourceBackupDto> = emptyList(),
    val walletTransactions: List<WalletTransactionBackupDto> = emptyList(),
    val reminders: List<ReminderBackupDto> = emptyList()
)

@Serializable
data class ProjectBackupDto(
    val id: String,
    val title: String,
    val description: String,
    val colorHex: Long,
    val status: String,
    val progressPercent: Int,
    val deadlineEpochMillis: Long?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

@Serializable
data class TaskBackupDto(
    val id: String,
    val title: String,
    val notes: String,
    val projectId: String?,
    val priority: String,
    val isCompleted: Boolean,
    val completedAtEpochMillis: Long?,
    val dueAtEpochMillis: Long?,
    val reminderAtEpochMillis: Long?,
    val notificationId: Int,
    val tagsCsv: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

@Serializable
data class ScheduleEventBackupDto(
    val id: String,
    val title: String,
    val location: String,
    val categoryTag: String,
    val startAtEpochMillis: Long,
    val endAtEpochMillis: Long,
    val isAllDay: Boolean,
    val reminderMinutesBefore: Int?,
    val createdAtEpochMillis: Long
)

@Serializable
data class FocusSessionBackupDto(
    val id: String,
    val label: String,
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val completed: Boolean,
    val linkedTaskId: String?,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long
)

@Serializable
data class GoalBackupDto(
    val id: String,
    val title: String,
    val metricUnit: String,
    val targetValue: Double,
    val currentValue: Double,
    val targetDateEpochMillis: Long?,
    val isArchived: Boolean,
    val createdAtEpochMillis: Long
)

@Serializable
data class HabitBackupDto(
    val id: String,
    val title: String,
    val targetPerWeek: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val reminderHour: Int?,
    val reminderMinute: Int?,
    val isArchived: Boolean,
    val createdAtEpochMillis: Long
)

@Serializable
data class HabitLogBackupDto(
    val id: String,
    val habitId: String,
    val epochDay: Long,
    val completedAtEpochMillis: Long
)

@Serializable
data class NoteBackupDto(
    val id: String,
    val title: String,
    val body: String,
    val tagsCsv: String,
    val isPinned: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

@Serializable
data class ResourceBackupDto(
    val id: String,
    val title: String,
    val urlOrPath: String,
    val kind: String,
    val tagsCsv: String,
    val progressPercent: Int,
    val isFavorite: Boolean,
    val createdAtEpochMillis: Long
)

@Serializable
data class WalletTransactionBackupDto(
    val id: String,
    val title: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val type: String,
    val category: String,
    val occurredAtEpochMillis: Long,
    val note: String
)

@Serializable
data class ReminderBackupDto(
    val id: String,
    val title: String,
    val body: String,
    val triggerAtEpochMillis: Long,
    val repeatRule: String,
    val isExactAlarm: Boolean,
    val isEnabled: Boolean,
    val isCompleted: Boolean,
    val notificationId: Int,
    val linkedEntityType: String?,
    val linkedEntityId: String?,
    val lastTriggeredAtEpochMillis: Long?,
    val createdAtEpochMillis: Long
)

// Mappers
fun ProjectEntity.toDto() = ProjectBackupDto(id, title, description, colorHex, status.name, progressPercent, deadlineEpochMillis, createdAtEpochMillis, updatedAtEpochMillis)
fun ProjectBackupDto.toEntity() = ProjectEntity(id, title, description, colorHex, ProjectStatus.valueOf(status), progressPercent, deadlineEpochMillis, createdAtEpochMillis, updatedAtEpochMillis)

fun TaskEntity.toDto() = TaskBackupDto(id, title, notes, projectId, priority.name, isCompleted, completedAtEpochMillis, dueAtEpochMillis, reminderAtEpochMillis, notificationId, tagsCsv, createdAtEpochMillis, updatedAtEpochMillis)
fun TaskBackupDto.toEntity() = TaskEntity(id, title, notes, projectId, TaskPriority.valueOf(priority), isCompleted, completedAtEpochMillis, dueAtEpochMillis, reminderAtEpochMillis, notificationId, tagsCsv, createdAtEpochMillis, updatedAtEpochMillis)

fun ScheduleEventEntity.toDto() = ScheduleEventBackupDto(id, title, location, categoryTag, startAtEpochMillis, endAtEpochMillis, isAllDay, reminderMinutesBefore, createdAtEpochMillis)
fun ScheduleEventBackupDto.toEntity() = ScheduleEventEntity(id, title, location, categoryTag, startAtEpochMillis, endAtEpochMillis, isAllDay, reminderMinutesBefore, createdAtEpochMillis)

fun FocusSessionEntity.toDto() = FocusSessionBackupDto(id, label, plannedMinutes, actualMinutes, completed, linkedTaskId, startedAtEpochMillis, endedAtEpochMillis)
fun FocusSessionBackupDto.toEntity() = FocusSessionEntity(id, label, plannedMinutes, actualMinutes, completed, linkedTaskId, startedAtEpochMillis, endedAtEpochMillis)

fun GoalEntity.toDto() = GoalBackupDto(id, title, metricUnit, targetValue, currentValue, targetDateEpochMillis, isArchived, createdAtEpochMillis)
fun GoalBackupDto.toEntity() = GoalEntity(id, title, metricUnit, targetValue, currentValue, targetDateEpochMillis, isArchived, createdAtEpochMillis)

fun HabitEntity.toDto() = HabitBackupDto(id, title, targetPerWeek, currentStreak, bestStreak, reminderHour, reminderMinute, isArchived, createdAtEpochMillis)
fun HabitBackupDto.toEntity() = HabitEntity(id, title, targetPerWeek, currentStreak, bestStreak, reminderHour, reminderMinute, isArchived, createdAtEpochMillis)

fun HabitLogEntity.toDto() = HabitLogBackupDto(id, habitId, epochDay, completedAtEpochMillis)
fun HabitLogBackupDto.toEntity() = HabitLogEntity(id, habitId, epochDay, completedAtEpochMillis)

fun NoteEntity.toDto() = NoteBackupDto(id, title, body, tagsCsv, isPinned, createdAtEpochMillis, updatedAtEpochMillis)
fun NoteBackupDto.toEntity() = NoteEntity(id, title, body, tagsCsv, isPinned, createdAtEpochMillis, updatedAtEpochMillis)

fun ResourceEntity.toDto() = ResourceBackupDto(id, title, urlOrPath, kind.name, tagsCsv, progressPercent, isFavorite, createdAtEpochMillis)
fun ResourceBackupDto.toEntity() = ResourceEntity(id, title, urlOrPath, ResourceKind.valueOf(kind), tagsCsv, progressPercent, isFavorite, createdAtEpochMillis)

fun WalletTransactionEntity.toDto() = WalletTransactionBackupDto(id, title, amountMinorUnits, currencyCode, type.name, category, occurredAtEpochMillis, note)
fun WalletTransactionBackupDto.toEntity() = WalletTransactionEntity(id, title, amountMinorUnits, currencyCode, TransactionType.valueOf(type), category, occurredAtEpochMillis, note)

fun ReminderEntity.toDto() = ReminderBackupDto(id, title, body, triggerAtEpochMillis, repeatRule.name, isExactAlarm, isEnabled, isCompleted, notificationId, linkedEntityType, linkedEntityId, lastTriggeredAtEpochMillis, createdAtEpochMillis)
fun ReminderBackupDto.toEntity() = ReminderEntity(id, title, body, triggerAtEpochMillis, RepeatRule.valueOf(repeatRule), isExactAlarm, isEnabled, isCompleted, notificationId, linkedEntityType, linkedEntityId, lastTriggeredAtEpochMillis, createdAtEpochMillis)