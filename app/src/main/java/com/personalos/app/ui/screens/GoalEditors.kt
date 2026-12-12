package com.personalos.app.ui.screens

import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.local.FocusSessionEntity
import com.personalos.app.data.local.GoalEntity
import com.personalos.app.data.local.HabitEntity
import com.personalos.app.data.local.TaskEntity
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.components.AccentGradientCard
import com.personalos.app.ui.components.EmptyStateCard
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.FormModalSheet
import com.personalos.app.ui.components.ScreenTopHeader
import com.personalos.app.ui.components.rememberScreenListPadding
import com.personalos.app.ui.navigation.LocalBottomContentPadding
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.PillShape
import com.personalos.app.ui.theme.TabularTextStyles
import com.personalos.app.ui.theme.semanticColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import com.personalos.app.ui.components.AppProgressBar
import com.personalos.app.ui.components.CardOverflowMenu
import com.personalos.app.ui.components.ConfirmDeleteDialog
import androidx.compose.material.icons.rounded.Archive
import com.personalos.app.ui.FocusTimerMode
import com.personalos.app.ui.navigation.Destination


@Composable
internal fun GoalEditorBottomSheet(
    existing: GoalEntity?,
    existingMilestones: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Int?, String) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var unit by remember(existing) { mutableStateOf(existing?.metricUnit ?: "%") }
    var currentText by remember(existing) {
        mutableStateOf(existing?.let { formatCleanNumber(it.currentValue) } ?: "0")
    }
    var targetText by remember(existing) {
        mutableStateOf(existing?.let { formatCleanNumber(it.targetValue) } ?: "100")
    }
    var dueDays by remember(existing) { mutableStateOf<Int?>(30) }
    var milestonesText by remember(existing, existingMilestones) {
        mutableStateOf(existingMilestones.ifBlank { "[ ] " })
    }

    val parsedCurrent = parseDoubleSafe(currentText)
    val parsedTarget = parseDoubleSafe(targetText)?.takeIf { it > 0.0 }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "هدف جديد" else "New Goal"
        } else {
            if (isAr) "تعديل الهدف" else "Edit Goal"
        },
        saveLabel = if (isAr) "حفظ الهدف" else "Save Goal",
        saveEnabled = title.isNotBlank() && parsedCurrent != null && parsedTarget != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(
                title.trim(),
                unit.trim().ifEmpty { "%" },
                (parsedCurrent ?: 0.0).coerceAtLeast(0.0),
                parsedTarget ?: 100.0,
                dueDays,
                milestonesText
            )
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "عنوان الهدف" else "Goal title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = currentText,
                onValueChange = { currentText = it },
                label = { Text(if (isAr) "الحالي" else "Current") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it },
                label = { Text(if (isAr) "المستهدف" else "Target") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = unit,
                onValueChange = { unit = it },
                label = { Text(if (isAr) "الوحدة" else "Unit") },
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }
        Text(
            text = if (isAr) "الإطار الزمني" else "Target Horizon",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf<Int?>(null, 30, 90, 180),
            selected = dueDays,
            labelFor = { d ->
                when (d) {
                    null -> if (isAr) "مفتوح" else "Open"
                    30 -> if (isAr) "30 يوماً" else "30 Days"
                    90 -> if (isAr) "90 يوماً" else "90 Days"
                    else -> if (isAr) "6 أشهر" else "6 Months"
                }
            },
            onSelect = { dueDays = it }
        )
        OutlinedTextField(
            value = milestonesText,
            onValueChange = { milestonesText = it },
            label = { Text(if (isAr) "مراحل / ملاحظات ([ ] مرحلة)" else "Milestones / notes ([ ] step)") },
            shape = MaterialTheme.shapes.small,
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun HabitEditorBottomSheet(
    existing: HabitEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var targetPerWeek by remember(existing) { mutableIntStateOf(existing?.targetPerWeek ?: 7) }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "عادة جديدة" else "New Habit"
        } else {
            if (isAr) "تعديل العادة" else "Edit Habit"
        },
        saveLabel = if (isAr) "حفظ العادة" else "Save Habit",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = { onSave(title.trim(), targetPerWeek) }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "اسم العادة" else "Habit title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "الهدف الأسبوعي (أيام في الأسبوع)" else "Weekly Frequency Target",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(3, 4, 5, 6, 7),
            selected = targetPerWeek,
            labelFor = { days ->
                if (isAr) {
                    "${BidiUtils.isolateLtr("$days")}/أسبوع"
                } else {
                    "$days / week"
                }
            },
            onSelect = { targetPerWeek = it }
        )
    }
}

internal fun formatCleanNumber(value: Double): String {
    val formatter = DecimalFormat("0.##", DecimalFormatSymbols(Locale.US))
    return formatter.format(value)
}

internal fun parseDoubleSafe(raw: String): Double? {
    val normalized = raw
        .trim()
        .replace('٫', '.')
        .replace('٬', ',')
        .replace(",", "")
        .map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            }
        }
        .joinToString("")
    return normalized.toDoubleOrNull()
}
