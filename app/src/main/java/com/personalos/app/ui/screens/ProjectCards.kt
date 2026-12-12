package com.personalos.app.ui.screens

import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.local.ProjectEntity
import com.personalos.app.data.local.ProjectStatus
import com.personalos.app.data.local.ResourceEntity
import com.personalos.app.data.local.ResourceKind
import com.personalos.app.data.local.ScheduleEventEntity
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
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import com.personalos.app.ui.components.AppProgressBar
import com.personalos.app.ui.components.CategoryField
import com.personalos.app.ui.components.categoryOf
import com.personalos.app.ui.components.CardOverflowMenu
import com.personalos.app.ui.navigation.Destination


@Composable
internal fun ProjectsOverviewCard(
    projects: List<ProjectEntity>,
    allTasks: List<TaskEntity>,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
    val activeCount = projects.count { it.status == ProjectStatus.ACTIVE }
    val avgProgress = remember(projects, allTasks) {
        if (projects.isEmpty()) 0 else {
            val total = projects.sumOf { proj ->
                val linked = allTasks.filter { it.projectId == proj.id }
                computeProjectProgress(proj.description, linked, proj.progressPercent)
            }
            (total.toFloat() / projects.size.toFloat()).roundToInt()
        }
    }

    AccentGradientCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isAr) "متوسط تقدم المشاريع" else "Portfolio Progress",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = BidiUtils.isolateLtr("$avgProgress%"),
                    style = TabularTextStyles.heroMetric,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Surface(shape = PillShape, color = semantic.infoContainer) {
                Text(
                    text = if (isAr) {
                        "نشط: ${BidiUtils.isolateLtr("$activeCount")}"
                    } else {
                        "$activeCount Active"
                    },
                    style = TabularTextStyles.compactNumeric,
                    color = semantic.onInfoContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        AppProgressBar(
                progress = (avgProgress / 100f).coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProjectDetailCard(
    project: ProjectEntity,
    linkedTasks: List<TaskEntity>,
    isAr: Boolean,
    onToggleMilestoneLine: (Int) -> Unit,
    onBumpProgress: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val computedPercent = remember(project.description, linkedTasks, project.progressPercent) {
        computeProjectProgress(project.description, linkedTasks, project.progressPercent)
    }
    val milestoneLines = remember(project.description) {
        project.description.lines().mapIndexedNotNull { idx, raw ->
            val trimmed = raw.trimStart()
            when {
                trimmed.startsWith("[ ] ") -> Triple(idx, false, trimmed.removePrefix("[ ] "))
                trimmed.startsWith("[x] ") -> Triple(idx, true, trimmed.removePrefix("[x] "))
                trimmed.startsWith("- [ ] ") -> Triple(idx, false, trimmed.removePrefix("- [ ] "))
                trimmed.startsWith("- [x] ") -> Triple(idx, true, trimmed.removePrefix("- [x] "))
                else -> null
            }
        }
    }
    val plainNotes = remember(project.description) {
        project.description.lines().filter { raw ->
            val t = raw.trimStart()
            !(t.startsWith("[ ] ") || t.startsWith("[x] ") || t.startsWith("- [ ] ") || t.startsWith("- [x] "))
        }.joinToString("\n").trim()
    }

    val (statusLabel, badgeBg, badgeFg) = when (project.status) {
        ProjectStatus.ACTIVE -> Triple(if (isAr) "نشط" else "Active", semantic.successContainer, semantic.onSuccessContainer)
        ProjectStatus.ON_HOLD -> Triple(if (isAr) "معلّق" else "On Hold", semantic.warningContainer, semantic.onWarningContainer)
        ProjectStatus.COMPLETED -> Triple(if (isAr) "مكتمل" else "Completed", semantic.infoContainer, semantic.onInfoContainer)
        ProjectStatus.ARCHIVED -> Triple(if (isAr) "مؤرشف" else "Archived", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Card(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                CardOverflowMenu(isAr = isAr, onEdit = onEdit, onDelete = onDelete, notify = com.personalos.app.ui.components.NotifySource("PROJECT", project.id, project.title, null))
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(shape = PillShape, color = badgeBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                project.deadlineEpochMillis?.let { due ->
                    val isLate = project.status != ProjectStatus.COMPLETED && due < System.currentTimeMillis()
                    Surface(
                        shape = PillShape,
                        color = if (isLate) semantic.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = BidiUtils.formatFriendlyDate(due, isAr),
                            style = TabularTextStyles.compactNumeric,
                            color = if (isLate) semantic.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (linkedTasks.isNotEmpty()) {
                    val doneTasks = linkedTasks.count { it.isCompleted }
                    Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = if (isAr) {
                                "المهام ${BidiUtils.isolateLtr("$doneTasks/${linkedTasks.size}")}"
                            } else {
                                "Tasks ${doneTasks}/${linkedTasks.size}"
                            },
                            style = TabularTextStyles.compactNumeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (plainNotes.isNotBlank()) {
                Text(
                    text = plainNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppProgressBar(
                progress = (computedPercent / 100f).coerceIn(0f, 1f),
                    modifier = Modifier.weight(1f),
                    color = if (computedPercent == 100) semantic.success else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = BidiUtils.isolateLtr("$computedPercent%"),
                    style = TabularTextStyles.inlineNumeric,
                    color = if (computedPercent == 100) semantic.success else MaterialTheme.colorScheme.primary
                )
            }

            if (milestoneLines.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    milestoneLines.forEach { (lineIdx, checked, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleMilestoneLine(lineIdx) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (checked) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else if (linkedTasks.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onBumpProgress(-10) },
                        enabled = project.progressPercent > 0,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(BidiUtils.isolateLtr("-10%"))
                    }
                    FilledTonalButton(
                        onClick = { onBumpProgress(10) },
                        enabled = project.progressPercent < 100,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(BidiUtils.isolateLtr("+10%"))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleBlockCard(
    event: ScheduleEventEntity,
    isCompleted: Boolean,
    isAr: Boolean,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val durationMinutes = ((event.endAtEpochMillis - event.startAtEpochMillis) / 60_000L)
        .coerceAtLeast(15L)
        .toInt()
    val timeRange = BidiUtils.isolateLtr(
        "${BidiUtils.formatFriendlyTime(event.startAtEpochMillis, isAr)} - ${BidiUtils.formatFriendlyTime(event.endAtEpochMillis, isAr)}"
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) semantic.success.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleComplete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isAr) "إنجاز" else "Toggle complete",
                    tint = if (isCompleted) semantic.success else MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = PillShape, color = semantic.infoContainer) {
                        Text(
                            text = timeRange,
                            style = TabularTextStyles.compactNumeric,
                            color = semantic.onInfoContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = BidiUtils.isolateLtr("${durationMinutes}m"),
                            style = TabularTextStyles.compactNumeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (event.categoryTag.isNotBlank()) {
                        Text(
                            text = BidiUtils.formatTag(event.categoryTag),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (event.location.isNotBlank()) {
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            CardOverflowMenu(isAr = isAr, onDelete = onDelete, notify = com.personalos.app.ui.components.NotifySource("EVENT", event.id, event.title, event.startAtEpochMillis))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResourceReferenceCard(
    resource: ResourceEntity,
    isAr: Boolean,
    onToggleFavorite: () -> Unit,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val kindLabel = when (resource.kind) {
        ResourceKind.COURSE -> if (isAr) "دورة" else "Course"
        ResourceKind.BOOK -> if (isAr) "كتاب" else "Book"
        ResourceKind.ARTICLE -> if (isAr) "مقال" else "Article"
        ResourceKind.LINK -> if (isAr) "رابط" else "Link"
        ResourceKind.VIDEO -> if (isAr) "فيديو" else "Video"
    }

    Card(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = resource.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (resource.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isAr) "مفضلة" else "Favorite",
                            tint = if (resource.isFavorite) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    CardOverflowMenu(isAr = isAr, onDelete = onDelete, notify = com.personalos.app.ui.components.NotifySource("RESOURCE", resource.id, resource.title, null))
                }
            }

            if (resource.urlOrPath.isNotBlank()) {
                Text(
                    text = BidiUtils.isolateLtr(resource.urlOrPath),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (resource.progressPercent > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppProgressBar(
                progress = (resource.progressPercent / 100f).coerceIn(0f, 1f),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = BidiUtils.isolateLtr("${resource.progressPercent}%"),
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(shape = PillShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                categoryOf(resource.tagsCsv).takeIf { it.isNotEmpty() }?.let { cat ->
                    Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isAr) "نسخ" else "Copy")
                }

                FilledTonalButton(
                    onClick = onOpen,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (resource.urlOrPath.trim().startsWith("http", ignoreCase = true)) {
                            if (isAr) "فتح" else "Open"
                        } else {
                            if (isAr) "معاينة" else "Inspect"
                        }
                    )
                }
            }
        }
    }
}
