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

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database: AppDatabase = AppDatabase.getInstance(application)
    val preferencesStore = SecurePreferencesStore(application)
    val focusTimer = FocusTimerState()
    private val reminderScheduler: ReminderScheduler = AndroidReminderScheduler(application)
    val backupRepository = BackupRepository(
        database = database,
        preferencesStore = preferencesStore,
        reminderScheduler = reminderScheduler
    )

    init {
        viewModelScope.launch {
            purgeExpiredTrashItems()
        }
    }

    val settingsState: StateFlow<UserSettingsState> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettingsState())

    private val _currentDestination = MutableStateFlow(Destination.TODAY)
    val currentDestination: StateFlow<Destination> = _currentDestination.asStateFlow()

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private val _feedback = MutableSharedFlow<BackupFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<BackupFeedback> = _feedback.asSharedFlow()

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
        database.walletDao().observeAccountsTotalMinor(),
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
        val accountsTotal = values[4] as Long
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
            netBalanceMinor = accountsTotal,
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

    // Live flows for all sections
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
    // Full (unfiltered) lists used by global search and weekly reports
    val allTasksFlow = database.taskDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allNotesFlow = database.noteDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allRemindersFlow = database.reminderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val habitLogsRecentFlow = database.habitDao().observeLogsFrom(LocalDate.now(ZoneId.systemDefault()).toEpochDay() - 35L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Wallet flows
    val walletAccountsFlow = database.walletDao().observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletTransactionsFlow = database.walletDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletDebtsFlow = database.walletDao().observeDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletBillsFlow = database.walletDao().observeBills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletCardsFlow = database.walletCardDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletBalanceFlow = database.walletDao().observeAccountsTotalMinor()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    // Unified Trash flow across all sections
    val trashItemsFlow: StateFlow<List<TrashItemUi>> = combine(
        database.taskDao().observeTrashed(),
        database.projectDao().observeTrashed(),
        database.scheduleDao().observeTrashed(),
        database.goalDao().observeTrashed(),
        database.habitDao().observeTrashed(),
        database.noteDao().observeTrashed(),
        database.resourceDao().observeTrashed(),
        database.walletDao().observeTrashedAccounts(),
        database.walletDao().observeTrashedTransactions(),
        database.walletDao().observeTrashedDebts(),
        database.walletDao().observeTrashedBills(),
        database.reminderDao().observeTrashed(),
        database.walletCardDao().observeTrashed()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tasks = (values[0] as List<TaskEntity>).map {
            TrashItemUi(it.id, TrashItemKind.TASK, it.title, "المهام", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val projects = (values[1] as List<ProjectEntity>).map {
            TrashItemUi(it.id, TrashItemKind.PROJECT, it.title, "المشاريع", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val events = (values[2] as List<ScheduleEventEntity>).map {
            TrashItemUi(it.id, TrashItemKind.EVENT, it.title, "الجدول", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val goals = (values[3] as List<GoalEntity>).map {
            TrashItemUi(it.id, TrashItemKind.GOAL, it.title, "الأهداف", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val habits = (values[4] as List<HabitEntity>).map {
            TrashItemUi(it.id, TrashItemKind.HABIT, it.title, "العادات", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val notes = (values[5] as List<NoteEntity>).map {
            TrashItemUi(it.id, TrashItemKind.NOTE, it.title, "الملاحظات", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val resources = (values[6] as List<ResourceEntity>).map {
            TrashItemUi(it.id, TrashItemKind.RESOURCE, it.title, "المصادر", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val accounts = (values[7] as List<WalletAccountEntity>).map {
            TrashItemUi(it.id, TrashItemKind.WALLET_ACCOUNT, it.name, "حسابات المحفظة", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val txs = (values[8] as List<WalletTransactionEntity>).map {
            TrashItemUi(it.id, TrashItemKind.WALLET_TX, it.title, "معاملات المحفظة", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val debts = (values[9] as List<WalletDebtEntity>).map {
            TrashItemUi(it.id, TrashItemKind.WALLET_DEBT, it.personOrEntity, "ديون المحفظة", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val bills = (values[10] as List<WalletBillEntity>).map {
            TrashItemUi(it.id, TrashItemKind.WALLET_BILL, it.title, "فواتير المحفظة", it.deletedAtEpochMillis ?: 0L)
        }
        @Suppress("UNCHECKED_CAST")
        val reminders = (values[11] as List<ReminderEntity>).map {
            TrashItemUi(it.id, TrashItemKind.REMINDER, it.title, "التنبيهات", it.deletedAtEpochMillis ?: 0L)
        }

        @Suppress("UNCHECKED_CAST")
        val cards = (values[12] as List<WalletCardEntity>).map {
            TrashItemUi(it.id, TrashItemKind.WALLET_CARD, it.title, "بطاقات المحفظة", it.deletedAtEpochMillis ?: 0L)
        }

        (tasks + projects + events + goals + habits + notes + resources + accounts + txs + debts + bills + reminders + cards)
            .sortedByDescending { it.deletedAtEpochMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun navigateTo(destination: Destination) {
        _currentDestination.value = destination
    }

    // --- Soft Delete, Restore & Auto-Purge (TTL = 30 days) ---
    fun moveToTrash(kind: TrashItemKind, id: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            when (kind) {
                TrashItemKind.TASK -> database.taskDao().moveToTrash(id, now)
                TrashItemKind.PROJECT -> database.projectDao().moveToTrash(id, now)
                TrashItemKind.EVENT -> database.scheduleDao().moveToTrash(id, now)
                TrashItemKind.GOAL -> database.goalDao().moveToTrash(id, now)
                TrashItemKind.HABIT -> database.habitDao().moveToTrash(id, now)
                TrashItemKind.NOTE -> database.noteDao().moveToTrash(id, now)
                TrashItemKind.RESOURCE -> database.resourceDao().moveToTrash(id, now)
                TrashItemKind.WALLET_ACCOUNT -> database.walletDao().moveAccountToTrash(id, now)
                TrashItemKind.WALLET_TX -> database.walletDao().moveTransactionToTrash(id, now)
                TrashItemKind.WALLET_DEBT -> database.walletDao().moveDebtToTrash(id, now)
                TrashItemKind.WALLET_BILL -> database.walletDao().moveBillToTrash(id, now)
                TrashItemKind.WALLET_CARD -> database.walletCardDao().moveToTrash(id, now)
                TrashItemKind.REMINDER -> {
                    reminderScheduler.cancelReminder(id, id.hashCode())
                    database.reminderDao().moveToTrash(id, now)
                }
            }
        }
    }

    fun restoreFromTrash(kind: TrashItemKind, id: String) {
        viewModelScope.launch {
            when (kind) {
                TrashItemKind.TASK -> database.taskDao().restoreFromTrash(id)
                TrashItemKind.PROJECT -> database.projectDao().restoreFromTrash(id)
                TrashItemKind.EVENT -> database.scheduleDao().restoreFromTrash(id)
                TrashItemKind.GOAL -> database.goalDao().restoreFromTrash(id)
                TrashItemKind.HABIT -> database.habitDao().restoreFromTrash(id)
                TrashItemKind.NOTE -> database.noteDao().restoreFromTrash(id)
                TrashItemKind.RESOURCE -> database.resourceDao().restoreFromTrash(id)
                TrashItemKind.WALLET_ACCOUNT -> database.walletDao().restoreAccountFromTrash(id)
                TrashItemKind.WALLET_TX -> database.walletDao().restoreTransactionFromTrash(id)
                TrashItemKind.WALLET_DEBT -> database.walletDao().restoreDebtFromTrash(id)
                TrashItemKind.WALLET_BILL -> database.walletDao().restoreBillFromTrash(id)
                TrashItemKind.WALLET_CARD -> database.walletCardDao().restoreFromTrash(id)
                TrashItemKind.REMINDER -> database.reminderDao().restoreFromTrash(id)
            }
        }
    }

    /** Permanently deletes ONE item that is already in the trash. */
    fun deleteForever(kind: TrashItemKind, id: String) {
        viewModelScope.launch {
            when (kind) {
                TrashItemKind.TASK -> database.taskDao().purgeTrashedTasks(id)
                TrashItemKind.PROJECT -> database.projectDao().purgeTrashedProjects(id)
                TrashItemKind.EVENT -> database.scheduleDao().purgeTrashedEvents(id)
                TrashItemKind.GOAL -> database.goalDao().purgeTrashedGoals(id)
                TrashItemKind.HABIT -> database.habitDao().purgeTrashedHabits(id)
                TrashItemKind.NOTE -> database.noteDao().purgeTrashedNotes(id)
                TrashItemKind.RESOURCE -> database.resourceDao().purgeTrashedResources(id)
                TrashItemKind.WALLET_ACCOUNT -> database.walletDao().purgeTrashedAccounts(id)
                TrashItemKind.WALLET_TX -> database.walletDao().purgeTrashedTransactions(id)
                TrashItemKind.WALLET_DEBT -> database.walletDao().purgeTrashedDebts(id)
                TrashItemKind.WALLET_BILL -> database.walletDao().purgeTrashedBills(id)
                TrashItemKind.WALLET_CARD -> {
                    deleteCardImages(database.walletCardDao().getTrashedOnce(id))
                    database.walletCardDao().purgeTrashedCards(id)
                }
                TrashItemKind.REMINDER -> database.reminderDao().purgeTrashedReminders(id)
            }
        }
    }

    /** Permanently deletes everything currently in the trash (Room + the legacy DataStore records). */
    fun emptyTrash() {
        viewModelScope.launch {
            purgeExpiredTrashItems(retentionDays = 0L)
            preferencesStore.clearTrash()
        }
    }

    private fun deleteCardImages(cards: List<WalletCardEntity>) {
        val app = getApplication<Application>()
        cards.forEach {
            com.personalos.app.data.security.CardImageStore.delete(app, it.frontImage)
            com.personalos.app.data.security.CardImageStore.delete(app, it.backImage)
        }
    }

    suspend fun purgeExpiredTrashItems(retentionDays: Long = 30L) {
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(retentionDays)
        // Expired / emptied cards: remove their encrypted image files too.
        deleteCardImages(
            database.walletCardDao().getTrashedOnce(null).filter { (it.deletedAtEpochMillis ?: 0L) < cutoff }
        )
        database.withTransaction {
            database.taskDao().purgeExpiredTrash(cutoff)
            database.projectDao().purgeExpiredTrash(cutoff)
            database.scheduleDao().purgeExpiredTrash(cutoff)
            database.goalDao().purgeExpiredTrash(cutoff)
            database.habitDao().purgeExpiredTrash(cutoff)
            database.noteDao().purgeExpiredTrash(cutoff)
            database.resourceDao().purgeExpiredTrash(cutoff)
            database.walletDao().purgeExpiredAccounts(cutoff)
            database.walletDao().purgeExpiredTransactions(cutoff)
            database.walletDao().purgeExpiredDebts(cutoff)
            database.walletDao().purgeExpiredBills(cutoff)
            database.walletCardDao().purgeExpiredTrash(cutoff)
            database.reminderDao().purgeExpiredTrash(cutoff)
        }
    }

    // --- Wallet actions (Persistent Room Transactions) ---
    fun saveWalletAccount(existing: WalletAccountEntity?, name: String, subtitle: String, kind: AccountKind, balanceMinorUnits: Long, currencyCode: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = existing?.copy(
                name = name.trim(),
                subtitle = subtitle.trim(),
                kind = kind,
                balanceMinorUnits = balanceMinorUnits,
                currencyCode = currencyCode,
                updatedAtEpochMillis = now
            ) ?: WalletAccountEntity(
                name = name.trim(),
                subtitle = subtitle.trim(),
                kind = kind,
                balanceMinorUnits = balanceMinorUnits,
                currencyCode = currencyCode,
                updatedAtEpochMillis = now
            )
            database.walletDao().upsertAccount(entity)
        }
    }

    fun deleteWalletAccount(account: WalletAccountEntity) {
        moveToTrash(TrashItemKind.WALLET_ACCOUNT, account.id)
    }

    fun saveWalletTransaction(
        existing: WalletTransactionEntity?,
        title: String,
        amountMinorUnits: Long,
        currencyCode: String,
        type: TransactionType,
        category: String,
        accountId: String?,
        note: String
    ) {
        if (title.isBlank() || amountMinorUnits <= 0L) return
        viewModelScope.launch {
            database.withTransaction {
                val now = System.currentTimeMillis()
                val accounts = database.walletDao().getAllAccountsOnce()

                // Reverse old effect if editing
                if (existing?.accountId != null) {
                    accounts.find { it.id == existing.accountId }?.let { oldAcc ->
                        val reverted = if (existing.type == TransactionType.INCOME) {
                            oldAcc.balanceMinorUnits - existing.amountMinorUnits
                        } else {
                            oldAcc.balanceMinorUnits + existing.amountMinorUnits
                        }
                        database.walletDao().upsertAccount(oldAcc.copy(balanceMinorUnits = reverted, updatedAtEpochMillis = now))
                    }
                }

                val entity = existing?.copy(
                    title = title.trim(),
                    amountMinorUnits = amountMinorUnits,
                    currencyCode = currencyCode,
                    type = type,
                    category = category.trim().ifEmpty { "General" },
                    accountId = accountId,
                    note = note.trim()
                ) ?: WalletTransactionEntity(
                    title = title.trim(),
                    amountMinorUnits = amountMinorUnits,
                    currencyCode = currencyCode,
                    type = type,
                    category = category.trim().ifEmpty { "General" },
                    accountId = accountId,
                    occurredAtEpochMillis = now,
                    note = note.trim()
                )
                database.walletDao().upsert(entity)

                // Apply new effect to target account
                if (accountId != null) {
                    database.walletDao().getAllAccountsOnce().find { it.id == accountId }?.let { targetAcc ->
                        val updatedBalance = if (type == TransactionType.INCOME) {
                            targetAcc.balanceMinorUnits + amountMinorUnits
                        } else {
                            targetAcc.balanceMinorUnits - amountMinorUnits
                        }
                        database.walletDao().upsertAccount(targetAcc.copy(balanceMinorUnits = updatedBalance, updatedAtEpochMillis = now))
                    }
                }
            }
        }
    }

    fun deleteWalletTransaction(tx: WalletTransactionEntity) {
        viewModelScope.launch {
            database.withTransaction {
                val now = System.currentTimeMillis()
                if (tx.accountId != null) {
                    database.walletDao().getAllAccountsOnce().find { it.id == tx.accountId }?.let { acc ->
                        val reverted = if (tx.type == TransactionType.INCOME) {
                            acc.balanceMinorUnits - tx.amountMinorUnits
                        } else {
                            acc.balanceMinorUnits + tx.amountMinorUnits
                        }
                        database.walletDao().upsertAccount(acc.copy(balanceMinorUnits = reverted, updatedAtEpochMillis = now))
                    }
                }
                database.walletDao().moveTransactionToTrash(tx.id, now)
            }
        }
    }

    fun saveWalletDebt(existing: WalletDebtEntity?, person: String, amountMinorUnits: Long, currencyCode: String, kind: DebtKind, dueAtEpochMillis: Long?, isSettled: Boolean, note: String) {
        if (person.isBlank()) return
        viewModelScope.launch {
            val entity = existing?.copy(
                personOrEntity = person.trim(),
                amountMinorUnits = amountMinorUnits,
                currencyCode = currencyCode,
                kind = kind,
                dueAtEpochMillis = dueAtEpochMillis,
                isSettled = isSettled,
                note = note.trim()
            ) ?: WalletDebtEntity(
                personOrEntity = person.trim(),
                amountMinorUnits = amountMinorUnits,
                currencyCode = currencyCode,
                kind = kind,
                dueAtEpochMillis = dueAtEpochMillis,
                isSettled = isSettled,
                note = note.trim()
            )
            database.walletDao().upsertDebt(entity)
        }
    }

    fun deleteWalletDebt(debt: WalletDebtEntity) {
        moveToTrash(TrashItemKind.WALLET_DEBT, debt.id)
    }

    fun saveWalletBill(existing: WalletBillEntity?, title: String, amountMinorUnits: Long, currencyCode: String, dueAtEpochMillis: Long, repeatRule: RepeatRule, isPaid: Boolean) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val entity = existing?.copy(
                title = title.trim(),
                amountMinorUnits = amountMinorUnits,
                currencyCode = currencyCode,
                dueAtEpochMillis = dueAtEpochMillis,
                repeatRule = repeatRule,
                isPaid = isPaid
            ) ?: WalletBillEntity(
                title = title.trim(),
                amountMinorUnits = amountMinorUnits,
                currencyCode = currencyCode,
                dueAtEpochMillis = dueAtEpochMillis,
                repeatRule = repeatRule,
                isPaid = isPaid
            )
            database.walletDao().upsertBill(entity)
        }
    }

    fun saveWalletCard(card: WalletCardEntity) {
        if (card.title.isBlank()) return
        viewModelScope.launch {
            val old = database.walletCardDao().getById(card.id)
            val app = getApplication<Application>()
            // Drop encrypted files that the edit replaced or removed.
            if (old != null) {
                if (old.frontImage != null && old.frontImage != card.frontImage) com.personalos.app.data.security.CardImageStore.delete(app, old.frontImage)
                if (old.backImage != null && old.backImage != card.backImage) com.personalos.app.data.security.CardImageStore.delete(app, old.backImage)
            }
            database.walletCardDao().upsert(card.copy(title = card.title.trim()))
        }
    }

    fun deleteWalletCard(card: WalletCardEntity) {
        moveToTrash(TrashItemKind.WALLET_CARD, card.id)
    }

    fun deleteWalletBill(bill: WalletBillEntity) {
        moveToTrash(TrashItemKind.WALLET_BILL, bill.id)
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
            if (next && task.repeatRule != "NONE") {
                // Repeating task: completing it opens the next occurrence automatically.
                val zone = ZoneId.systemDefault()
                fun shift(base: Long, steps: Long): Long {
                    val dt = java.time.Instant.ofEpochMilli(base).atZone(zone)
                    return when (task.repeatRule) {
                        "DAILY" -> dt.plusDays(steps)
                        "WEEKLY" -> dt.plusWeeks(steps)
                        else -> dt.plusMonths(steps)
                    }.toInstant().toEpochMilli()
                }
                val base = task.dueAtEpochMillis ?: now
                var steps = 1L
                var nextDue = shift(base, steps)
                while (nextDue <= now && steps < 800) {
                    steps++
                    nextDue = shift(base, steps)
                }
                val newId = UUID.randomUUID().toString()
                database.taskDao().upsert(
                    task.copy(
                        id = newId,
                        notificationId = newId.hashCode(),
                        notes = task.notes.replace("- [x] ", "- [ ] ").replace("[x] ", "[ ] "),
                        isCompleted = false,
                        completedAtEpochMillis = null,
                        dueAtEpochMillis = nextDue,
                        reminderAtEpochMillis = task.reminderAtEpochMillis?.let { shift(it, steps) },
                        isDeleted = false,
                        deletedAtEpochMillis = null,
                        createdAtEpochMillis = now,
                        updatedAtEpochMillis = now
                    )
                )
            }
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
        tagsCsv: String,
        repeatRule: String = existing?.repeatRule ?: "NONE"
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
                repeatRule = repeatRule,
                updatedAtEpochMillis = now
            ) ?: TaskEntity(
                title = title.trim(),
                notes = subtasksAndNotes.trim(),
                priority = priority,
                dueAtEpochMillis = dueAtEpochMillis,
                tagsCsv = tagsCsv.trim(),
                repeatRule = repeatRule,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            )
            database.taskDao().upsert(entity)
        }
    }

    fun restoreTask(task: TaskEntity) = restoreFromTrash(TrashItemKind.TASK, task.id)

    fun restoreNote(note: NoteEntity) = restoreFromTrash(TrashItemKind.NOTE, note.id)

    fun restoreReminder(reminder: ReminderEntity) = restoreFromTrash(TrashItemKind.REMINDER, reminder.id)

    fun deleteTask(task: TaskEntity) {
        moveToTrash(TrashItemKind.TASK, task.id)
    }

    // --- Note actions (Rich text + themes + attachments ready) ---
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
        isPinned: Boolean,
        themeKey: String = existing?.themeKey ?: "default",
        fontSizeSp: Float = existing?.fontSizeSp ?: 15f,
        lineHeightMultiplier: Float = existing?.lineHeightMultiplier ?: 1.4f,
        attachmentsJson: String = existing?.attachmentsJson ?: "[]",
        folderId: String? = existing?.folderId,
        isLocked: Boolean = existing?.isLocked ?: false
    ) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = existing?.copy(
                title = title.trim().ifEmpty { "Untitled" },
                body = body.trimEnd(),
                tagsCsv = tagsCsv.trim(),
                isPinned = isPinned,
                themeKey = themeKey,
                fontSizeSp = fontSizeSp,
                lineHeightMultiplier = lineHeightMultiplier,
                attachmentsJson = attachmentsJson,
                folderId = folderId,
                isLocked = isLocked,
                updatedAtEpochMillis = now
            ) ?: NoteEntity(
                title = title.trim().ifEmpty { "Untitled" },
                body = body.trimEnd(),
                tagsCsv = tagsCsv.trim(),
                isPinned = isPinned,
                themeKey = themeKey,
                fontSizeSp = fontSizeSp,
                lineHeightMultiplier = lineHeightMultiplier,
                attachmentsJson = attachmentsJson,
                folderId = folderId,
                isLocked = isLocked,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            )
            database.noteDao().upsert(entity)
        }
    }

    fun deleteNote(note: NoteEntity) {
        moveToTrash(TrashItemKind.NOTE, note.id)
    }

    // --- Note folders, bulk actions, lock vault ---
    val noteFoldersFlow: StateFlow<List<NoteFolderEntity>> = database.noteFolderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked

    fun lockVault() {
        _vaultUnlocked.value = false
    }

    /** Checks the typed password / pattern digits; unlocks the session on success. */
    suspend fun unlockVault(secret: String): Boolean = withContext(Dispatchers.Default) {
        val s = preferencesStore.readSettingsOnce()
        val ok = VaultCrypto.verify(secret, s.vaultSalt, s.vaultHash)
        if (ok) _vaultUnlocked.value = true
        ok
    }

    suspend fun setVaultCredential(type: String, secret: String) = withContext(Dispatchers.Default) {
        val salt = VaultCrypto.newSalt()
        preferencesStore.setVaultLock(type, salt, VaultCrypto.hash(secret, salt))
        _vaultUnlocked.value = true
    }

    /** Removes the credential (requires the current one) and unlocks every note and folder. */
    suspend fun removeVaultCredential(currentSecret: String): Boolean = withContext(Dispatchers.Default) {
        val s = preferencesStore.readSettingsOnce()
        if (!VaultCrypto.verify(currentSecret, s.vaultSalt, s.vaultHash)) return@withContext false
        database.noteDao().unlockAllNotes()
        database.noteFolderDao().unlockAllFolders()
        preferencesStore.clearVaultLock()
        _vaultUnlocked.value = false
        true
    }

    fun saveNoteFolder(existing: NoteFolderEntity?, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val folder = existing?.copy(name = clean) ?: NoteFolderEntity(
                name = clean,
                sortOrder = noteFoldersFlow.value.size
            )
            database.noteFolderDao().upsert(folder)
        }
    }

    fun setNoteFolderLocked(folder: NoteFolderEntity, locked: Boolean) {
        viewModelScope.launch { database.noteFolderDao().upsert(folder.copy(isLocked = locked)) }
    }

    /** Deleting a folder keeps its notes: they move back to "All". */
    fun deleteNoteFolder(folder: NoteFolderEntity) {
        viewModelScope.launch {
            database.noteDao().clearFolder(folder.id)
            database.noteFolderDao().deleteById(folder.id)
        }
    }

    fun moveNotesToFolder(ids: Collection<String>, folderId: String?) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            database.noteDao().moveToFolder(ids.toList(), folderId, System.currentTimeMillis())
        }
    }

    fun setNotesLocked(ids: Collection<String>, locked: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            database.noteDao().setLocked(ids.toList(), locked, System.currentTimeMillis())
        }
    }

    fun setNotesPinned(ids: Collection<String>, pinned: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            database.noteDao().setPinned(ids.toList(), pinned, System.currentTimeMillis())
        }
    }

    fun trashNotes(ids: Collection<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            database.noteDao().moveManyToTrash(ids.toList(), System.currentTimeMillis())
        }
    }

    fun restoreNotes(ids: Collection<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch { database.noteDao().restoreMany(ids.toList()) }
    }

    fun convertNoteToTask(note: NoteEntity, isAr: Boolean) {
        saveTask(null, note.title, note.body, TaskPriority.MEDIUM, null, note.tagsCsv)
        emitFeedback(if (isAr) "تم إنشاء مهمة من الملاحظة" else "Task created from note", false)
    }

    fun convertNoteToReminder(note: NoteEntity, isAr: Boolean) {
        val tomorrow9 = LocalDate.now(ZoneId.systemDefault()).plusDays(1)
            .atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        saveReminder(null, note.title.ifBlank { "Note" }, note.body.take(200), tomorrow9, RepeatRule.NONE)
        emitFeedback(if (isAr) "تم ضبط تنبيه غداً 9:00 ص" else "Reminder set for tomorrow 9:00", false)
    }

    // --- Reminder actions (Unified Notification Center across all sections) ---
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
        repeatRule: RepeatRule,
        linkedEntityType: String? = existing?.linkedEntityType,
        linkedEntityId: String? = existing?.linkedEntityId
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val entity = existing?.copy(
                title = title.trim(),
                body = body.trim(),
                triggerAtEpochMillis = triggerAtEpochMillis,
                repeatRule = repeatRule,
                linkedEntityType = linkedEntityType,
                linkedEntityId = linkedEntityId,
                isCompleted = false,
                isEnabled = true
            ) ?: ReminderEntity(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                body = body.trim(),
                triggerAtEpochMillis = triggerAtEpochMillis,
                repeatRule = repeatRule,
                linkedEntityType = linkedEntityType,
                linkedEntityId = linkedEntityId,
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

    /**
     * Notification Center: replaces any open reminders linked to the same source with one reminder
     * per trigger time (a single time, or an escalating chain for bills / debts / appointments).
     */
    fun sendToNotificationCenter(type: String, id: String, title: String, body: String, triggers: List<Long>) {
        if (triggers.isEmpty()) return
        viewModelScope.launch {
            val dao = database.reminderDao()
            dao.getAllOnce()
                .filter { it.linkedEntityType == type && it.linkedEntityId == id && !it.isCompleted }
                .forEach {
                    reminderScheduler.cancelReminder(it.id, it.notificationId)
                    dao.delete(it)
                }
            triggers.sorted().forEach { at ->
                val entity = ReminderEntity(
                    id = UUID.randomUUID().toString(),
                    title = title.ifBlank { body },
                    body = body,
                    triggerAtEpochMillis = at,
                    repeatRule = RepeatRule.NONE,
                    linkedEntityType = type,
                    linkedEntityId = id
                )
                dao.upsert(entity)
                reminderScheduler.scheduleReminder(
                    reminderId = entity.id,
                    notificationId = entity.notificationId,
                    title = entity.title,
                    body = entity.body,
                    triggerAtEpochMillis = at
                )
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        moveToTrash(TrashItemKind.REMINDER, reminder.id)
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

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setUseDynamicColor(enabled) }
    }

    fun setHubHidden(hub: String, hidden: Boolean) {
        viewModelScope.launch { preferencesStore.setHubHidden(hub, hidden) }
    }

    fun setViewMode(section: String, mode: String) {
        viewModelScope.launch { preferencesStore.setViewMode(section, mode) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setAppLockEnabled(enabled) }
    }

    fun setDailyDigest(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            preferencesStore.setDailyDigest(enabled, hour, minute)
            DailyDigestScheduler.apply(getApplication(), enabled, hour, minute)
        }
    }

    fun finishOnboarding(loadSample: Boolean) {
        viewModelScope.launch {
            if (loadSample) {
                loadSampleDataset(replaceExisting = false)
            }
            preferencesStore.setOnboardingDone(true)
        }
    }

    fun emitFeedback(message: String, isError: Boolean = false) {
        _feedback.tryEmit(BackupFeedback(message, isError))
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
                replaceExisting = replaceExisting,
                context = getApplication()
            )
            _feedback.tryEmit(BackupFeedback("Sample data loaded"))
        }
    }

    fun clearAllDemoOrUserData() {
        viewModelScope.launch {
            SampleDataSeeder.clearAllUserData(database = database, context = getApplication())
            _feedback.tryEmit(BackupFeedback("All data cleared cleanly"))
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