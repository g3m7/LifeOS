package com.personalos.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personalos.app.ui.navigation.Destination
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** An item from any section that can be sent to the Notification Center. */
data class NotifySource(
    val type: String,      // TASK, PROJECT, EVENT, GOAL, HABIT, NOTE, BILL, DEBT, RESOURCE
    val id: String,
    val title: String,
    val dueAt: Long? = null
)

/** Escalation chains: offsets (before the due time) at which a reminder fires. */
enum class EscalationPlan(val offsetsMillis: List<Long>) {
    ON_TIME(listOf(0L)),
    GENTLE(listOf(TimeUnit.DAYS.toMillis(1), 0L)),
    STRONG(listOf(TimeUnit.DAYS.toMillis(3), TimeUnit.DAYS.toMillis(1), TimeUnit.HOURS.toMillis(1), 0L))
}

object NotificationRules {
    private const val MIN_LEAD_MS = 60_000L

    /** Trigger times for [plan] around [due]; past ones are dropped. */
    fun triggers(due: Long, plan: EscalationPlan, now: Long): List<Long> =
        plan.offsetsMillis.map { due - it }.filter { it > now + MIN_LEAD_MS }.distinct().sorted()

    fun sourceLabel(type: String?, isAr: Boolean): String = when (type) {
        "TASK" -> if (isAr) "مهمة" else "Task"
        "PROJECT" -> if (isAr) "مشروع" else "Project"
        "EVENT" -> if (isAr) "موعد" else "Event"
        "GOAL" -> if (isAr) "هدف" else "Goal"
        "HABIT" -> if (isAr) "عادة" else "Habit"
        "NOTE" -> if (isAr) "ملاحظة" else "Note"
        "BILL" -> if (isAr) "فاتورة" else "Bill"
        "DEBT" -> if (isAr) "دين" else "Debt"
        "RESOURCE" -> if (isAr) "مصدر" else "Resource"
        else -> ""
    }

    fun destinationFor(type: String?): Destination? = when (type) {
        "TASK" -> Destination.TASKS
        "PROJECT" -> Destination.PROJECTS
        "EVENT" -> Destination.SCHEDULE
        "GOAL" -> Destination.GOALS
        "HABIT" -> Destination.HABITS
        "NOTE" -> Destination.NOTES
        "BILL", "DEBT" -> Destination.WALLET
        "RESOURCE" -> Destination.RESOURCES
        else -> null
    }

    /** Smart snooze targets based on the time of day: (Arabic label, English label, time). */
    fun smartTimes(now: Long): List<Triple<String, String, Long>> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun at(day: LocalDate, hour: Int) = day.atTime(LocalTime.of(hour, 0)).atZone(zone).toInstant().toEpochMilli()
        val out = mutableListOf<Triple<String, String, Long>>()
        out += Triple("بعد ساعة", "In 1 hour", now + TimeUnit.HOURS.toMillis(1))
        if (now < at(today, 17)) out += Triple("بعد الظهر 5 م", "This evening 5 PM", at(today, 17))
        if (now < at(today, 20)) out += Triple("الليلة 8 م", "Tonight 8 PM", at(today, 20))
        out += Triple("بكرة 9 ص", "Tomorrow 9 AM", at(today.plusDays(1), 9))
        out += Triple("بعد أسبوع", "Next week", at(today.plusDays(7), 9))
        return out
    }
}

/** Opens the "send to notification center" sheet for a source item. */
val LocalSendToNotifications = staticCompositionLocalOf<(NotifySource) -> Unit> { {} }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SendToNotificationSheet(
    source: NotifySource,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<Long>) -> Unit
) {
    val now = System.currentTimeMillis()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isAr) "إرسال لمركز الإشعارات" else "Send to Notification Center",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "${NotificationRules.sourceLabel(source.type, isAr)}: ${source.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

            Text(if (isAr) "تنبيه مرة واحدة" else "One-time reminder", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NotificationRules.smartTimes(now).forEach { (ar, en, time) ->
                    AssistChip(onClick = { onConfirm(listOf(time)); onDismiss() }, label = { Text(if (isAr) ar else en) })
                }
            }

            val due = source.dueAt
            if (due != null && due > now + 60_000L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isAr) "حسب الموعد (تصاعدي)" else "Based on the due date (escalating)",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EscalationPlan.entries.forEach { plan ->
                        val times = NotificationRules.triggers(due, plan, now)
                        if (times.isNotEmpty()) {
                            val label = when (plan) {
                                EscalationPlan.ON_TIME -> if (isAr) "عند الموعد" else "At due time"
                                EscalationPlan.GENTLE -> if (isAr) "لطيف: قبلها بيوم + عند الموعد" else "Gentle: 1 day before + on time"
                                EscalationPlan.STRONG -> if (isAr) "قوي: 3 أيام + يوم + ساعة + عند الموعد" else "Strong: 3d + 1d + 1h + on time"
                            }
                            AssistChip(onClick = { onConfirm(times); onDismiss() }, label = { Text(label) })
                        }
                    }
                }
            }
        }
    }
}
