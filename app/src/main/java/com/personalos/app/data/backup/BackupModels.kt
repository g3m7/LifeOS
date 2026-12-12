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
    val reminders: List<ReminderBackupDto> = emptyList(),
    val noteFolders: List<NoteFolderBackupDto> = emptyList(),
    val walletCards: List<WalletCardBackupDto> = emptyList(),
    /** Notes-lock credential (salt + PBKDF2 hash only). Restored together with the notes it protects. */
    val vaultLock: VaultLockBackupDto? = null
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
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val repeatRule: String = "NONE"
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
    val themeKey: String = "default",
    val fontSizeSp: Float = 15f,
    val lineHeightMultiplier: Float = 1.4f,
    val attachmentsJson: String = "[]",
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val folderId: String? = null,
    val isLocked: Boolean = false
)

@Serializable
data class NoteFolderBackupDto(
    val id: String,
    val name: String,
    val isLocked: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMillis: Long = 0L
)

@Serializable
data class VaultLockBackupDto(
    val type: String,
    val salt: String,
    val hash: String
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
    val deletedAtEpochMillis: Long? = null,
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
    val linkedReminderId: String? = null,
    val deletedAtEpochMillis: Long? = null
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
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long
)

// Mappers
fun ProjectEntity.toDto() = ProjectBackupDto(
    id = id,
    title = title,
    description = description,
    colorHex = colorHex,
    status = status.name,
    progressPercent = progressPercent,
    deadlineEpochMillis = deadlineEpochMillis,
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
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    repeatRule = repeatRule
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
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    repeatRule = repeatRule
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
    themeKey = themeKey,
    fontSizeSp = fontSizeSp,
    lineHeightMultiplier = lineHeightMultiplier,
    attachmentsJson = attachmentsJson,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    folderId = folderId,
    isLocked = isLocked
)

fun NoteBackupDto.toEntity() = NoteEntity(
    id = id,
    title = title,
    body = body,
    tagsCsv = tagsCsv,
    isPinned = isPinned,
    themeKey = themeKey,
    fontSizeSp = fontSizeSp,
    lineHeightMultiplier = lineHeightMultiplier,
    attachmentsJson = attachmentsJson,
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    folderId = folderId,
    isLocked = isLocked
)

fun NoteFolderEntity.toDto() = NoteFolderBackupDto(
    id = id,
    name = name,
    isLocked = isLocked,
    sortOrder = sortOrder,
    createdAtEpochMillis = createdAtEpochMillis
)

fun NoteFolderBackupDto.toEntity() = NoteFolderEntity(
    id = id,
    name = name,
    isLocked = isLocked,
    sortOrder = sortOrder,
    createdAtEpochMillis = createdAtEpochMillis
)

fun ResourceEntity.toDto() = ResourceBackupDto(
    id = id,
    title = title,
    urlOrPath = urlOrPath,
    kind = kind.name,
    tagsCsv = tagsCsv,
    progressPercent = progressPercent,
    isFavorite = isFavorite,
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
    deletedAtEpochMillis = deletedAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

fun WalletAccountBackupDto.toEntity() = WalletAccountEntity(
    id = id,
    name = name,
    subtitle = subtitle,
    kind = runCatching { AccountKind.valueOf(kind) }.getOrDefault(AccountKind.CASH),
    balanceMinorUnits = balanceMinorUnits,
    currencyCode = currencyCode,
    deletedAtEpochMillis = deletedAtEpochMillis,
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
    linkedReminderId = linkedReminderId,
    deletedAtEpochMillis = deletedAtEpochMillis
)

fun WalletBillBackupDto.toEntity() = WalletBillEntity(
    id = id,
    title = title,
    amountMinorUnits = amountMinorUnits,
    currencyCode = currencyCode,
    dueAtEpochMillis = dueAtEpochMillis,
    repeatRule = runCatching { RepeatRule.valueOf(repeatRule) }.getOrDefault(RepeatRule.MONTHLY),
    isPaid = isPaid,
    linkedReminderId = linkedReminderId,
    deletedAtEpochMillis = deletedAtEpochMillis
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
    deletedAtEpochMillis = deletedAtEpochMillis,
    createdAtEpochMillis = createdAtEpochMillis
)

/** Card data without the encrypted photos (those are bound to this device's keystore key). */
@Serializable
data class WalletCardBackupDto(
    val id: String,
    val title: String,
    val kind: String = "ID",
    val holder: String = "",
    val fieldsJson: String = "[]",
    val expiryEpochDay: Long? = null,
    val counterLabel: String = "",
    val counterEpochDay: Long? = null,
    val isLocked: Boolean = false,
    val createdAtEpochMillis: Long = 0L
)

fun WalletCardEntity.toDto() = WalletCardBackupDto(
    id = id, title = title, kind = kind, holder = holder, fieldsJson = fieldsJson,
    expiryEpochDay = expiryEpochDay, counterLabel = counterLabel, counterEpochDay = counterEpochDay,
    isLocked = isLocked, createdAtEpochMillis = createdAtEpochMillis
)

fun WalletCardBackupDto.toEntity() = WalletCardEntity(
    id = id, title = title, kind = kind, holder = holder, fieldsJson = fieldsJson,
    expiryEpochDay = expiryEpochDay, counterLabel = counterLabel, counterEpochDay = counterEpochDay,
    isLocked = isLocked, createdAtEpochMillis = createdAtEpochMillis
)
