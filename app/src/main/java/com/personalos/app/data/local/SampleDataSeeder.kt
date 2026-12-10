package com.personalos.app.data.local

import androidx.room.withTransaction
import com.personalos.app.core.scheduler.ReminderScheduler
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object SampleDataSeeder {

    suspend fun loadSampleData(
        database: AppDatabase,
        reminderScheduler: ReminderScheduler? = null,
        replaceExisting: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val hourMs = TimeUnit.HOURS.toMillis(1)
        val dayMs = TimeUnit.DAYS.toMillis(1)
        val todayEpochDay = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

        val projectIdStudy = "sample-proj-study"
        val projectIdMobile = "sample-proj-mobile"

        database.withTransaction {
            if (replaceExisting) {
                database.habitDao().clearAllLogs()
                database.habitDao().clearAllHabits()
                database.taskDao().clearAll()
                database.projectDao().clearAll()
                database.scheduleDao().clearAll()
                database.focusDao().clearAll()
                database.goalDao().clearAll()
                database.noteDao().clearAll()
                database.resourceDao().clearAll()
                database.walletDao().clearAll()
                database.reminderDao().clearAll()
            } else if (
                database.taskDao().getAllOnce().isNotEmpty() ||
                database.goalDao().getAllOnce().isNotEmpty() ||
                database.habitDao().getAllHabitsOnce().isNotEmpty()
            ) {
                return@withTransaction
            }

            database.projectDao().insertAll(
                listOf(
                    ProjectEntity(
                        id = projectIdStudy,
                        title = "Algorithms & Systems Mastery",
                        description = "Weekly problem solving + distributed systems notes",
                        status = ProjectStatus.ACTIVE,
                        progressPercent = 65,
                        deadlineEpochMillis = now + 14 * dayMs
                    ),
                    ProjectEntity(
                        id = projectIdMobile,
                        title = "Personal OS Android",
                        description = "Offline-first Kotlin & Compose architecture",
                        status = ProjectStatus.ACTIVE,
                        progressPercent = 80,
                        deadlineEpochMillis = now + 7 * dayMs
                    )
                )
            )

            database.taskDao().insertAll(
                listOf(
                    TaskEntity(
                        id = "sample-task-1",
                        title = "Review Graph Traversal & Dijkstra proofs",
                        notes = "[x] Read BFS/DFS invariants\n[ ] Solve 3 shortest-path problems\n[ ] Summarize edge cases",
                        projectId = projectIdStudy,
                        priority = TaskPriority.HIGH,
                        dueAtEpochMillis = now + 3 * hourMs,
                        tagsCsv = "study,algorithms"
                    ),
                    TaskEntity(
                        id = "sample-task-2",
                        title = "Finish encrypted backup UI verification",
                        notes = "[x] Verify PBKDF2 salt & IV\n[ ] Test restore on clean DB",
                        projectId = projectIdMobile,
                        priority = TaskPriority.URGENT,
                        dueAtEpochMillis = now - 2 * hourMs,
                        tagsCsv = "android,security"
                    ),
                    TaskEntity(
                        id = "sample-task-3",
                        title = "Prepare weekly grocery & study desk reset",
                        notes = "[ ] Restock coffee beans\n[ ] Organize notebooks",
                        priority = TaskPriority.MEDIUM,
                        dueAtEpochMillis = now + dayMs,
                        tagsCsv = "life"
                    ),
                    TaskEntity(
                        id = "sample-task-4",
                        title = "Archive completed sprint checklist",
                        notes = "[x] Clean build cache\n[x] Tag milestone",
                        projectId = projectIdMobile,
                        priority = TaskPriority.LOW,
                        isCompleted = true,
                        completedAtEpochMillis = now - 5 * hourMs,
                        dueAtEpochMillis = now - 6 * hourMs,
                        tagsCsv = "android"
                    )
                )
            )

            database.scheduleDao().insertAll(
                listOf(
                    ScheduleEventEntity(
                        id = "sample-ev-1",
                        title = "Deep Work: Operating Systems Lab",
                        location = "Home Desk",
                        categoryTag = "study",
                        startAtEpochMillis = now + hourMs,
                        endAtEpochMillis = now + 3 * hourMs
                    ),
                    ScheduleEventEntity(
                        id = "sample-ev-2",
                        title = "Evening Walk & Audio Lecture",
                        location = "Park",
                        categoryTag = "health",
                        startAtEpochMillis = now + 5 * hourMs,
                        endAtEpochMillis = now + 6 * hourMs
                    )
                )
            )

            database.focusDao().insertAll(
                listOf(
                    FocusSessionEntity(
                        id = "sample-focus-1",
                        label = "Algorithms Problem Set",
                        plannedMinutes = 50,
                        actualMinutes = 50,
                        completed = true,
                        linkedTaskId = "sample-task-1",
                        startedAtEpochMillis = now - 2 * hourMs,
                        endedAtEpochMillis = now - hourMs
                    )
                )
            )

            database.goalDao().insertAll(
                listOf(
                    GoalEntity(
                        id = "sample-goal-1",
                        title = "Solve 100 Algorithm Problems",
                        metricUnit = "problems",
                        targetValue = 100.0,
                        currentValue = 64.0,
                        targetDateEpochMillis = now + 45 * dayMs
                    ),
                    GoalEntity(
                        id = "sample-goal-2",
                        title = "Emergency Study & Tech Fund",
                        metricUnit = "EGP",
                        targetValue = 15000.0,
                        currentValue = 9800.0,
                        targetDateEpochMillis = now + 90 * dayMs
                    ),
                    GoalEntity(
                        id = "sample-goal-3",
                        title = "Read 12 Technical Books",
                        metricUnit = "books",
                        targetValue = 12.0,
                        currentValue = 7.0,
                        targetDateEpochMillis = now + 120 * dayMs
                    )
                )
            )

            val habitReadId = "sample-habit-1"
            val habitFajrStudyId = "sample-habit-2"
            val habitWalkId = "sample-habit-3"

            database.habitDao().insertAllHabits(
                listOf(
                    HabitEntity(
                        id = habitReadId,
                        title = "30m Deep Reading (No Phone)",
                        targetPerWeek = 7,
                        currentStreak = 9,
                        bestStreak = 14,
                        reminderHour = 21,
                        reminderMinute = 0
                    ),
                    HabitEntity(
                        id = habitFajrStudyId,
                        title = "Morning Problem Solving",
                        targetPerWeek = 5,
                        currentStreak = 4,
                        bestStreak = 11,
                        reminderHour = 7,
                        reminderMinute = 30
                    ),
                    HabitEntity(
                        id = habitWalkId,
                        title = "6,000 Steps / Mobility",
                        targetPerWeek = 6,
                        currentStreak = 6,
                        bestStreak = 18,
                        reminderHour = 18,
                        reminderMinute = 0
                    )
                )
            )

            database.habitDao().insertAllLogs(
                listOf(
                    HabitLogEntity(
                        id = "sample-hlog-1",
                        habitId = habitReadId,
                        epochDay = todayEpochDay
                    ),
                    HabitLogEntity(
                        id = "sample-hlog-2",
                        habitId = habitReadId,
                        epochDay = todayEpochDay - 1
                    )
                )
            )

            database.noteDao().insertAll(
                listOf(
                    NoteEntity(
                        id = "sample-note-1",
                        title = "Exam Week Survival Checklist",
                        body = "Focus on high-yield past papers first.\n- [x] Export formula sheet\n- [ ] Time 2 mock exams\n- [ ] Pack water & backup pen",
                        tagsCsv = "study,exams",
                        isPinned = true,
                        updatedAtEpochMillis = now - 30 * 60_000L
                    ),
                    NoteEntity(
                        id = "sample-note-2",
                        title = "Android Offline Security Checklist",
                        body = "- [x] Keystore AES-GCM for local PAT\n- [x] PBKDF2 210k iterations for JSON backup\n- [ ] Add biometric gate in v1.1",
                        tagsCsv = "android,crypto",
                        isPinned = false,
                        updatedAtEpochMillis = now - 3 * hourMs
                    ),
                    NoteEntity(
                        id = "sample-note-3",
                        title = "ملخص قواعد التصميم RTL",
                        body = "تأكد دائماً من عزل الأرقام والوسوم:\n- [x] استخدام LRI/PDI للعملات\n- [ ] مراجعة التواريخ في التنبيهات",
                        tagsCsv = "design,rtl",
                        isPinned = false,
                        updatedAtEpochMillis = now - dayMs
                    )
                )
            )

            database.resourceDao().insertAll(
                listOf(
                    ResourceEntity(
                        id = "sample-res-1",
                        title = "Designing Data-Intensive Applications",
                        urlOrPath = "Chapter 7: Transactions",
                        kind = ResourceKind.BOOK,
                        tagsCsv = "systems",
                        progressPercent = 58,
                        isFavorite = true
                    ),
                    ResourceEntity(
                        id = "sample-res-2",
                        title = "Kotlin Coroutines & Flow Best Practices",
                        urlOrPath = "https://developer.android.com/kotlin/flow",
                        kind = ResourceKind.ARTICLE,
                        tagsCsv = "kotlin,android",
                        progressPercent = 100,
                        isFavorite = false
                    )
                )
            )

            database.walletDao().insertAll(
                listOf(
                    WalletTransactionEntity(
                        id = "sample-tx-1",
                        title = "Freelance Android Module",
                        amountMinorUnits = 850000,
                        currencyCode = "EGP",
                        type = TransactionType.INCOME,
                        category = "Work",
                        occurredAtEpochMillis = now - 2 * dayMs
                    ),
                    WalletTransactionEntity(
                        id = "sample-tx-2",
                        title = "Cloud & Study Books",
                        amountMinorUnits = 64500,
                        currencyCode = "EGP",
                        type = TransactionType.EXPENSE,
                        category = "Study",
                        occurredAtEpochMillis = now - dayMs
                    ),
                    WalletTransactionEntity(
                        id = "sample-tx-3",
                        title = "Coffee & Workspace",
                        amountMinorUnits = 12500,
                        currencyCode = "EGP",
                        type = TransactionType.EXPENSE,
                        category = "Daily",
                        occurredAtEpochMillis = now - 4 * hourMs
                    )
                )
            )

            val reminders = listOf(
                ReminderEntity(
                    id = "sample-rem-1",
                    title = "Evening Algorithm Drill",
                    body = "Solve 2 medium graph questions before dinner",
                    triggerAtEpochMillis = now + 2 * hourMs,
                    repeatRule = RepeatRule.DAILY,
                    isExactAlarm = true,
                    isEnabled = true,
                    isCompleted = false,
                    linkedEntityType = "TASK",
                    linkedEntityId = "sample-task-1"
                ),
                ReminderEntity(
                    id = "sample-rem-2",
                    title = "Backup Encrypted Snapshot",
                    body = "Export .json backup or push to private GitHub Gist",
                    triggerAtEpochMillis = now + dayMs,
                    repeatRule = RepeatRule.WEEKLY,
                    isExactAlarm = true,
                    isEnabled = true,
                    isCompleted = false
                ),
                ReminderEntity(
                    id = "sample-rem-3",
                    title = "Pay Monthly Internet Bill",
                    body = "Check wallet balance before auto-debit",
                    triggerAtEpochMillis = now - 45 * 60_000L,
                    repeatRule = RepeatRule.MONTHLY,
                    isExactAlarm = true,
                    isEnabled = true,
                    isCompleted = false
                )
            )
            database.reminderDao().insertAll(reminders)

            reminders.forEach { r ->
                if (r.isEnabled && !r.isCompleted && r.triggerAtEpochMillis > now) {
                    reminderScheduler?.scheduleReminder(
                        reminderId = r.id,
                        notificationId = r.notificationId,
                        title = r.title,
                        body = r.body,
                        triggerAtEpochMillis = r.triggerAtEpochMillis
                    )
                }
            }
        }
    }
}