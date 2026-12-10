package com.personalos.app.core.scheduler

/**
 * Contract for native exact alarms & offline locked-screen notifications.
 * AlarmManager implementation binds directly to ReminderEntity.id & triggerAtEpochMillis.
 */
interface ReminderScheduler {
    fun scheduleReminder(
        reminderId: String,
        notificationId: Int,
        title: String,
        body: String,
        triggerAtEpochMillis: Long
    )

    fun cancelReminder(reminderId: String, notificationId: Int)
}