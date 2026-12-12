package com.personalos.app.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.core.scheduler.AndroidReminderScheduler
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.local.ReminderEntity
import com.personalos.app.data.local.TaskEntity
import com.personalos.app.data.local.TransactionType
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.ui.MainActivity
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

private const val EXTRA_ITEM_TYPE = "com.personalos.app.extra.ITEM_TYPE"
private const val EXTRA_ITEM_ID = "com.personalos.app.extra.ITEM_ID"
private const val ITEM_TYPE_TASK = "TASK"
private const val ITEM_TYPE_REMINDER = "REMINDER"

data class PersonalOsWidgetChecklistEntry(
    val id: String,
    val type: String,
    val title: String,
    val subtitle: String,
    val isCompleted: Boolean
)

data class PersonalOsWidgetSnapshot(
    val openTasksCount: Int,
    val overdueTasksCount: Int,
    val pendingRemindersCount: Int,
    val todayFocusMinutes: Int,
    val netWalletMinorUnits: Long,
    val hasWalletEntries: Boolean,
    val currencyCode: String,
    val nextReminders: List<ReminderEntity>,
    val topTasks: List<TaskEntity>,
    val checklistEntries: List<PersonalOsWidgetChecklistEntry>,
    val language: AppLanguage,
    val isDarkTheme: Boolean
) {
    val isEmpty: Boolean
        get() = openTasksCount == 0 &&
            pendingRemindersCount == 0 &&
            todayFocusMinutes == 0 &&
            !hasWalletEntries &&
            checklistEntries.isEmpty()
}

object PersonalOsWidgetUpdater {

    const val ACTION_REFRESH_WIDGET = "com.personalos.app.ACTION_REFRESH_WIDGET"
    const val ACTION_TOGGLE_WIDGET_ITEM = "com.personalos.app.ACTION_TOGGLE_WIDGET_ITEM"
    const val EXTRA_QUICK_ADD = "com.personalos.app.extra.QUICK_ADD"

    suspend fun loadSnapshot(context: Context): PersonalOsWidgetSnapshot = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val database = AppDatabase.getInstance(appContext)
        val settings = runCatching {
            SecurePreferencesStore(appContext).settingsFlow.first()
        }.getOrNull()

        val language = settings?.language ?: AppLanguage.ENGLISH
        val isAr = language == AppLanguage.ARABIC
        val currencyCode = settings?.currencyCode ?: "EGP"
        val isDark = when (settings?.themeMode ?: AppThemeMode.SYSTEM) {
            AppThemeMode.DARK, AppThemeMode.AMOLED, AppThemeMode.MIDNIGHT -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.SYSTEM -> {
                val nightFlags = appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }

        val now = System.currentTimeMillis()
        val dayStartMillis = LocalDate.now(ZoneId.systemDefault())
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val summary = database.reminderDao().getWidgetTodaySummary(now, dayStartMillis)
        val activeReminders = database.reminderDao().getActiveScheduledOnce().take(3)
        val openTasks = database.taskDao().getAllOnce()
            .filter { !it.isCompleted }
            .sortedBy { it.dueAtEpochMillis ?: Long.MAX_VALUE }
            .take(5)

        val walletEntries = database.walletDao().getAllOnce()
        val netWalletMinor = walletEntries.sumOf { tx ->
            if (tx.type == TransactionType.INCOME) tx.amountMinorUnits else -tx.amountMinorUnits
        }

        val entries = buildList {
            activeReminders.forEach { reminder ->
                val timeStr = BidiUtils.formatTime24h(reminder.triggerAtEpochMillis)
                add(
                    PersonalOsWidgetChecklistEntry(
                        id = reminder.id,
                        type = ITEM_TYPE_REMINDER,
                        title = reminder.title,
                        subtitle = if (isAr) "تنبيه • $timeStr" else "Reminder • $timeStr",
                        isCompleted = reminder.isCompleted
                    )
                )
            }
            openTasks.forEach { task ->
                val dueSub = task.dueAtEpochMillis?.let { due ->
                    val prefix = if (isAr) "موعد" else "Due"
                    "$prefix ${BidiUtils.formatShortDate(due)}"
                } ?: (if (isAr) "مهمة مفتوحة" else "Open Task")
                add(
                    PersonalOsWidgetChecklistEntry(
                        id = task.id,
                        type = ITEM_TYPE_TASK,
                        title = task.title,
                        subtitle = dueSub,
                        isCompleted = task.isCompleted
                    )
                )
            }
        }

        PersonalOsWidgetSnapshot(
            openTasksCount = summary.openTasksCount,
            overdueTasksCount = summary.overdueTasksCount,
            pendingRemindersCount = summary.pendingRemindersCount,
            todayFocusMinutes = summary.todayFocusMinutes,
            netWalletMinorUnits = netWalletMinor,
            hasWalletEntries = walletEntries.isNotEmpty(),
            currencyCode = currencyCode,
            nextReminders = activeReminders,
            topTasks = openTasks,
            checklistEntries = entries,
            language = language,
            isDarkTheme = isDark
        )
    }

    suspend fun toggleChecklistEntry(context: Context, itemType: String, itemId: String) {
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            val database = AppDatabase.getInstance(appContext)
            when (itemType) {
                ITEM_TYPE_TASK -> {
                    val task = database.taskDao().getAllOnce().firstOrNull { it.id == itemId } ?: return@withContext
                    val nextCompleted = !task.isCompleted
                    val now = System.currentTimeMillis()
                    database.taskDao().setCompleted(
                        id = task.id,
                        completed = nextCompleted,
                        completedAt = if (nextCompleted) now else null,
                        updatedAt = now
                    )
                }

                ITEM_TYPE_REMINDER -> {
                    val reminder = database.reminderDao().getAllOnce().firstOrNull { it.id == itemId } ?: return@withContext
                    val nextDone = !reminder.isCompleted
                    val scheduler = AndroidReminderScheduler(appContext)
                    if (nextDone) {
                        scheduler.cancelReminder(reminder.id, reminder.notificationId)
                    } else if (reminder.triggerAtEpochMillis > System.currentTimeMillis()) {
                        scheduler.scheduleReminder(
                            reminderId = reminder.id,
                            notificationId = reminder.notificationId,
                            title = reminder.title,
                            body = reminder.body,
                            triggerAtEpochMillis = reminder.triggerAtEpochMillis
                        )
                    }
                    database.reminderDao().updateStatus(
                        id = reminder.id,
                        completed = nextDone,
                        enabled = !nextDone
                    )
                }
            }
        }
        refreshAll(appContext)
    }

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, PersonalOsWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val snapshot = loadSnapshot(appContext)
        val listViewId = resolveResId(appContext, "widget_items_list", "id")
        withContext(Dispatchers.Main) {
            widgetIds.forEach { widgetId ->
                val views = buildRemoteViews(appContext, widgetId, snapshot)
                manager.updateAppWidget(widgetId, views)
                if (listViewId != 0) {
                    manager.notifyAppWidgetViewDataChanged(widgetId, listViewId)
                }
            }
        }
    }

    fun triggerRefreshBroadcast(context: Context) {
        val intent = Intent(context.applicationContext, PersonalOsWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGET
        }
        context.applicationContext.sendBroadcast(intent)
    }

    fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        snapshot: PersonalOsWidgetSnapshot
    ): RemoteViews {
        val isAr = snapshot.language == AppLanguage.ARABIC
        val launchPendingIntent = PendingIntent.getActivity(
            context,
            1001,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val quickAddPendingIntent = PendingIntent.getActivity(
            context,
            1003,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_ADD, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val refreshPendingIntent = PendingIntent.getBroadcast(
            context,
            1002,
            Intent(context, PersonalOsWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryLayoutId = resolveResId(context, "widget_personal_os_summary", "layout")
        if (summaryLayoutId != 0) {
            return bindSummaryChecklistLayout(
                context = context,
                widgetId = widgetId,
                layoutId = summaryLayoutId,
                snapshot = snapshot,
                isAr = isAr,
                launchPendingIntent = launchPendingIntent,
                quickAddPendingIntent = quickAddPendingIntent,
                refreshPendingIntent = refreshPendingIntent
            )
        }

        val customLayoutId = resolveResId(context, "personal_os_widget", "layout")
        if (customLayoutId != 0) {
            return bindCustomLayout(
                context = context,
                layoutId = customLayoutId,
                snapshot = snapshot,
                isAr = isAr,
                launchPendingIntent = launchPendingIntent,
                refreshPendingIntent = refreshPendingIntent
            )
        }

        val fallbackViews = RemoteViews(context.packageName, android.R.layout.simple_list_item_1)
        val bgColor = if (snapshot.isDarkTheme) Color.parseColor("#131C24") else Color.parseColor("#FFFFFF")
        val textColor = if (snapshot.isDarkTheme) Color.parseColor("#F1F5F9") else Color.parseColor("#0F172A")

        fallbackViews.setInt(android.R.id.text1, "setBackgroundColor", bgColor)
        fallbackViews.setTextColor(android.R.id.text1, textColor)
        fallbackViews.setTextViewText(android.R.id.text1, buildCompactSummaryText(snapshot, isAr))
        fallbackViews.setOnClickPendingIntent(android.R.id.text1, launchPendingIntent)
        return fallbackViews
    }

    private fun bindSummaryChecklistLayout(
        context: Context,
        widgetId: Int,
        layoutId: Int,
        snapshot: PersonalOsWidgetSnapshot,
        isAr: Boolean,
        launchPendingIntent: PendingIntent,
        quickAddPendingIntent: PendingIntent,
        refreshPendingIntent: PendingIntent
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)

        val titleId = resolveResId(context, "widget_title", "id")
        val addBtnId = resolveResId(context, "widget_btn_add", "id")
        val refreshBtnId = resolveResId(context, "widget_btn_refresh", "id")
        val summaryLineId = resolveResId(context, "widget_summary_line", "id")
        val listId = resolveResId(context, "widget_items_list", "id")
        val emptyId = resolveResId(context, "widget_empty_text", "id")

        if (titleId != 0) {
            views.setTextViewText(titleId, if (isAr) "نظامي الشخصي" else "Personal OS")
            views.setOnClickPendingIntent(titleId, launchPendingIntent)
        }
        if (addBtnId != 0) {
            views.setOnClickPendingIntent(addBtnId, quickAddPendingIntent)
        }
        if (refreshBtnId != 0) {
            views.setOnClickPendingIntent(refreshBtnId, refreshPendingIntent)
        }
        if (summaryLineId != 0) {
            val walletText = formatCurrencyForWidget(
                minorUnits = snapshot.netWalletMinorUnits,
                currencyCode = snapshot.currencyCode,
                isAr = isAr
            )
            val summaryText = if (isAr) {
                "المهام ${BidiUtils.isolateLtr("${snapshot.openTasksCount}")} • التنبيهات ${BidiUtils.isolateLtr("${snapshot.pendingRemindersCount}")} • التركيز ${BidiUtils.isolateLtr("${snapshot.todayFocusMinutes}د")} • $walletText"
            } else {
                "Tasks ${snapshot.openTasksCount} • Alerts ${snapshot.pendingRemindersCount} • Focus ${snapshot.todayFocusMinutes}m • $walletText"
            }
            views.setTextViewText(summaryLineId, summaryText)
            views.setOnClickPendingIntent(summaryLineId, launchPendingIntent)
        }

        if (listId != 0) {
            val serviceIntent = Intent(context, PersonalOsWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(listId, serviceIntent)

            val toggleTemplateIntent = Intent(context, PersonalOsWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_WIDGET_ITEM
            }
            val toggleTemplatePendingIntent = PendingIntent.getBroadcast(
                context,
                2001,
                toggleTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(listId, toggleTemplatePendingIntent)

            if (emptyId != 0) {
                views.setEmptyView(listId, emptyId)
                views.setTextViewText(
                    emptyId,
                    if (isAr) "لا توجد مهام أو تنبيهات معلقة • اضغط + للإضافة" else "No pending items • Tap + to quick add"
                )
            }
        }

        return views
    }

    private fun bindCustomLayout(
        context: Context,
        layoutId: Int,
        snapshot: PersonalOsWidgetSnapshot,
        isAr: Boolean,
        launchPendingIntent: PendingIntent,
        refreshPendingIntent: PendingIntent
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)

        val rootId = resolveResId(context, "widget_root", "id")
        val titleId = resolveResId(context, "widget_title", "id")
        val subtitleId = resolveResId(context, "widget_subtitle", "id")
        val tasksMetricId = resolveResId(context, "widget_tasks_metric", "id")
        val remindersMetricId = resolveResId(context, "widget_reminders_metric", "id")
        val walletMetricId = resolveResId(context, "widget_wallet_metric", "id")
        val summaryId = resolveResId(context, "widget_items_summary", "id")
        val emptyId = resolveResId(context, "widget_empty_state", "id")
        val refreshBtnId = resolveResId(context, "widget_refresh_btn", "id")

        if (rootId != 0) {
            views.setOnClickPendingIntent(rootId, launchPendingIntent)
        }
        if (refreshBtnId != 0) {
            views.setOnClickPendingIntent(refreshBtnId, refreshPendingIntent)
        }
        if (titleId != 0) {
            views.setTextViewText(titleId, if (isAr) "نظامي الشخصي" else "Personal OS")
        }
        if (subtitleId != 0) {
            val dateStr = BidiUtils.formatShortDate(System.currentTimeMillis())
            views.setTextViewText(
                subtitleId,
                if (isAr) "ملخص اليوم • $dateStr" else "Today Overview • $dateStr"
            )
        }
        if (tasksMetricId != 0) {
            val label = if (isAr) {
                "المهام: ${BidiUtils.isolateLtr("${snapshot.openTasksCount}")}"
            } else {
                "Tasks: ${snapshot.openTasksCount}"
            }
            views.setTextViewText(tasksMetricId, label)
        }
        if (remindersMetricId != 0) {
            val label = if (isAr) {
                "التنبيهات: ${BidiUtils.isolateLtr("${snapshot.pendingRemindersCount}")}"
            } else {
                "Alerts: ${snapshot.pendingRemindersCount}"
            }
            views.setTextViewText(remindersMetricId, label)
        }
        if (walletMetricId != 0) {
            val walletFormatted = formatCurrencyForWidget(
                minorUnits = snapshot.netWalletMinorUnits,
                currencyCode = snapshot.currencyCode,
                isAr = isAr
            )
            views.setTextViewText(walletMetricId, walletFormatted)
        }

        val itemsText = buildItemsLines(snapshot, isAr)
        if (summaryId != 0 && emptyId != 0) {
            if (snapshot.isEmpty || itemsText.isBlank()) {
                views.setViewVisibility(summaryId, View.GONE)
                views.setViewVisibility(emptyId, View.VISIBLE)
                views.setTextViewText(
                    emptyId,
                    if (isAr) "يومك هادئ ومنظم • اضغط للبدء" else "All clear today • Tap to open Personal OS"
                )
            } else {
                views.setViewVisibility(emptyId, View.GONE)
                views.setViewVisibility(summaryId, View.VISIBLE)
                views.setTextViewText(summaryId, itemsText)
            }
        } else if (summaryId != 0) {
            views.setTextViewText(
                summaryId,
                itemsText.ifBlank {
                    if (isAr) "لا توجد عناصر معلقة" else "No pending tasks or alerts"
                }
            )
        }

        return views
    }

    private fun buildCompactSummaryText(
        snapshot: PersonalOsWidgetSnapshot,
        isAr: Boolean
    ): String {
        if (snapshot.isEmpty) {
            return if (isAr) {
                "نظامي الشخصي\nلا توجد بيانات بعد • اضغط للإضافة"
            } else {
                "Personal OS\nNo offline data yet • Tap to get started"
            }
        }

        val header = if (isAr) "نظامي الشخصي" else "Personal OS"
        val walletText = formatCurrencyForWidget(
            minorUnits = snapshot.netWalletMinorUnits,
            currencyCode = snapshot.currencyCode,
            isAr = isAr
        )
        val countsLine = if (isAr) {
            "المهام ${BidiUtils.isolateLtr("${snapshot.openTasksCount}")} • التنبيهات ${BidiUtils.isolateLtr("${snapshot.pendingRemindersCount}")} • $walletText"
        } else {
            "Tasks ${snapshot.openTasksCount} • Alerts ${snapshot.pendingRemindersCount} • $walletText"
        }
        val items = buildItemsLines(snapshot, isAr)
        return buildString {
            append(header)
            append('\n')
            append(countsLine)
            if (items.isNotBlank()) {
                append('\n')
                append(items)
            }
        }
    }

    private fun buildItemsLines(
        snapshot: PersonalOsWidgetSnapshot,
        isAr: Boolean
    ): String {
        val lines = mutableListOf<String>()
        snapshot.nextReminders.forEach { reminder ->
            val timeStr = BidiUtils.formatTime24h(reminder.triggerAtEpochMillis)
            val prefix = if (isAr) "تنبيه" else "Alert"
            lines.add("• [$prefix $timeStr] ${reminder.title}")
        }
        snapshot.topTasks.forEach { task ->
            val prefix = if (isAr) "مهمة" else "Task"
            lines.add("• [$prefix] ${task.title}")
        }
        return lines.joinToString("\n")
    }

    fun formatCurrencyForWidget(
        minorUnits: Long,
        currencyCode: String,
        isAr: Boolean
    ): String {
        val negative = minorUnits < 0L
        val absMajor = abs(minorUnits) / 100.0
        val formatter = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
        val sign = when {
            negative -> "-"
            minorUnits > 0L -> "+"
            else -> ""
        }
        val displayCurrency = if (isAr && currencyCode.equals("EGP", ignoreCase = true)) {
            "ج.م"
        } else {
            currencyCode
        }
        return BidiUtils.isolateLtr("$sign${formatter.format(absMajor)} $displayCurrency")
    }

    fun resolveResId(context: Context, name: String, defType: String): Int =
        context.resources.getIdentifier(name, defType, context.packageName)
}

class PersonalOsWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        PersonalOsRemoteViewsFactory(applicationContext)
}

private class PersonalOsRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var entries: List<PersonalOsWidgetChecklistEntry> = emptyList()

    override fun onCreate() = reloadEntries()

    override fun onDataSetChanged() = reloadEntries()

    private fun reloadEntries() {
        val snapshot = runBlocking {
            PersonalOsWidgetUpdater.loadSnapshot(context)
        }
        entries = snapshot.checklistEntries
    }

    override fun onDestroy() {
        entries = emptyList()
    }

    override fun getCount(): Int = entries.size

    override fun getViewAt(position: Int): RemoteViews? {
        if (position !in entries.indices) return null
        val item = entries[position]
        val itemLayoutId = PersonalOsWidgetUpdater.resolveResId(context, "widget_checklist_item", "layout")
        if (itemLayoutId == 0) return null

        val rowViews = RemoteViews(context.packageName, itemLayoutId)
        val rowId = PersonalOsWidgetUpdater.resolveResId(context, "widget_item_row", "id")
        val checkIconId = PersonalOsWidgetUpdater.resolveResId(context, "widget_item_check_icon", "id")
        val titleId = PersonalOsWidgetUpdater.resolveResId(context, "widget_item_title", "id")
        val subtitleId = PersonalOsWidgetUpdater.resolveResId(context, "widget_item_subtitle", "id")

        if (titleId != 0) {
            rowViews.setTextViewText(titleId, item.title)
        }
        if (subtitleId != 0) {
            rowViews.setTextViewText(subtitleId, item.subtitle)
        }
        if (checkIconId != 0) {
            val iconRes = if (item.isCompleted) {
                android.R.drawable.checkbox_on_background
            } else {
                android.R.drawable.checkbox_off_background
            }
            rowViews.setImageViewResource(checkIconId, iconRes)
        }

        val fillInIntent = Intent().apply {
            putExtra(EXTRA_ITEM_TYPE, item.type)
            putExtra(EXTRA_ITEM_ID, item.id)
        }
        if (rowId != 0) {
            rowViews.setOnClickFillInIntent(rowId, fillInIntent)
        }
        if (checkIconId != 0) {
            rowViews.setOnClickFillInIntent(checkIconId, fillInIntent)
        }

        return rowViews
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        entries.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}

class PersonalOsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val snapshot = PersonalOsWidgetUpdater.loadSnapshot(appContext)
                val listViewId = PersonalOsWidgetUpdater.resolveResId(appContext, "widget_items_list", "id")
                withContext(Dispatchers.Main) {
                    appWidgetIds.forEach { widgetId ->
                        val views = PersonalOsWidgetUpdater.buildRemoteViews(appContext, widgetId, snapshot)
                        appWidgetManager.updateAppWidget(widgetId, views)
                        if (listViewId != 0) {
                            appWidgetManager.notifyAppWidgetViewDataChanged(widgetId, listViewId)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            PersonalOsWidgetUpdater.ACTION_REFRESH_WIDGET -> {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        PersonalOsWidgetUpdater.refreshAll(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            PersonalOsWidgetUpdater.ACTION_TOGGLE_WIDGET_ITEM -> {
                val itemType = intent.getStringExtra(EXTRA_ITEM_TYPE) ?: return
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID) ?: return
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        PersonalOsWidgetUpdater.toggleChecklistEntry(appContext, itemType, itemId)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}