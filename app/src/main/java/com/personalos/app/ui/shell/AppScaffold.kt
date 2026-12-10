package com.personalos.app.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.navigation.Destination
import com.personalos.app.ui.navigation.DoubleBottomNavBar
import com.personalos.app.ui.navigation.DoubleNavMetrics
import com.personalos.app.ui.navigation.LocalBottomContentPadding
import com.personalos.app.ui.screens.GoalsHabitsFocusScreen
import com.personalos.app.ui.screens.GrowthHubTab
import com.personalos.app.ui.screens.NotesScreen
import com.personalos.app.ui.screens.ProjectsScheduleResourcesScreen
import com.personalos.app.ui.screens.RemindersScreen
import com.personalos.app.ui.screens.SettingsScreen
import com.personalos.app.ui.screens.TasksScreen
import com.personalos.app.ui.screens.TodayScreen
import com.personalos.app.ui.screens.WalletScreen
import com.personalos.app.ui.screens.WorkspaceHubTab
import com.personalos.app.ui.theme.PersonalOsTheme

@Composable
fun AppScaffold(viewModel: MainViewModel) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val backupBusy by viewModel.backupBusy.collectAsStateWithLifecycle()

    val todayState by viewModel.todayUiState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksUiState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesUiState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersUiState.collectAsStateWithLifecycle()
    val walletTransactions by viewModel.walletTransactionsFlow.collectAsStateWithLifecycle()
    val walletBalance by viewModel.walletBalanceFlow.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { fb ->
            snackbarHostState.showSnackbar(fb.message)
        }
    }

    PersonalOsTheme(
        themeMode = settings.themeMode,
        language = settings.language
    ) {
        val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val safeBottomPadding = PaddingValues(
            bottom = DoubleNavMetrics.TotalBarContentHeight + systemNavBottom + 16.dp
        )

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                DoubleBottomNavBar(
                    currentDestination = currentDestination,
                    language = settings.language,
                    onSelect = viewModel::navigateTo
                )
            }
        ) { innerPadding ->
            CompositionLocalProvider(LocalBottomContentPadding provides safeBottomPadding) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    when (currentDestination) {
                        Destination.TODAY -> TodayScreen(
                            state = todayState,
                            language = settings.language,
                            onToggleTask = viewModel::toggleTaskCompleted,
                            onToggleHabit = viewModel::toggleHabitForToday,
                            onDoneReminder = viewModel::markReminderDone,
                            onNavigate = viewModel::navigateTo,
                            onLoadSample = { viewModel.loadSampleDataset(replaceExisting = false) }
                        )

                        Destination.TASKS -> TasksScreen(
                            state = tasksState,
                            language = settings.language,
                            onSelectPriority = viewModel::setTaskPriorityFilter,
                            onToggleComplete = viewModel::toggleTaskCompleted,
                            onToggleSubtask = viewModel::toggleTaskSubtask,
                            onQuickReschedule = viewModel::quickRescheduleTask,
                            onSaveTask = viewModel::saveTask,
                            onDeleteTask = viewModel::deleteTask
                        )

                        Destination.PROJECTS -> ProjectsScheduleResourcesScreen(
                            viewModel = viewModel,
                            initialTab = WorkspaceHubTab.PROJECTS
                        )

                        Destination.SCHEDULE -> ProjectsScheduleResourcesScreen(
                            viewModel = viewModel,
                            initialTab = WorkspaceHubTab.SCHEDULE
                        )

                        Destination.FOCUS -> GoalsHabitsFocusScreen(
                            viewModel = viewModel,
                            initialTab = GrowthHubTab.FOCUS
                        )

                        Destination.GOALS -> GoalsHabitsFocusScreen(
                            viewModel = viewModel,
                            initialTab = GrowthHubTab.GOALS
                        )

                        Destination.HABITS -> GoalsHabitsFocusScreen(
                            viewModel = viewModel,
                            initialTab = GrowthHubTab.HABITS
                        )

                        Destination.NOTES -> NotesScreen(
                            state = notesState,
                            language = settings.language,
                            onSelectFilter = viewModel::setNoteFilter,
                            onSelectTag = viewModel::setNoteTagFilter,
                            onTogglePin = viewModel::toggleNotePinned,
                            onToggleChecklistLine = viewModel::toggleNoteChecklistLine,
                            onSaveNote = viewModel::saveNote,
                            onDeleteNote = viewModel::deleteNote
                        )

                        Destination.RESOURCES -> ProjectsScheduleResourcesScreen(
                            viewModel = viewModel,
                            initialTab = WorkspaceHubTab.RESOURCES
                        )

                        Destination.WALLET -> WalletScreen(
                            transactions = walletTransactions,
                            netBalanceMinor = walletBalance,
                            currencyCode = settings.currencyCode,
                            language = settings.language,
                            onLoadSample = { viewModel.loadSampleDataset(replaceExisting = false) }
                        )

                        Destination.REMINDERS -> RemindersScreen(
                            state = remindersState,
                            language = settings.language,
                            onSelectFilter = viewModel::setReminderFilter,
                            onDone = viewModel::markReminderDone,
                            onSnooze = viewModel::snoozeReminder,
                            onReschedule = viewModel::rescheduleReminder,
                            onSaveReminder = viewModel::saveReminder,
                            onDelete = viewModel::deleteReminder
                        )

                        Destination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            backupBusy = backupBusy,
                            onSetTheme = viewModel::setThemeMode,
                            onSetLanguage = viewModel::setLanguage,
                            onSetCurrency = viewModel::setCurrencyCode,
                            onSaveGithubConfig = viewModel::saveGithubConfig,
                            onClearGithubToken = viewModel::clearGithubToken,
                            onLoadSampleData = viewModel::loadSampleDataset,
                            onExportBackup = viewModel::exportEncryptedBackup,
                            onImportBackup = viewModel::importEncryptedBackup,
                            onPushGithub = viewModel::pushBackupToGitHub,
                            onPullGithub = viewModel::pullBackupFromGitHub
                        )
                    }
                }
            }
        }
    }
}