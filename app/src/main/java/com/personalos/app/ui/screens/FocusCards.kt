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
internal fun FocusTimerCard(
    mode: FocusTimerMode,
    presetMinutes: Int,
    countdownRemainingSeconds: Int,
    stopwatchElapsedSeconds: Int,
    running: Boolean,
    label: String,
    openTasks: List<TaskEntity>,
    selectedTaskId: String?,
    todayFocusMinutes: Int,
    isAr: Boolean,
    onModeChange: (FocusTimerMode) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onLabelChange: (String) -> Unit,
    onSelectTask: (TaskEntity) -> Unit,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onCompleteAndSave: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val displaySeconds = if (mode == FocusTimerMode.COUNTDOWN) {
        countdownRemainingSeconds
    } else {
        stopwatchElapsedSeconds
    }
    val countdownRatio = if (mode == FocusTimerMode.COUNTDOWN && presetMinutes > 0) {
        (countdownRemainingSeconds.toFloat() / (presetMinutes * 60f)).coerceIn(0f, 1f)
    } else {
        1f
    }

    AccentGradientCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isAr) "إجمالي اليوم" else "Today Focused",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(shape = PillShape, color = semantic.infoContainer) {
                Text(
                    text = BidiUtils.isolateLtr("${todayFocusMinutes}m"),
                    style = TabularTextStyles.compactNumeric,
                    color = semantic.onInfoContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FilterChipRow(
            items = FocusTimerMode.entries,
            selected = mode,
            labelFor = { m ->
                when (m) {
                    FocusTimerMode.COUNTDOWN -> if (isAr) "عد تنازلي" else "Countdown"
                    FocusTimerMode.STOPWATCH -> if (isAr) "ساعة إيقاف" else "Stopwatch"
                }
            },
            onSelect = onModeChange
        )

        if (mode == FocusTimerMode.COUNTDOWN) {
            Spacer(modifier = Modifier.height(8.dp))
            FilterChipRow(
                items = listOf(15, 25, 45, 60),
                selected = presetMinutes,
                labelFor = { mins -> BidiUtils.isolateLtr("${mins}m") },
                onSelect = onSelectPreset
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val ringTrack = MaterialTheme.colorScheme.surfaceVariant
        val ringColor = semantic.info
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                    val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(
                        color = ringTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * countdownRatio,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = stroke,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    )
                }
                Text(
                    text = BidiUtils.formatTimer(displaySeconds),
                    style = TabularTextStyles.heroMetric.copy(fontSize = 48.sp, lineHeight = 56.sp),
                    color = semantic.info,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = label,
            onValueChange = onLabelChange,
            label = { Text(if (isAr) "المهمة أو التصنيف" else "Task or focus category") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (openTasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isAr) "ربط بمهمة مفتوحة" else "Link Open Task",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            FilterChipRow(
                items = openTasks.take(5),
                selected = openTasks.firstOrNull { it.id == selectedTaskId },
                labelFor = { it?.title ?: "" },
                onSelect = { task -> if (task != null) onSelectTask(task) }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onToggleRun,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        running && isAr -> "إيقاف"
                        running -> "Pause"
                        isAr -> "ابدأ"
                        else -> "Start"
                    }
                )
            }

            OutlinedButton(
                onClick = onReset,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = if (isAr) "إعادة" else "Reset",
                    modifier = Modifier.size(18.dp)
                )
            }

            FilledTonalButton(
                onClick = onCompleteAndSave,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isAr) "حفظ" else "Complete")
            }
        }
    }
}

@Composable
internal fun FocusSessionHistoryCard(
    session: FocusSessionEntity,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${BidiUtils.formatFriendlyDateTime(session.startedAtEpochMillis, isAr)}",
                    style = TabularTextStyles.compactNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(shape = PillShape, color = semantic.infoContainer) {
                Text(
                    text = if (isAr) {
                        "${BidiUtils.isolateLtr("${session.actualMinutes}")} د"
                    } else {
                        BidiUtils.isolateLtr("${session.actualMinutes}m")
                    },
                    style = TabularTextStyles.inlineNumeric,
                    color = semantic.onInfoContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
