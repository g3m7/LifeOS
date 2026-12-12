package com.personalos.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class WidgetTodaySummary(
    val openTasksCount: Int,
    val overdueTasksCount: Int,
    val pendingRemindersCount: Int,
    val todayFocusMinutes: Int
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE isDeleted = 0 ORDER BY isCompleted ASC, COALESCE(dueAtEpochMillis, 9223372036854775807) ASC, createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 0 AND isCompleted = 0 ORDER BY priority DESC, dueAtEpochMillis ASC")
    fun observeOpenTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<TaskEntity>

    @Upsert
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TaskEntity>)

    @Query("UPDATE tasks SET isCompleted = :completed, completedAtEpochMillis = :completedAt, updatedAtEpochMillis = :updatedAt WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean, completedAt: Long?, updatedAt: Long)

    @Query("UPDATE tasks SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE tasks SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM tasks WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM tasks WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedTasks(id: String)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE isDeleted = 0 ORDER BY updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<ProjectEntity>

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ProjectEntity>)

    @Query("UPDATE projects SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE projects SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM projects WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM projects WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedProjects(id: String)

    @Delete
    suspend fun delete(project: ProjectEntity)

    @Query("DELETE FROM projects")
    suspend fun clearAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_events WHERE isDeleted = 0 ORDER BY startAtEpochMillis ASC")
    fun observeAll(): Flow<List<ScheduleEventEntity>>

    @Query("SELECT * FROM schedule_events WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<ScheduleEventEntity>>

    @Query("SELECT * FROM schedule_events WHERE isDeleted = 0 AND startAtEpochMillis BETWEEN :fromMillis AND :toMillis ORDER BY startAtEpochMillis ASC")
    fun observeBetween(fromMillis: Long, toMillis: Long): Flow<List<ScheduleEventEntity>>

    @Query("SELECT * FROM schedule_events WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<ScheduleEventEntity>

    @Upsert
    suspend fun upsert(event: ScheduleEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScheduleEventEntity>)

    @Query("UPDATE schedule_events SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE schedule_events SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM schedule_events WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM schedule_events WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedEvents(id: String)

    @Delete
    suspend fun delete(event: ScheduleEventEntity)

    @Query("DELETE FROM schedule_events")
    suspend fun clearAll()
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtEpochMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT COALESCE(SUM(actualMinutes), 0) FROM focus_sessions WHERE startedAtEpochMillis >= :dayStartMillis AND completed = 1")
    fun observeTodayMinutes(dayStartMillis: Long): Flow<Int>

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllOnce(): List<FocusSessionEntity>

    @Upsert
    suspend fun upsert(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FocusSessionEntity>)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE isArchived = 0 AND isDeleted = 0 ORDER BY createdAtEpochMillis DESC")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<GoalEntity>

    @Upsert
    suspend fun upsert(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GoalEntity>)

    @Query("UPDATE goals SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE goals SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM goals WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM goals WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedGoals(id: String)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goals")
    suspend fun clearAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isArchived = 0 AND isDeleted = 0 ORDER BY createdAtEpochMillis ASC")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit_logs WHERE epochDay = :epochDay")
    fun observeLogsForDay(epochDay: Long): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE epochDay >= :fromEpochDay")
    fun observeLogsFrom(fromEpochDay: Long): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habits WHERE isDeleted = 0")
    suspend fun getAllHabitsOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit_logs")
    suspend fun getAllLogsOnce(): List<HabitLogEntity>

    @Upsert
    suspend fun upsertHabit(habit: HabitEntity)

    @Upsert
    suspend fun upsertLog(log: HabitLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllHabits(items: List<HabitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLogs(items: List<HabitLogEntity>)

    @Query("UPDATE habits SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE habits SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM habits WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM habits WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedHabits(id: String)

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun removeLog(habitId: String, epochDay: Long)

    @Query("DELETE FROM habit_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM habits")
    suspend fun clearAllHabits()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE isDeleted = 0 ORDER BY isPinned DESC, updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<NoteEntity>

    @Query("UPDATE notes SET folderId = :folderId, updatedAtEpochMillis = :now WHERE id IN (:ids)")
    suspend fun moveToFolder(ids: List<String>, folderId: String?, now: Long)

    @Query("UPDATE notes SET isLocked = :locked, updatedAtEpochMillis = :now WHERE id IN (:ids)")
    suspend fun setLocked(ids: List<String>, locked: Boolean, now: Long)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAtEpochMillis = :now WHERE id IN (:ids)")
    suspend fun setPinned(ids: List<String>, pinned: Boolean, now: Long)

    @Query("UPDATE notes SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id IN (:ids)")
    suspend fun moveManyToTrash(ids: List<String>, deletedAt: Long)

    @Query("UPDATE notes SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id IN (:ids)")
    suspend fun restoreMany(ids: List<String>)

    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolder(folderId: String)

    @Query("UPDATE notes SET isLocked = 0")
    suspend fun unlockAllNotes()

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NoteEntity>)

    @Query("UPDATE notes SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE notes SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM notes WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM notes WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedNotes(id: String)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun clearAll()
}

@Dao
interface NoteFolderDao {
    @Query("SELECT * FROM note_folders ORDER BY sortOrder ASC, createdAtEpochMillis ASC")
    fun observeAll(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM note_folders")
    suspend fun getAllOnce(): List<NoteFolderEntity>

    @Upsert
    suspend fun upsert(folder: NoteFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NoteFolderEntity>)

    @Query("DELETE FROM note_folders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE note_folders SET isLocked = 0")
    suspend fun unlockAllFolders()

    @Query("DELETE FROM note_folders")
    suspend fun clearAll()
}

@Dao
interface ResourceDao {
    @Query("SELECT * FROM resources WHERE isDeleted = 0 ORDER BY isFavorite DESC, createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<ResourceEntity>>

    @Query("SELECT * FROM resources WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<ResourceEntity>>

    @Query("SELECT * FROM resources WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<ResourceEntity>

    @Upsert
    suspend fun upsert(resource: ResourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ResourceEntity>)

    @Query("UPDATE resources SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE resources SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM resources WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM resources WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedResources(id: String)

    @Delete
    suspend fun delete(resource: ResourceEntity)

    @Query("DELETE FROM resources")
    suspend fun clearAll()
}

@Dao
interface WalletDao {
    // Transactions
    @Query("SELECT * FROM wallet_transactions WHERE isDeleted = 0 ORDER BY occurredAtEpochMillis DESC")
    fun observeAll(): Flow<List<WalletTransactionEntity>>

    @Query("SELECT * FROM wallet_transactions WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashedTransactions(): Flow<List<WalletTransactionEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountMinorUnits ELSE -amountMinorUnits END), 0) FROM wallet_transactions WHERE isDeleted = 0")
    fun observeNetBalanceMinor(): Flow<Long>

    @Query("SELECT * FROM wallet_transactions WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<WalletTransactionEntity>

    @Upsert
    suspend fun upsert(transaction: WalletTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WalletTransactionEntity>)

    @Query("UPDATE wallet_transactions SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveTransactionToTrash(id: String, deletedAt: Long)

    @Query("UPDATE wallet_transactions SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreTransactionFromTrash(id: String)

    @Delete
    suspend fun delete(transaction: WalletTransactionEntity)

    @Query("DELETE FROM wallet_transactions")
    suspend fun clearAll()

    // Accounts
    @Query("SELECT * FROM wallet_accounts WHERE isDeleted = 0 ORDER BY updatedAtEpochMillis DESC")
    fun observeAccounts(): Flow<List<WalletAccountEntity>>

    @Query("SELECT * FROM wallet_accounts WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashedAccounts(): Flow<List<WalletAccountEntity>>

    @Query("SELECT COALESCE(SUM(balanceMinorUnits), 0) FROM wallet_accounts WHERE isDeleted = 0")
    fun observeAccountsTotalMinor(): Flow<Long>

    @Query("SELECT * FROM wallet_accounts WHERE isDeleted = 0")
    suspend fun getAllAccountsOnce(): List<WalletAccountEntity>

    @Upsert
    suspend fun upsertAccount(account: WalletAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAccounts(items: List<WalletAccountEntity>)

    @Query("UPDATE wallet_accounts SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveAccountToTrash(id: String, deletedAt: Long)

    @Query("UPDATE wallet_accounts SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreAccountFromTrash(id: String)

    @Delete
    suspend fun deleteAccount(account: WalletAccountEntity)

    @Query("DELETE FROM wallet_accounts")
    suspend fun clearAllAccounts()

    // Debts
    @Query("SELECT * FROM wallet_debts WHERE isDeleted = 0 ORDER BY isSettled ASC, createdAtEpochMillis DESC")
    fun observeDebts(): Flow<List<WalletDebtEntity>>

    @Query("SELECT * FROM wallet_debts WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashedDebts(): Flow<List<WalletDebtEntity>>

    @Query("SELECT * FROM wallet_debts WHERE isDeleted = 0")
    suspend fun getAllDebtsOnce(): List<WalletDebtEntity>

    @Upsert
    suspend fun upsertDebt(debt: WalletDebtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDebts(items: List<WalletDebtEntity>)

    @Query("UPDATE wallet_debts SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveDebtToTrash(id: String, deletedAt: Long)

    @Query("UPDATE wallet_debts SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreDebtFromTrash(id: String)

    @Delete
    suspend fun deleteDebt(debt: WalletDebtEntity)

    @Query("DELETE FROM wallet_debts")
    suspend fun clearAllDebts()

    // Bills
    @Query("SELECT * FROM wallet_bills WHERE isDeleted = 0 ORDER BY isPaid ASC, dueAtEpochMillis ASC")
    fun observeBills(): Flow<List<WalletBillEntity>>

    @Query("SELECT * FROM wallet_bills WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashedBills(): Flow<List<WalletBillEntity>>

    @Query("SELECT * FROM wallet_bills WHERE isDeleted = 0")
    suspend fun getAllBillsOnce(): List<WalletBillEntity>

    @Upsert
    suspend fun upsertBill(bill: WalletBillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBills(items: List<WalletBillEntity>)

    @Query("UPDATE wallet_bills SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveBillToTrash(id: String, deletedAt: Long)

    @Query("UPDATE wallet_bills SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreBillFromTrash(id: String)

    @Delete
    suspend fun deleteBill(bill: WalletBillEntity)

    @Query("DELETE FROM wallet_bills")
    suspend fun clearAllBills()

    @Query("DELETE FROM wallet_transactions WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTransactions(cutoffMillis: Long)

    @Query("DELETE FROM wallet_transactions WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedTransactions(id: String)

    @Query("DELETE FROM wallet_accounts WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredAccounts(cutoffMillis: Long)

    @Query("DELETE FROM wallet_accounts WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedAccounts(id: String)

    @Query("DELETE FROM wallet_debts WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredDebts(cutoffMillis: Long)

    @Query("DELETE FROM wallet_debts WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedDebts(id: String)

    @Query("DELETE FROM wallet_bills WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredBills(cutoffMillis: Long)

    @Query("DELETE FROM wallet_bills WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedBills(id: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE isDeleted = 0 ORDER BY isCompleted ASC, triggerAtEpochMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isDeleted = 0 AND isEnabled = 1 AND isCompleted = 0 ORDER BY triggerAtEpochMillis ASC")
    suspend fun getActiveScheduledOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Upsert
    suspend fun upsert(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReminderEntity>)

    @Query("UPDATE reminders SET isCompleted = :completed, isEnabled = :enabled WHERE id = :id")
    suspend fun updateStatus(id: String, completed: Boolean, enabled: Boolean)

    @Query("UPDATE reminders SET isDeleted = 1, deletedAtEpochMillis = :deletedAt, isEnabled = 0 WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE reminders SET isDeleted = 0, deletedAtEpochMillis = NULL, isEnabled = 1 WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM reminders WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM reminders WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedReminders(id: String)

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM tasks WHERE isDeleted = 0 AND isCompleted = 0) AS openTasksCount,
            (SELECT COUNT(*) FROM tasks WHERE isDeleted = 0 AND isCompleted = 0 AND dueAtEpochMillis IS NOT NULL AND dueAtEpochMillis < :nowMillis) AS overdueTasksCount,
            (SELECT COUNT(*) FROM reminders WHERE isDeleted = 0 AND isEnabled = 1 AND isCompleted = 0) AS pendingRemindersCount,
            (SELECT COALESCE(SUM(actualMinutes), 0) FROM focus_sessions WHERE startedAtEpochMillis >= :dayStartMillis AND completed = 1) AS todayFocusMinutes
        """
    )
    suspend fun getWidgetTodaySummary(nowMillis: Long, dayStartMillis: Long): WidgetTodaySummary
}

@Dao
interface WalletCardDao {
    @Query("SELECT * FROM wallet_cards WHERE isDeleted = 0 ORDER BY createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<WalletCardEntity>>

    @Query("SELECT * FROM wallet_cards WHERE isDeleted = 1 ORDER BY deletedAtEpochMillis DESC")
    fun observeTrashed(): Flow<List<WalletCardEntity>>

    @Query("SELECT * FROM wallet_cards WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<WalletCardEntity>

    @Query("SELECT * FROM wallet_cards WHERE id = :id")
    suspend fun getById(id: String): WalletCardEntity?

    @Query("SELECT * FROM wallet_cards WHERE isDeleted = 1 AND (:id IS NULL OR id = :id)")
    suspend fun getTrashedOnce(id: String?): List<WalletCardEntity>

    @Upsert
    suspend fun upsert(card: WalletCardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WalletCardEntity>)

    @Query("UPDATE wallet_cards SET isDeleted = 1, deletedAtEpochMillis = :deletedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, deletedAt: Long)

    @Query("UPDATE wallet_cards SET isDeleted = 0, deletedAtEpochMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM wallet_cards WHERE isDeleted = 1 AND deletedAtEpochMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM wallet_cards WHERE id = :id AND isDeleted = 1")
    suspend fun purgeTrashedCards(id: String)

    @Query("DELETE FROM wallet_cards")
    suspend fun clearAll()
}
