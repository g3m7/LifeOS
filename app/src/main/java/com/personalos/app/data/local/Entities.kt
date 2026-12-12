package com.personalos.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class TaskPriority { LOW, MEDIUM, HIGH, URGENT }
enum class ProjectStatus { ACTIVE, ON_HOLD, COMPLETED, ARCHIVED }
enum class TransactionType { INCOME, EXPENSE }
enum class AccountKind { BANK, CASH, MOBILE_WALLET, CARD }
enum class DebtKind { RECEIVABLE, PAYABLE }
enum class RepeatRule { NONE, DAILY, WEEKLY, MONTHLY }
enum class ResourceKind { COURSE, BOOK, ARTICLE, LINK, VIDEO }

@Entity(
    tableName = "projects",
    indices = [Index("status"), Index("isDeleted")]
)
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val colorHex: Long = 0xFF0F766E,
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val progressPercent: Int = 0,
    val deadlineEpochMillis: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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
    indices = [Index("projectId"), Index("dueAtEpochMillis"), Index("isCompleted"), Index("isDeleted")]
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
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    /** NONE, DAILY, WEEKLY or MONTHLY. A new open copy is created when a repeating task is completed. */
    val repeatRule: String = "NONE"
)

@Entity(
    tableName = "schedule_events",
    indices = [Index("startAtEpochMillis"), Index("isDeleted")]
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
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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

@Entity(
    tableName = "goals",
    indices = [Index("isDeleted")]
)
data class GoalEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val metricUnit: String = "%",
    val targetValue: Double = 100.0,
    val currentValue: Double = 0.0,
    val targetDateEpochMillis: Long? = null,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habits",
    indices = [Index("isDeleted")]
)
data class HabitEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetPerWeek: Int = 7,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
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

@Entity(
    tableName = "notes",
    indices = [Index("isDeleted")]
)
data class NoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String,
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val themeKey: String = "default",
    val fontSizeSp: Float = 15f,
    val lineHeightMultiplier: Float = 1.4f,
    val attachmentsJson: String = "[]",
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    val folderId: String? = null,
    val isLocked: Boolean = false
)

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isLocked: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "resources",
    indices = [Index("isDeleted")]
)
data class ResourceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val urlOrPath: String = "",
    val kind: ResourceKind = ResourceKind.ARTICLE,
    val tagsCsv: String = "",
    val progressPercent: Int = 0,
    val isFavorite: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallet_accounts",
    indices = [Index("isDeleted")]
)
data class WalletAccountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val subtitle: String = "",
    val kind: AccountKind = AccountKind.CASH,
    val balanceMinorUnits: Long = 0L,
    val currencyCode: String = "EGP",
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallet_transactions",
    indices = [Index("occurredAtEpochMillis"), Index("type"), Index("isDeleted")]
)
data class WalletTransactionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amountMinorUnits: Long,
    val currencyCode: String = "EGP",
    val type: TransactionType = TransactionType.EXPENSE,
    val category: String = "General",
    val accountId: String? = null,
    val occurredAtEpochMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null
)

@Entity(
    tableName = "wallet_debts",
    indices = [Index("kind"), Index("isDeleted")]
)
data class WalletDebtEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val personOrEntity: String,
    val amountMinorUnits: Long,
    val currencyCode: String = "EGP",
    val kind: DebtKind = DebtKind.RECEIVABLE,
    val dueAtEpochMillis: Long? = null,
    val isSettled: Boolean = false,
    val note: String = "",
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallet_bills",
    indices = [Index("dueAtEpochMillis"), Index("isDeleted")]
)
data class WalletBillEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amountMinorUnits: Long,
    val currencyCode: String = "EGP",
    val dueAtEpochMillis: Long,
    val repeatRule: RepeatRule = RepeatRule.MONTHLY,
    val isPaid: Boolean = false,
    val linkedReminderId: String? = null,
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null
)

@Entity(
    tableName = "reminders",
    indices = [Index("triggerAtEpochMillis"), Index("isEnabled"), Index("isCompleted"), Index("isDeleted")]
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
    val linkedEntityType: String? = null, // "TASK", "EVENT", "HABIT", "NOTE", "BILL", "PROJECT"
    val linkedEntityId: String? = null,
    val lastTriggeredAtEpochMillis: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

/**
 * A physical card / ID kept in the wallet. Front/back photos are stored as AES-GCM encrypted files
 * (see CardImageStore); [fieldsJson] holds the copyable fields as a JSON array of {label,value,secret}.
 */
@Entity(
    tableName = "wallet_cards",
    indices = [Index("isDeleted")]
)
data class WalletCardEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val kind: String = "ID",
    val holder: String = "",
    val fieldsJson: String = "[]",
    val frontImage: String? = null,
    val backImage: String? = null,
    val expiryEpochDay: Long? = null,
    val counterLabel: String = "",
    val counterEpochDay: Long? = null,
    val isLocked: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAtEpochMillis: Long? = null
)
