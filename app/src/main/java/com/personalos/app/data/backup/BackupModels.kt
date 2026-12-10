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
    val version: Int = 2,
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
    val schemaVersion: Int = 2,
    val exportedAtEpochMillis: Long,
    val themeMode: String,
    val languageCode: String,
    val currencyCode: String,
    val globalThemeId: String = "emerald",
    val pageThemes: Map<String, String> = emptyMap(),
    val projects: List<ProjectBackupDto> = emptyList(),
    val tasks: List<TaskBackupDto> = emptyList(),
    val scheduleEvents: List<ScheduleEventBackupDto> = emptyList(),
    val focusSessions: List<FocusSessionBackupDto> = emptyList(),
    val goals: List<GoalBackupDto> = emptyList(),
    val habits: List<HabitBackupDto> = emptyList(),
    val habitLogs: List<HabitLogBackupDto> = emptyList(),
    val notes: List<NoteBackupDto> = emptyList(),
    val resources: List<ResourceBackupDto> = emptyList(),
    val walletAccounts: List<WalletAccountBackupDto> = emptyList(),
    val walletTransactions: List<WalletTransactionBackupDto> = emptyList(),
    val walletDebts: List<WalletDebtBackupDto> = emptyList(),
    val walletBills: List<WalletBillBackupDto> = emptyList(),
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val themeId: String? = null,
    val attachmentsJson: String = "[]",
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long
)

@Serializable
data class WalletAccountBackupDto(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val kind: String,
    val balanceMinorUnits: Long,
    val currencyCode: String,
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

@Serializable
data class WalletTransactionBackupDto(
    val id: String,
    val title: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val type: String,
    val category: String,
    val accountId: String? = null,
    val occurredAtEpochMillis: Long,
    val note: String,
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null
)

@Serializable
data class WalletDebtBackupDto(
    val id: String,
    val personOrEntity: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val kind: String,
    val dueAtEpochMillis: Long? = null,
    val isSettled: Boolean = false,
    val note: String = "",
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long
)

@Serializable
data class WalletBillBackupDto(
    val id: String,
    val title: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val dueAtEpochMillis: Long,
    val repeatRule: String = RepeatRule.MONTHLY.name,
    val isPaid: Boolean = false,
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long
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
    val themeId: String? = null,
    val isSample: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long
)

// Mappers (Named arguments prevent positional mismatches across schema updates)
fun ProjectEntity.toDto() = ProjectBackupDto(
    id = id,
    title = title,
    description = description,
    colorHex = colorHex,
    status = status.name,
    progressPercent = progressPercent,
    deadlineEpochMillis = deadlineEpochMillis,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun ProjectBackupDto.toEntity() = ProjectEntity(
    id = id,
    title = title,
    description = description,
    colorHex = colorHex,
    status = ProjectStatus.valueOf(status),
    progressPercent = progressPercent,
    deadlineEpochMillis = deadlineEpochMillis,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun TaskEntity.toDto() = TaskBackupDto(
    id = id,
    title = title,
    notes = notes,
    projectId = projectId,
    priority = priority.name,
    isCompleted = isCompleted,
    completedAtEpochMillis = completedAtEpochMillis,
    dueAtEpochMillis = dueAtEpochMillis,
    reminderAtEpochMillis = reminderAtEpochMillis,
    notificationId = notificationId,
    tagsCsv = tagsCsv,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun TaskBackupDto.toEntity() = TaskEntity(
    id = id,
    title = title,
    notes = notes,
    projectId = projectId,
    priority = TaskPriority.valueOf(priority),
    isCompleted = isCompleted,
    completedAtEpochMillis = completedAtEpochMillis,
    dueAtEpochMillis = dueAtEpochMillis,
    reminderAtEpochMillis = reminderAtEpochMillis,
    notificationId = notificationId,
    tagsCsv = tagsCsv,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun ScheduleEventEntity.toDto() = ScheduleEventBackupDto(
    id = id,
    title = title,
    location = location,
    categoryTag = categoryTag,
    startAtEpochMillis = startAtEpochMillis,
    endAtEpochMillis = endAtEpochMillis,
    isAllDay = isAllDay,
    reminderMinutesBefore = reminderMinutesBefore,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun ScheduleEventBackupDto.toEntity() = ScheduleEventEntity(
    id = id,
    title = title,
    location = location,
    categoryTag = categoryTag,
    startAtEpochMillis = startAtEpochMillis,
    endAtEpochMillis = endAtEpochMillis,
    isAllDay = isAllDay,
    reminderMinutesBefore = reminderMinutesBefore,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun FocusSessionEntity.toDto() = FocusSessionBackupDto(
    id = id,
    label = label,
    plannedMinutes = plannedMinutes,
    actualMinutes = actualMinutes,
    completed = completed,
    linkedTaskId = linkedTaskId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    startedAtEpochMillis = startedAtEpochMillis,
    endedAtEpochMillis = endedAtEpochMillis
)

fun FocusSessionBackupDto.toEntity() = FocusSessionEntity(
    id = id,
    label = label,
    plannedMinutes = plannedMinutes,
    actualMinutes = actualMinutes,
    completed = completed,
    linkedTaskId = linkedTaskId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    startedAtEpochMillis = startedAtEpochMillis,
    endedAtEpochMillis = endedAtEpochMillis
)

fun GoalEntity.toDto() = GoalBackupDto(
    id = id,
    title = title,
    metricUnit = metricUnit,
    targetValue = targetValue,
    currentValue = currentValue,
    targetDateEpochMillis = targetDateEpochMillis,
    isArchived = isArchived,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun GoalBackupDto.toEntity() = GoalEntity(
    id = id,
    title = title,
    metricUnit = metricUnit,
    targetValue = targetValue,
    currentValue = currentValue,
    targetDateEpochMillis = targetDateEpochMillis,
    isArchived = isArchived,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun HabitEntity.toDto() = HabitBackupDto(
    id = id,
    title = title,
    targetPerWeek = targetPerWeek,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    isArchived = isArchived,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun HabitBackupDto.toEntity() = HabitEntity(
    id = id,
    title = title,
    targetPerWeek = targetPerWeek,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    isArchived = isArchived,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun HabitLogEntity.toDto() = HabitLogBackupDto(
    id = id,
    habitId = habitId,
    epochDay = epochDay,
    completedAtEpochMillis = completedAtEpochMillis
)

fun HabitLogBackupDto.toEntity() = HabitLogEntity(
    id = id,
    habitId = habitId,
    epochDay = epochDay,
    completedAtEpochMillis = completedAtEpochMillis
)

fun NoteEntity.toDto() = NoteBackupDto(
    id = id,
    title = title,
    body = body,
    tagsCsv = tagsCsv,
    isPinned = isPinned,
    themeId = themeId,
    attachmentsJson = attachmentsJson,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun NoteBackupDto.toEntity() = NoteEntity(
    id = id,
    title = title,
    body = body,
    tagsCsv = tagsCsv,
    isPinned = isPinned,
    themeId = themeId,
    attachmentsJson = attachmentsJson,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun ResourceEntity.toDto() = ResourceBackupDto(
    id = id,
    title = title,
    urlOrPath = urlOrPath,
    kind = kind.name,
    tagsCsv = tagsCsv,
    progressPercent = progressPercent,
    isFavorite = isFavorite,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun ResourceBackupDto.toEntity() = ResourceEntity(
    id = id,
    title = title,
    urlOrPath = urlOrPath,
    kind = ResourceKind.valueOf(kind),
    tagsCsv = tagsCsv,
    progressPercent = progressPercent,
    isFavorite = isFavorite,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun WalletAccountEntity.toDto() = WalletAccountBackupDto(
    id = id,
    name = name,
    subtitle = subtitle,
    kind = kind.name,
    balanceMinorUnits = balanceMinorUnits,
    currencyCode = currencyCode,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun WalletAccountBackupDto.toEntity() = WalletAccountEntity(
    id = id,
    name = name,
    subtitle = subtitle,
    kind = runCatching { AccountKind.valueOf(kind) }.getOrDefault(AccountKind.CASH),
    balanceMinorUnits = balanceMinorUnits,
    currencyCode = currencyCode,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun WalletTransactionEntity.toDto() = WalletTransactionBackupDto(
    id = id,
    title = title,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    type = type.name,
    category = category,
    accountId = accountId,
    occurredAtEpochMillis = occurredAtEpochMillis,
    note = note,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis
)

fun WalletTransactionBackupDto.toEntity() = WalletTransactionEntity(
    id = id,
    title = title,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    type = TransactionType.valueOf(type),
    category = category,
    accountId = accountId,
    occurredAtEpochMillis = occurredAtEpochMillis,
    note = note,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis
)

fun WalletDebtEntity.toDto() = WalletDebtBackupDto(
    id = id,
    personOrEntity = personOrEntity,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    kind = kind.name,
    dueAtEpochMillis = dueAtEpochMillis,
    isSettled = isSettled,
    note = note,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun WalletDebtBackupDto.toEntity() = WalletDebtEntity(
    id = id,
    personOrEntity = personOrEntity,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    kind = runCatching { DebtKind.valueOf(kind) }.getOrDefault(DebtKind.RECEIVABLE),
    dueAtEpochMillis = dueAtEpochMillis,
    isSettled = isSettled,
    note = note,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun WalletBillEntity.toDto() = WalletBillBackupDto(
    id = id,
    title = title,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    dueAtEpochMillis = dueAtEpochMillis,
    repeatRule = repeatRule.name,
    isPaid = isPaid,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun WalletBillBackupDto.toEntity() = WalletBillEntity(
    id = id,
    title = title,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    dueAtEpochMillis = dueAtEpochMillis,
    repeatRule = runCatching { RepeatRule.valueOf(repeatRule) }.getOrDefault(RepeatRule.MONTHLY),
    isPaid = isPaid,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun ReminderEntity.toDto() = ReminderBackupDto(
    id = id,
    title = title,
    body = body,
    triggerAtEpochMillis = triggerAtEpochMillis,
    repeatRule = repeatRule.name,
    isExactAlarm = isExactAlarm,
    isEnabled = isEnabled,
    isCompleted = isCompleted,
    notificationId = notificationId,
    linkedEntityType = linkedEntityType,
    linkedEntityId = linkedEntityId,
    lastTriggeredAtEpochMillis = lastTriggeredAtEpochMillis,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

fun ReminderBackupDto.toEntity() = ReminderEntity(
    id = id,
    title = title,
    body = body,
    triggerAtEpochMillis = triggerAtEpochMillis,
    repeatRule = RepeatRule.valueOf(repeatRule),
    isExactAlarm = isExactAlarm,
    isEnabled = isEnabled,
    isCompleted = isCompleted,
    notificationId = notificationId,
    linkedEntityType = linkedEntityType,
    linkedEntityId = linkedEntityId,
    lastTriggeredAtEpochMillis = lastTriggeredAtEpochMillis,
    themeId = themeId,
    isSample = isSample,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)