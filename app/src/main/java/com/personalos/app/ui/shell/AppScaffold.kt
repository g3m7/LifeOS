package com.personalos.app.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.components.LocalOnOpenSearch
import com.personalos.app.ui.components.LocalOnQuickAdd
import com.personalos.app.ui.components.LocalPreferencesStore
import com.personalos.app.ui.components.LocalShowUndo
import com.personalos.app.ui.components.LocalTrash
import com.personalos.app.ui.components.TrashActions
import com.personalos.app.ui.components.LocalUserSettings
import com.personalos.app.ui.features.AppLockGate
import com.personalos.app.ui.features.GlobalSearchOverlay
import com.personalos.app.ui.features.OnboardingScreen
import com.personalos.app.ui.features.QuickAddSheet
import com.personalos.app.ui.screens.ReportsScreen
import kotlinx.coroutines.launch
import com.personalos.app.ui.navigation.Destination
import com.personalos.app.ui.navigation.DoubleBottomNavBar
import com.personalos.app.ui.navigation.Hub
import com.personalos.app.ui.components.LocalOnOpenSettings
import com.personalos.app.ui.components.LocalNavigate
import com.personalos.app.ui.components.LocalSendToNotifications
import com.personalos.app.ui.components.NotificationRules
import com.personalos.app.ui.components.NotifySource
import com.personalos.app.ui.components.SendToNotificationSheet
import com.personalos.app.ui.components.LocalSetViewMode
import androidx.compose.runtime.mutableStateMapOf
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
import com.personalos.app.ui.theme.AppLanguage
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

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isAr = settings.language == AppLanguage.ARABIC
    var searchOpen by remember { mutableStateOf(false) }
    var quickAddOpen by remember { mutableStateOf(false) }

    // The notes vault re-locks when you leave Notes or send the app to the background.
    LaunchedEffect(currentDestination) {
        if (currentDestination != Destination.NOTES) viewModel.lockVault()
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) viewModel.lockVault()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val timer = viewModel.focusTimer
    // The focus timer lives in the ViewModel; its ticker runs here so it keeps going on every screen.
    LaunchedEffect(timer.running, timer.mode) {
        timer.runTicker { minutes ->
            viewModel.logCompletedFocusSession(timer.label, minutes)
        }
    }

    // Back from any screen returns to Today first, instead of leaving the app.
    BackHandler(enabled = currentDestination != Destination.TODAY && !searchOpen && !quickAddOpen) {
        viewModel.navigateTo(Destination.TODAY)
    }

    val showUndo: (String, String, () -> Unit) -> Unit = { message, actionLabel, onAction ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    val lastInHub = remember { mutableStateMapOf<Hub, Destination>() }
    LaunchedEffect(currentDestination) {
        Hub.of(currentDestination)?.let { lastInHub[it] = currentDestination }
    }

    var notifySource by remember { mutableStateOf<NotifySource?>(null) }

    val trashItems by viewModel.trashItemsFlow.collectAsStateWithLifecycle()
    val trashActions = TrashActions(
        items = trashItems,
        moveToTrash = { kind, id, title ->
            viewModel.moveToTrash(kind, id)
            showUndo(
                if (isAr) "تم نقل \"$title\" إلى السلة" else "\"$title\" moved to Trash",
                if (isAr) "تراجع" else "Undo"
            ) { viewModel.restoreFromTrash(kind, id) }
        },
        restore = { kind, id -> viewModel.restoreFromTrash(kind, id) },
        deleteForever = { kind, id -> viewModel.deleteForever(kind, id) },
        emptyAll = { viewModel.emptyTrash() }
    )

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { fb ->
            snackbarHostState.showSnackbar(fb.message)
        }
    }

    PersonalOsTheme(
        themeMode = settings.themeMode,
        language = settings.language,
        useDynamicColor = settings.useDynamicColor
    ) {
        if (!settings.isLoaded) {
            // Wait for the first DataStore read so language / lock / onboarding never flash defaults.
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            return@PersonalOsTheme
        }
        if (!settings.onboardingDone) {
            OnboardingScreen(
                settings = settings,
                onSetLanguage = viewModel::setLanguage,
                onSetTheme = viewModel::setThemeMode,
                onFinish = viewModel::finishOnboarding
            )
            return@PersonalOsTheme
        }
        AppLockGate(enabled = settings.appLockEnabled, isAr = isAr) {
        val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val safeBottomPadding = PaddingValues(
            bottom = DoubleNavMetrics.TotalBarContentHeight + systemNavBottom + 16.dp
        )

        CompositionLocalProvider(
            LocalUserSettings provides settings,
            LocalPreferencesStore provides viewModel.preferencesStore,
            LocalOnOpenSearch provides { searchOpen = true },
            LocalOnQuickAdd provides { quickAddOpen = true },
            LocalShowUndo provides showUndo,
            LocalTrash provides trashActions,
            LocalOnOpenSettings provides (if (currentDestination == Destination.SETTINGS) null else { { viewModel.navigateTo(Destination.SETTINGS) } }),
            LocalNavigate provides { d -> viewModel.navigateTo(d) },
            LocalSetViewMode provides { section, mode -> viewModel.setViewMode(section, mode) },
            LocalSendToNotifications provides { src -> notifySource = src }
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                DoubleBottomNavBar(
                    currentDestination = currentDestination,
                    language = settings.language,
                    hiddenHubs = settings.hiddenHubs,
                    onSelect = { hub ->
                        // Re-tapping the current hub does nothing; otherwise reopen the last tab used in it.
                        if (Hub.of(currentDestination) != hub) {
                            viewModel.navigateTo(lastInHub[hub] ?: hub.home)
                        }
                    }
                )
            }
        ) { innerPadding ->
            CompositionLocalProvider(LocalBottomContentPadding provides safeBottomPadding) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    val pagePreset = settings.pageThemes[currentDestination.name]
                    val pageColors = pagePreset?.resolveColors(com.personalos.app.ui.theme.LocalIsDarkTheme.current)
                    val baseScheme = MaterialTheme.colorScheme
                    MaterialTheme(
                        colorScheme = if (pageColors != null) baseScheme.copy(
                            surface = pageColors.first,
                            outlineVariant = pageColors.third
                        ) else baseScheme,
                        typography = MaterialTheme.typography,
                        shapes = MaterialTheme.shapes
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
                            onSaveTask = { e, t, n, p, d, tags, rep -> viewModel.saveTask(e, t, n, p, d, tags, rep) },
                            onDeleteTask = viewModel::deleteTask,
                            onRestoreTask = viewModel::restoreTask
                        )

                        // Hub destinations share ONE branch so tab state survives switching between them.
                        Destination.PROJECTS, Destination.SCHEDULE, Destination.RESOURCES ->
                            ProjectsScheduleResourcesScreen(
                                viewModel = viewModel,
                                initialTab = when (currentDestination) {
                                    Destination.SCHEDULE -> WorkspaceHubTab.SCHEDULE
                                    Destination.RESOURCES -> WorkspaceHubTab.RESOURCES
                                    else -> WorkspaceHubTab.PROJECTS
                                }
                            )

                        Destination.FOCUS, Destination.GOALS, Destination.HABITS ->
                            GoalsHabitsFocusScreen(
                                viewModel = viewModel,
                                initialTab = when (currentDestination) {
                                    Destination.GOALS -> GrowthHubTab.GOALS
                                    Destination.HABITS -> GrowthHubTab.HABITS
                                    else -> GrowthHubTab.FOCUS
                                }
                            )

                        Destination.NOTES -> NotesScreen(
                            viewModel = viewModel,
                            language = settings.language
                        )

                        Destination.WALLET -> WalletScreen(
                            viewModel = viewModel,
                            onShowUndoSnackbar = { label, onUndo ->
                                val result = snackbarHostState.showSnackbar(
                                    message = if (isAr) "تم نقل \"$label\" إلى سلة المهملات" else "Moved \"$label\" to Trash",
                                    actionLabel = if (isAr) "تراجع" else "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onUndo()
                                }
                            }
                        )

                        Destination.REMINDERS -> RemindersScreen(
                            state = remindersState,
                            language = settings.language,
                            onSelectFilter = viewModel::setReminderFilter,
                            onDone = viewModel::markReminderDone,
                            onSnooze = viewModel::snoozeReminder,
                            onReschedule = viewModel::rescheduleReminder,
                            onSaveReminder = viewModel::saveReminder,
                            onDelete = viewModel::deleteReminder,
                            onRestore = viewModel::restoreReminder
                        )

                        Destination.REPORTS -> ReportsScreen(viewModel = viewModel)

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
                            onPullGithub = viewModel::pullBackupFromGitHub,
                            onSetDynamicColor = viewModel::setUseDynamicColor,
                            onSetAppLock = viewModel::setAppLockEnabled,
                            onSetDailyDigest = viewModel::setDailyDigest,
                            onOpenReports = { viewModel.navigateTo(Destination.REPORTS) },
                            onSetHubHidden = viewModel::setHubHidden,
                            onSetVault = viewModel::setVaultCredential,
                            onRemoveVault = viewModel::removeVaultCredential,
                            onVerifyVault = viewModel::unlockVault
                        )
                    }
                    }
                }
            }
        }
        notifySource?.let { src ->
            SendToNotificationSheet(
                source = src,
                isAr = isAr,
                onDismiss = { notifySource = null },
                onConfirm = { times ->
                    viewModel.sendToNotificationCenter(
                        type = src.type,
                        id = src.id,
                        title = src.title,
                        body = (if (isAr) "من: " else "From: ") + NotificationRules.sourceLabel(src.type, isAr),
                        triggers = times
                    )
                }
            )
        }
        if (searchOpen) {
            GlobalSearchOverlay(
                viewModel = viewModel,
                isAr = isAr,
                onClose = { searchOpen = false },
                onOpen = { dest ->
                    searchOpen = false
                    viewModel.navigateTo(dest)
                }
            )
        }
        if (quickAddOpen) {
            QuickAddSheet(
                viewModel = viewModel,
                isAr = isAr,
                currencyCode = settings.currencyCode,
                onDismiss = { quickAddOpen = false }
            )
        }
        }
        }
        }
    }
}
