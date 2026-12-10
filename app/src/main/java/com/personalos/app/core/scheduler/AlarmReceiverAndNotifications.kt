package com.personalos.app.core.scheduler

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.local.ReminderEntity
import com.personalos.app.data.local.RepeatRule
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.ui.MainActivity
import com.personalos.app.ui.theme.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object PersonalOsNotificationManager {

    const val ACTION_MARK_DONE = "com.personalos.app.ACTION_REMINDER_MARK_DONE"
    const val ACTION_SNOOZE_15M = "com.personalos.app.ACTION_REMINDER_SNOOZE_15M"
    const val ACTION_SNOOZE_1H = "com.personalos.app.ACTION_REMINDER_SNOOZE_1H"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(AndroidReminderScheduler.CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                AndroidReminderScheduler.CHANNEL_ID,
                "Personal OS Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Offline reminders, due tasks, and study alerts"
                enableVibration(true)
                enableLights(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        reminderId: String,
        notificationId: Int,
        title: String,
        body: String,
        language: AppLanguage
    ) {
        ensureChannel(context)
        if (!canPostNotifications(context)) return

        val isAr = language == AppLanguage.ARABIC
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AndroidReminderScheduler.EXTRA_REMINDER_ID, reminderId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val donePendingIntent = buildActionPendingIntent(
            context = context,
            action = ACTION_MARK_DONE,
            requestCode = notificationId * 10 + 1,
            reminderId = reminderId,
            notificationId = notificationId
        )
        val snooze15PendingIntent = buildActionPendingIntent(
            context = context,
            action = ACTION_SNOOZE_15M,
            requestCode = notificationId * 10 + 2,
            reminderId = reminderId,
            notificationId = notificationId
        )
        val snooze1hPendingIntent = buildActionPendingIntent(
            context = context,
            action = ACTION_SNOOZE_1H,
            requestCode = notificationId * 10 + 3,
            reminderId = reminderId,
            notificationId = notificationId
        )

        val displayBody = body.ifBlank {
            if (isAr) "حان موعد هذا التنبيه" else "Scheduled Personal OS reminder"
        }

        val notification = NotificationCompat.Builder(context, AndroidReminderScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title.ifBlank { if (isAr) "تنبيه" else "Reminder" })
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                if (isAr) "تم" else "Mark Done",
                donePendingIntent
            )
            .addAction(
                0,
                if (isAr) "غفوة 15د" else "Snooze 15m",
                snooze15PendingIntent
            )
            .addAction(
                0,
                if (isAr) "غفوة 1س" else "Snooze 1h",
                snooze1hPendingIntent
            )
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    private fun buildActionPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        reminderId: String,
        notificationId: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(AndroidReminderScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AndroidReminderScheduler.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val database = AppDatabase.getInstance(appContext)
                val scheduler = AndroidReminderScheduler(appContext)
                val language = runCatching {
                    SecurePreferencesStore(appContext).settingsFlow.first().language
                }.getOrDefault(AppLanguage.ENGLISH)

                when (action) {
                    AndroidReminderScheduler.ACTION_TRIGGER_REMINDER -> {
                        handleTriggeredReminder(appContext, database, scheduler, intent, language)
                    }

                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                        rescheduleAllActiveReminders(appContext, database, scheduler, language)
                    }

                    PersonalOsNotificationManager.ACTION_MARK_DONE -> {
                        handleMarkDone(appContext, database, scheduler, intent)
                    }

                    PersonalOsNotificationManager.ACTION_SNOOZE_15M -> {
                        handleSnooze(
                            context = appContext,
                            database = database,
                            scheduler = scheduler,
                            intent = intent,
                            snoozeMillis = TimeUnit.MINUTES.toMillis(15)
                        )
                    }

                    PersonalOsNotificationManager.ACTION_SNOOZE_1H -> {
                        handleSnooze(
                            context = appContext,
                            database = database,
                            scheduler = scheduler,
                            intent = intent,
                            snoozeMillis = TimeUnit.HOURS.toMillis(1)
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleTriggeredReminder(
        context: Context,
        database: AppDatabase,
        scheduler: AndroidReminderScheduler,
        intent: Intent,
        language: AppLanguage
    ) {
        val reminderId = intent.getStringExtra(AndroidReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val fallbackNotificationId = intent.getIntExtra(
            AndroidReminderScheduler.EXTRA_NOTIFICATION_ID,
            reminderId.hashCode()
        )
        val fallbackTitle = intent.getStringExtra(AndroidReminderScheduler.EXTRA_TITLE).orEmpty()
        val fallbackBody = intent.getStringExtra(AndroidReminderScheduler.EXTRA_BODY).orEmpty()

        val reminder = database.reminderDao().getAllOnce().firstOrNull { it.id == reminderId }
        val now = System.currentTimeMillis()

        if (reminder != null) {
            if (reminder.isCompleted || !reminder.isEnabled) return

            PersonalOsNotificationManager.showReminderNotification(
                context = context,
                reminderId = reminder.id,
                notificationId = reminder.notificationId,
                title = reminder.title,
                body = reminder.body,
                language = language
            )

            val nextTrigger = computeNextTrigger(reminder.triggerAtEpochMillis, reminder.repeatRule, now)
            if (nextTrigger != null) {
                val updated = reminder.copy(
                    triggerAtEpochMillis = nextTrigger,
                    lastTriggeredAtEpochMillis = now
                )
                database.reminderDao().upsert(updated)
                scheduler.scheduleReminder(
                    reminderId = updated.id,
                    notificationId = updated.notificationId,
                    title = updated.title,
                    body = updated.body,
                    triggerAtEpochMillis = nextTrigger
                )
            } else {
                database.reminderDao().upsert(reminder.copy(lastTriggeredAtEpochMillis = now))
            }
        } else {
            PersonalOsNotificationManager.showReminderNotification(
                context = context,
                reminderId = reminderId,
                notificationId = fallbackNotificationId,
                title = fallbackTitle,
                body = fallbackBody,
                language = language
            )
        }
    }

    private suspend fun rescheduleAllActiveReminders(
        context: Context,
        database: AppDatabase,
        scheduler: AndroidReminderScheduler,
        language: AppLanguage
    ) {
        PersonalOsNotificationManager.ensureChannel(context)
        val now = System.currentTimeMillis()
        val active = database.reminderDao().getActiveScheduledOnce()

        active.forEach { reminder ->
            if (reminder.triggerAtEpochMillis > now) {
                scheduler.scheduleReminder(
                    reminderId = reminder.id,
                    notificationId = reminder.notificationId,
                    title = reminder.title,
                    body = reminder.body,
                    triggerAtEpochMillis = reminder.triggerAtEpochMillis
                )
            } else {
                val notYetNotified = reminder.lastTriggeredAtEpochMillis == null ||
                    reminder.lastTriggeredAtEpochMillis < reminder.triggerAtEpochMillis
                if (notYetNotified) {
                    PersonalOsNotificationManager.showReminderNotification(
                        context = context,
                        reminderId = reminder.id,
                        notificationId = reminder.notificationId,
                        title = reminder.title,
                        body = reminder.body,
                        language = language
                    )
                }

                val nextTrigger = computeNextTrigger(reminder.triggerAtEpochMillis, reminder.repeatRule, now)
                if (nextTrigger != null) {
                    database.reminderDao().upsert(
                        reminder.copy(
                            triggerAtEpochMillis = nextTrigger,
                            lastTriggeredAtEpochMillis = now
                        )
                    )
                    scheduler.scheduleReminder(
                        reminderId = reminder.id,
                        notificationId = reminder.notificationId,
                        title = reminder.title,
                        body = reminder.body,
                        triggerAtEpochMillis = nextTrigger
                    )
                } else if (notYetNotified) {
                    database.reminderDao().upsert(reminder.copy(lastTriggeredAtEpochMillis = now))
                }
            }
        }
    }

    private suspend fun handleMarkDone(
        context: Context,
        database: AppDatabase,
        scheduler: AndroidReminderScheduler,
        intent: Intent
    ) {
        val reminderId = intent.getStringExtra(AndroidReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val notificationId = intent.getIntExtra(
            AndroidReminderScheduler.EXTRA_NOTIFICATION_ID,
            reminderId.hashCode()
        )
        PersonalOsNotificationManager.cancelNotification(context, notificationId)
        scheduler.cancelReminder(reminderId, notificationId)
        database.reminderDao().updateStatus(
            id = reminderId,
            completed = true,
            enabled = false
        )
    }

    private suspend fun handleSnooze(
        context: Context,
        database: AppDatabase,
        scheduler: AndroidReminderScheduler,
        intent: Intent,
        snoozeMillis: Long
    ) {
        val reminderId = intent.getStringExtra(AndroidReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val notificationId = intent.getIntExtra(
            AndroidReminderScheduler.EXTRA_NOTIFICATION_ID,
            reminderId.hashCode()
        )
        PersonalOsNotificationManager.cancelNotification(context, notificationId)

        val reminder = database.reminderDao().getAllOnce().firstOrNull { it.id == reminderId } ?: return
        val nextTrigger = System.currentTimeMillis() + snoozeMillis
        val updated = reminder.copy(
            triggerAtEpochMillis = nextTrigger,
            isCompleted = false,
            isEnabled = true
        )
        database.reminderDao().upsert(updated)
        scheduler.scheduleReminder(
            reminderId = updated.id,
            notificationId = updated.notificationId,
            title = updated.title,
            body = updated.body,
            triggerAtEpochMillis = nextTrigger
        )
    }

    private fun computeNextTrigger(
        currentTriggerMillis: Long,
        repeatRule: RepeatRule,
        nowMillis: Long
    ): Long? {
        if (repeatRule == RepeatRule.NONE) return null
        val zone = ZoneId.systemDefault()
        var next = Instant.ofEpochMilli(currentTriggerMillis).atZone(zone)
        val nowInstant = Instant.ofEpochMilli(nowMillis)

        while (!next.toInstant().isAfter(nowInstant)) {
            next = when (repeatRule) {
                RepeatRule.DAILY -> next.plusDays(1)
                RepeatRule.WEEKLY -> next.plusWeeks(1)
                RepeatRule.MONTHLY -> next.plusMonths(1)
                RepeatRule.NONE -> return null
            }
        }
        return next.toInstant().toEpochMilli()
    }
}