package com.personalos.app.core.scheduler

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.personalos.app.R
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.ui.MainActivity
import com.personalos.app.ui.theme.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Morning digest notification. Uses an inexact (Doze-friendly) alarm that re-arms itself every day,
 * so it needs no exact-alarm permission and survives reboots (see DailyDigestReceiver).
 */
object DailyDigestScheduler {
    const val ACTION_DIGEST = "com.personalos.app.ACTION_DAILY_DIGEST"
    const val CHANNEL_ID = "personal_os_daily_digest"
    private const val REQUEST_CODE = 7001
    private const val NOTIFICATION_ID = 7001

    fun apply(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = pendingIntent(context)
        alarmManager.cancel(pendingIntent)
        if (!enabled) return
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextTriggerMillis(hour, minute),
            pendingIntent
        )
    }

    fun nextTriggerMillis(hour: Int, minute: Int): Long {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        var target = LocalDateTime.of(now.toLocalDate(), LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(now.plusMinutes(1))) target = target.plusDays(1)
        return target.atZone(zone).toInstant().toEpochMilli()
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyDigestReceiver::class.java).setAction(ACTION_DIGEST)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel(context: Context, isAr: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    if (isAr) "الملخص اليومي" else "Daily digest",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = if (isAr) "ملخص الصباح لمهامك وتنبيهاتك وعاداتك" else "Morning summary of tasks, alerts and habits"
                }
            )
        }
    }

    internal suspend fun postDigest(context: Context, language: AppLanguage) {
        if (!PersonalOsNotificationManager.canPostNotifications(context)) return
        val isAr = language == AppLanguage.ARABIC
        val database = AppDatabase.getInstance(context)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = dayStart + 24L * 60L * 60L * 1000L - 1L

        val openTasks = database.taskDao().getAllOnce().filter { !it.isCompleted }
        val overdue = openTasks.count { (it.dueAtEpochMillis ?: Long.MAX_VALUE) < dayStart }
        val dueToday = openTasks.count { (it.dueAtEpochMillis ?: -1L) in dayStart..dayEnd }
        val reminders = database.reminderDao().getAllOnce()
            .count { it.isEnabled && !it.isCompleted && it.triggerAtEpochMillis in dayStart..dayEnd }
        val habits = database.habitDao().getAllHabitsOnce().filter { !it.isArchived }
        val doneToday = database.habitDao().getAllLogsOnce()
            .filter { it.epochDay == today.toEpochDay() }
            .map { it.habitId }
            .toSet()
        val habitsLeft = habits.count { it.id !in doneToday }

        val body = if (isAr) {
            "$dueToday مهام اليوم • $overdue متأخرة • $reminders تنبيهات • $habitsLeft عادات متبقية"
        } else {
            "$dueToday tasks today • $overdue overdue • $reminders alerts • $habitsLeft habits left"
        }
        val title = if (isAr) "صباح الخير ☀️ ملخص يومك" else "Good morning ☀️ Your day at a glance"

        ensureChannel(context, isAr)
        val openApp = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_personal_os)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}

class DailyDigestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = SecurePreferencesStore(appContext).readSettingsOnce()
                if (!settings.dailyDigestEnabled) return@launch
                // Always re-arm for tomorrow first (covers boot, app update and the daily fire itself).
                DailyDigestScheduler.apply(
                    appContext,
                    enabled = true,
                    hour = settings.dailyDigestHour,
                    minute = settings.dailyDigestMinute
                )
                if (action == DailyDigestScheduler.ACTION_DIGEST) {
                    DailyDigestScheduler.postDigest(appContext, settings.language)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
