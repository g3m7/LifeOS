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
internal fun ProjectEditorBottomSheet(
    existing: ProjectEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, ProjectStatus, Int, Long?) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "[ ] ") }
    var status by remember(existing) { mutableStateOf(existing?.status ?: ProjectStatus.ACTIVE) }
    var progress by remember(existing) { mutableIntStateOf(existing?.progressPercent ?: 0) }
    var deadlineDays by remember(existing) {
        mutableStateOf(if (existing?.deadlineEpochMillis != null) 14 else null)
    }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "مشروع جديد" else "New Project"
        } else {
            if (isAr) "تعديل المشروع" else "Edit Project"
        },
        saveLabel = if (isAr) "حفظ المشروع" else "Save Project",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = {
            val resolvedDeadline = when (deadlineDays) {
                null -> null
                -1 -> existing?.deadlineEpochMillis
                else -> System.currentTimeMillis() + TimeUnit.DAYS.toMillis(deadlineDays!!.toLong())
            }
            onSave(title.trim(), description.trim(), status, progress, resolvedDeadline)
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "اسم المشروع" else "Project title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(if (isAr) "الوصف والمراحل ([ ] خطوة)" else "Description & milestones ([ ] step)") },
            shape = MaterialTheme.shapes.small,
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "الحالة" else "Status",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = ProjectStatus.entries,
            selected = status,
            labelFor = { s ->
                when (s) {
                    ProjectStatus.ACTIVE -> if (isAr) "نشط" else "Active"
                    ProjectStatus.ON_HOLD -> if (isAr) "معلّق" else "On Hold"
                    ProjectStatus.COMPLETED -> if (isAr) "مكتمل" else "Completed"
                    ProjectStatus.ARCHIVED -> if (isAr) "مؤرشف" else "Archived"
                }
            },
            onSelect = { status = it }
        )
        Text(
            text = if (isAr) "الموعد النهائي" else "Deadline",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf<Int?>(null, 7, 14, 30),
            selected = deadlineDays,
            labelFor = { d ->
                when (d) {
                    null -> if (isAr) "بدون" else "None"
                    7 -> if (isAr) "7 أيام" else "7 Days"
                    14 -> if (isAr) "14 يوماً" else "14 Days"
                    else -> if (isAr) "30 يوماً" else "30 Days"
                }
            },
            onSelect = { deadlineDays = it }
        )
        Text(
            text = if (isAr) "نسبة التقدم الأساسية" else "Base Progress",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(0, 25, 50, 75, 100),
            selected = (progress / 25) * 25,
            labelFor = { BidiUtils.isolateLtr("$it%") },
            onSelect = { progress = it }
        )
    }
}

@Composable
internal fun ScheduleEditorBottomSheet(
    existing: ScheduleEventEntity?,
    projects: List<ProjectEntity>,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Long) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var location by remember(existing) { mutableStateOf(existing?.location ?: "") }
    var categoryTag by remember(existing) { mutableStateOf(existing?.categoryTag ?: "study") }
    var dayOffset by remember(existing) { mutableIntStateOf(0) }
    var startHour by remember(existing) { mutableIntStateOf(10) }
    var durationMinutes by remember(existing) { mutableIntStateOf(60) }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "كتلة زمنية جديدة" else "New Time Block"
        } else {
            if (isAr) "تعديل الموعد" else "Edit Time Block"
        },
        saveLabel = if (isAr) "حفظ في الجدول" else "Save Time Block",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = {
            val zone = ZoneId.systemDefault()
            val targetDate = LocalDate.now(zone).plusDays(dayOffset.toLong())
            val startMillis = targetDate
                .atTime(startHour, 0)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            val endMillis = startMillis + TimeUnit.MINUTES.toMillis(durationMinutes.toLong())
            onSave(title.trim(), location.trim(), categoryTag.trim(), startMillis, endMillis)
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "العنوان" else "Title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text(if (isAr) "المكان أو الرابط" else "Location or link") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = categoryTag,
            onValueChange = { categoryTag = it },
            label = { Text(if (isAr) "التصنيف / المشروع" else "Category / Project") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (projects.isNotEmpty()) {
            FilterChipRow(
                items = projects.take(4),
                selected = projects.firstOrNull { it.title.equals(categoryTag, ignoreCase = true) },
                labelFor = { it?.title ?: "" },
                onSelect = { proj -> if (proj != null) categoryTag = proj.title }
            )
        }
        Text(
            text = if (isAr) "اليوم" else "Day",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(0, 1, 2, 7),
            selected = dayOffset,
            labelFor = { d ->
                when (d) {
                    0 -> if (isAr) "اليوم" else "Today"
                    1 -> if (isAr) "غداً" else "Tomorrow"
                    2 -> if (isAr) "+2 يوم" else "+2 Days"
                    else -> if (isAr) "+أسبوع" else "+7 Days"
                }
            },
            onSelect = { dayOffset = it }
        )
        Text(
            text = if (isAr) "وقت البداية" else "Start Hour",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(8, 10, 13, 16, 19, 21),
            selected = startHour,
            labelFor = { h -> BidiUtils.isolateLtr(String.format("%02d:00", h)) },
            onSelect = { startHour = it }
        )
        Text(
            text = if (isAr) "المدة" else "Duration",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(30, 60, 90, 120),
            selected = durationMinutes,
            labelFor = { m -> BidiUtils.isolateLtr("${m}m") },
            onSelect = { durationMinutes = it }
        )
    }
}

@Composable
internal fun ResourceEditorBottomSheet(
    existing: ResourceEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    categorySuggestions: List<String>,
    onSave: (String, String, ResourceKind, String, Int, Boolean) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var urlOrPath by remember(existing) { mutableStateOf(existing?.urlOrPath ?: "") }
    var kind by remember(existing) { mutableStateOf(existing?.kind ?: ResourceKind.ARTICLE) }
    var tagsCsv by remember(existing) { mutableStateOf(categoryOf(existing?.tagsCsv ?: "")) }
    var progress by remember(existing) { mutableIntStateOf(existing?.progressPercent ?: 0) }
    var isFavorite by remember(existing) { mutableStateOf(existing?.isFavorite ?: false) }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "مصدر جديد" else "New Resource"
        } else {
            if (isAr) "تعديل المصدر" else "Edit Resource"
        },
        saveLabel = if (isAr) "حفظ المصدر" else "Save Resource",
        saveEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onSave = {
            onSave(title.trim(), urlOrPath.trim(), kind, tagsCsv.trim(), progress, isFavorite)
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "عنوان المصدر" else "Resource title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FilterChipRow(
            items = ResourceKind.entries,
            selected = kind,
            labelFor = { k ->
                when (k) {
                    ResourceKind.COURSE -> if (isAr) "دورة" else "Course"
                    ResourceKind.BOOK -> if (isAr) "كتاب" else "Book"
                    ResourceKind.ARTICLE -> if (isAr) "مقال" else "Article"
                    ResourceKind.LINK -> if (isAr) "رابط" else "Link"
                    ResourceKind.VIDEO -> if (isAr) "فيديو" else "Video"
                }
            },
            onSelect = { kind = it }
        )
        OutlinedTextField(
            value = urlOrPath,
            onValueChange = { urlOrPath = it },
            label = { Text(if (isAr) "الرابط أو تفاصيل المرجع" else "URL, path, or reference detail") },
            shape = MaterialTheme.shapes.small,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        CategoryField(
            value = tagsCsv,
            onValueChange = { tagsCsv = it },
            suggestions = categorySuggestions,
            isAr = isAr
        )
        Text(
            text = if (isAr) "نسبة القراءة / الإنجاز" else "Progress",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(0, 25, 50, 75, 100),
            selected = (progress / 25) * 25,
            labelFor = { BidiUtils.isolateLtr("$it%") },
            onSelect = { progress = it }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isAr) "إضافة إلى المفضلة" else "Mark as favorite",
                style = MaterialTheme.typography.bodyMedium
            )
            Switch(checked = isFavorite, onCheckedChange = { isFavorite = it })
        }
    }
}
