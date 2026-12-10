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
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, COALESCE(dueAtEpochMillis, 9223372036854775807) ASC, createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 ORDER BY priority DESC, dueAtEpochMillis ASC")
    fun observeOpenTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllOnce(): List<TaskEntity>

    @Upsert
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TaskEntity>)

    @Query("UPDATE tasks SET isCompleted = :completed, completedAtEpochMillis = :completedAt, updatedAtEpochMillis = :updatedAt WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean, completedAt: Long?, updatedAt: Long)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects")
    suspend fun getAllOnce(): List<ProjectEntity>

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ProjectEntity>)

    @Delete
    suspend fun delete(project: ProjectEntity)

    @Query("DELETE FROM projects")
    suspend fun clearAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_events ORDER BY startAtEpochMillis ASC")
    fun observeAll(): Flow<List<ScheduleEventEntity>>

    @Query("SELECT * FROM schedule_events WHERE startAtEpochMillis BETWEEN :fromMillis AND :toMillis ORDER BY startAtEpochMillis ASC")
    fun observeBetween(fromMillis: Long, toMillis: Long): Flow<List<ScheduleEventEntity>>

    @Query("SELECT * FROM schedule_events")
    suspend fun getAllOnce(): List<ScheduleEventEntity>

    @Upsert
    suspend fun upsert(event: ScheduleEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScheduleEventEntity>)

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
    @Query("SELECT * FROM goals WHERE isArchived = 0 ORDER BY createdAtEpochMillis DESC")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals")
    suspend fun getAllOnce(): List<GoalEntity>

    @Upsert
    suspend fun upsert(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GoalEntity>)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goals")
    suspend fun clearAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isArchived = 0 ORDER BY createdAtEpochMillis ASC")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit_logs WHERE epochDay = :epochDay")
    fun observeLogsForDay(epochDay: Long): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habits")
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

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun removeLog(habitId: String, epochDay: Long)

    @Query("DELETE FROM habit_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM habits")
    suspend fun clearAllHabits()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllOnce(): List<NoteEntity>

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NoteEntity>)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun clearAll()
}

@Dao
interface ResourceDao {
    @Query("SELECT * FROM resources ORDER BY isFavorite DESC, createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<ResourceEntity>>

    @Query("SELECT * FROM resources")
    suspend fun getAllOnce(): List<ResourceEntity>

    @Upsert
    suspend fun upsert(resource: ResourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ResourceEntity>)

    @Delete
    suspend fun delete(resource: ResourceEntity)

    @Query("DELETE FROM resources")
    suspend fun clearAll()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_transactions ORDER BY occurredAtEpochMillis DESC")
    fun observeAll(): Flow<List<WalletTransactionEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountMinorUnits ELSE -amountMinorUnits END), 0) FROM wallet_transactions")
    fun observeNetBalanceMinor(): Flow<Long>

    @Query("SELECT * FROM wallet_transactions")
    suspend fun getAllOnce(): List<WalletTransactionEntity>

    @Upsert
    suspend fun upsert(transaction: WalletTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WalletTransactionEntity>)

    @Delete
    suspend fun delete(transaction: WalletTransactionEntity)

    @Query("DELETE FROM wallet_transactions")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, triggerAtEpochMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 AND isCompleted = 0 ORDER BY triggerAtEpochMillis ASC")
    suspend fun getActiveScheduledOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Upsert
    suspend fun upsert(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReminderEntity>)

    @Query("UPDATE reminders SET isCompleted = :completed, isEnabled = :enabled WHERE id = :id")
    suspend fun updateStatus(id: String, completed: Boolean, enabled: Boolean)

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM tasks WHERE isCompleted = 0) AS openTasksCount,
            (SELECT COUNT(*) FROM tasks WHERE isCompleted = 0 AND dueAtEpochMillis IS NOT NULL AND dueAtEpochMillis < :nowMillis) AS overdueTasksCount,
            (SELECT COUNT(*) FROM reminders WHERE isEnabled = 1 AND isCompleted = 0) AS pendingRemindersCount,
            (SELECT COALESCE(SUM(actualMinutes), 0) FROM focus_sessions WHERE startedAtEpochMillis >= :dayStartMillis AND completed = 1) AS todayFocusMinutes
        """
    )
    suspend fun getWidgetTodaySummary(nowMillis: Long, dayStartMillis: Long): WidgetTodaySummary
}