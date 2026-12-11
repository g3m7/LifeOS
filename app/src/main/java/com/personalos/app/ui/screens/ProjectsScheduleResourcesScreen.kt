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
import com.personalos.app.ui.navigation.Destination

enum class WorkspaceHubTab { PROJECTS, SCHEDULE, RESOURCES }

enum class ScheduleDayFilter { ALL, TODAY, UPCOMING, DONE }

@Composable
fun ProjectsScheduleResourcesScreen(
    viewModel: MainViewModel,
    initialTab: WorkspaceHubTab = WorkspaceHubTab.PROJECTS,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val projects by viewModel.projectsFlow.collectAsStateWithLifecycle()
    val scheduleEvents by viewModel.scheduleFlow.collectAsStateWithLifecycle()
    val resources by viewModel.resourcesFlow.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksUiState.collectAsStateWithLifecycle()

    val allTasks = remember(tasksState) { tasksState.groups.flatMap { it.items } }
    val isAr = settings.language == AppLanguage.ARABIC
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)

    val activeTab = initialTab

    // Projects filter & editor state
    var projectStatusFilter by remember { mutableStateOf<ProjectStatus?>(null) }
    var showProjectSheet by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    // Schedule filter, completion & editor state
    var scheduleDayFilter by remember { mutableStateOf(ScheduleDayFilter.ALL) }
    val completedScheduleIds = remember { mutableStateMapOf<String, Boolean>() }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ScheduleEventEntity?>(null) }

    // Resources search, filter & editor state
    var resourceQuery by remember { mutableStateOf("") }
    var resourceKindFilter by remember { mutableStateOf<ResourceKind?>(null) }
    var showResourceSheet by remember { mutableStateOf(false) }
    var editingResource by remember { mutableStateOf<ResourceEntity?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                title = when (activeTab) {
                    WorkspaceHubTab.PROJECTS -> if (isAr) "المشاريع" else "Projects"
                    WorkspaceHubTab.SCHEDULE -> if (isAr) "الجدول" else "Schedule"
                    WorkspaceHubTab.RESOURCES -> if (isAr) "المصادر" else "Resources"
                },
                subtitle = when (activeTab) {
                    WorkspaceHubTab.PROJECTS -> if (isAr) {
                        "الحالة والمراحل ونسبة الإنجاز"
                    } else {
                        "Milestones, progress tracking & deadlines"
                    }
                    WorkspaceHubTab.SCHEDULE -> if (isAr) {
                        "الكتل الزمنية للدراسة والمواعيد"
                    } else {
                        "Time blocks, tags & daily completion"
                    }
                    WorkspaceHubTab.RESOURCES -> if (isAr) {
                        "مكتبة المراجع والروابط القابلة للبحث"
                    } else {
                        "Searchable references, URLs & study library"
                    }
                }
            )

            FilterChipRow(
                items = WorkspaceHubTab.entries,
                selected = activeTab,
                labelFor = { tab ->
                    when (tab) {
                        WorkspaceHubTab.PROJECTS -> if (isAr) "المشاريع (${projects.size})" else "Projects (${projects.size})"
                        WorkspaceHubTab.SCHEDULE -> if (isAr) "الجدول (${scheduleEvents.size})" else "Schedule (${scheduleEvents.size})"
                        WorkspaceHubTab.RESOURCES -> if (isAr) "المصادر (${resources.size})" else "Resources (${resources.size})"
                    }
                },
                onSelect = { tab ->
                    viewModel.navigateTo(
                        when (tab) {
                            WorkspaceHubTab.PROJECTS -> Destination.PROJECTS
                            WorkspaceHubTab.SCHEDULE -> Destination.SCHEDULE
                            WorkspaceHubTab.RESOURCES -> Destination.RESOURCES
                        }
                    )
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            when (activeTab) {
                WorkspaceHubTab.PROJECTS -> {
                    FilterChipRow(
                        items = listOf<ProjectStatus?>(null) + ProjectStatus.entries,
                        selected = projectStatusFilter,
                        labelFor = { status ->
                            when (status) {
                                null -> if (isAr) "الكل" else "All"
                                ProjectStatus.ACTIVE -> if (isAr) "نشط" else "Active"
                                ProjectStatus.ON_HOLD -> if (isAr) "معلّق" else "On Hold"
                                ProjectStatus.COMPLETED -> if (isAr) "مكتمل" else "Completed"
                                ProjectStatus.ARCHIVED -> if (isAr) "مؤرشف" else "Archived"
                            }
                        },
                        onSelect = { projectStatusFilter = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    val filteredProjects = remember(projects, projectStatusFilter) {
                        if (projectStatusFilter == null) {
                            projects
                        } else {
                            projects.filter { it.status == projectStatusFilter }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = rememberScreenListPadding(hasFab = true),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (filteredProjects.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.FolderCopy,
                                    title = if (isAr) "لا توجد مشاريع" else "No Projects Found",
                                    description = if (isAr) {
                                        "أضف مشروعاً جديداً مع مراحل وموعد نهائي، أو حمّل البيانات التجريبية."
                                    } else {
                                        "Create a project with milestones and target date, or load starter data."
                                    },
                                    actionLabel = if (isAr) "مشروع جديد" else "New Project",
                                    onAction = {
                                        editingProject = null
                                        showProjectSheet = true
                                    }
                                )
                            }
                            if (projects.isEmpty()) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.loadSampleDataset(replaceExisting = false) },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data")
                                    }
                                }
                            }
                        } else {
                            item {
                                ProjectsOverviewCard(
                                    projects = projects,
                                    allTasks = allTasks,
                                    isAr = isAr
                                )
                            }
                            items(filteredProjects, key = { it.id }) { project ->
                                val linkedTasks = remember(allTasks, project.id) {
                                    allTasks.filter { it.projectId == project.id }
                                }
                                ProjectDetailCard(
                                    project = project,
                                    linkedTasks = linkedTasks,
                                    isAr = isAr,
                                    onToggleMilestoneLine = { lineIdx ->
                                        coroutineScope.launch {
                                            val updated = toggleProjectMilestone(project, lineIdx, linkedTasks)
                                            database.projectDao().upsert(updated)
                                        }
                                    },
                                    onBumpProgress = { delta ->
                                        coroutineScope.launch {
                                            val nextPercent = (project.progressPercent + delta).coerceIn(0, 100)
                                            val nextStatus = when {
                                                nextPercent == 100 -> ProjectStatus.COMPLETED
                                                project.status == ProjectStatus.COMPLETED -> ProjectStatus.ACTIVE
                                                else -> project.status
                                            }
                                            database.projectDao().upsert(
                                                project.copy(
                                                    progressPercent = nextPercent,
                                                    status = nextStatus,
                                                    updatedAtEpochMillis = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                    },
                                    onEdit = {
                                        editingProject = project
                                        showProjectSheet = true
                                    },
                                    onDelete = {
                                        coroutineScope.launch {
                                            database.projectDao().delete(project)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                WorkspaceHubTab.SCHEDULE -> {
                    FilterChipRow(
                        items = ScheduleDayFilter.entries,
                        selected = scheduleDayFilter,
                        labelFor = { filter ->
                            when (filter) {
                                ScheduleDayFilter.ALL -> if (isAr) "الكل" else "All"
                                ScheduleDayFilter.TODAY -> if (isAr) "اليوم" else "Today"
                                ScheduleDayFilter.UPCOMING -> if (isAr) "القادمة" else "Upcoming"
                                ScheduleDayFilter.DONE -> if (isAr) "المنجزة" else "Done"
                            }
                        },
                        onSelect = { scheduleDayFilter = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    val zoneId = remember { ZoneId.systemDefault() }
                    val todayDate = remember { LocalDate.now(zoneId) }

                    val filteredEvents = remember(scheduleEvents, scheduleDayFilter, completedScheduleIds.toMap()) {
                        scheduleEvents.filter { ev ->
                            val evDate = Instant.ofEpochMilli(ev.startAtEpochMillis).atZone(zoneId).toLocalDate()
                            val isDone = completedScheduleIds[ev.id] == true
                            when (scheduleDayFilter) {
                                ScheduleDayFilter.ALL -> true
                                ScheduleDayFilter.TODAY -> evDate == todayDate
                                ScheduleDayFilter.UPCOMING -> !evDate.isBefore(todayDate) && !isDone
                                ScheduleDayFilter.DONE -> isDone
                            }
                        }
                    }

                    val groupedByDate = remember(filteredEvents) {
                        filteredEvents.groupBy { ev ->
                            Instant.ofEpochMilli(ev.startAtEpochMillis).atZone(zoneId).toLocalDate()
                        }.toSortedMap()
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = rememberScreenListPadding(hasFab = true),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredEvents.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.CalendarMonth,
                                    title = if (isAr) "لا توجد كتل زمنية" else "No Schedule Blocks",
                                    description = if (isAr) {
                                        "خطّط لجلسات الدراسة والمواعيد مع وقت البداية والنهاية."
                                    } else {
                                        "Plan study blocks and events with start/end times and tags."
                                    },
                                    actionLabel = if (isAr) "إضافة موعد" else "Add Time Block",
                                    onAction = {
                                        editingSchedule = null
                                        showScheduleSheet = true
                                    }
                                )
                            }
                            if (scheduleEvents.isEmpty()) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.loadSampleDataset(replaceExisting = false) },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data")
                                    }
                                }
                            }
                        } else {
                            groupedByDate.forEach { (date, dayEvents) ->
                                item(key = "day_header_$date") {
                                    val firstMillis = dayEvents.first().startAtEpochMillis
                                    val dayLabel = when (date) {
                                        todayDate -> if (isAr) "اليوم • ${BidiUtils.formatFriendlyDate(firstMillis, isAr)}" else "Today • ${BidiUtils.formatFriendlyDate(firstMillis, isAr)}"
                                        todayDate.plusDays(1) -> if (isAr) "غداً • ${BidiUtils.formatFriendlyDate(firstMillis, isAr)}" else "Tomorrow • ${BidiUtils.formatFriendlyDate(firstMillis, isAr)}"
                                        else -> BidiUtils.formatFriendlyDate(firstMillis, isAr)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dayLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = BidiUtils.isolateLtr("${dayEvents.size}"),
                                            style = TabularTextStyles.compactNumeric,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                items(dayEvents, key = { it.id }) { event ->
                                    val isDone = completedScheduleIds[event.id] == true
                                    ScheduleBlockCard(
                                        event = event,
                                        isCompleted = isDone,
                                        isAr = isAr,
                                        onToggleComplete = {
                                            completedScheduleIds[event.id] = !isDone
                                        },
                                        onEdit = {
                                            editingSchedule = event
                                            showScheduleSheet = true
                                        },
                                        onDelete = {
                                            coroutineScope.launch {
                                                database.scheduleDao().delete(event)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                WorkspaceHubTab.RESOURCES -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = resourceQuery,
                            onValueChange = { resourceQuery = it },
                            placeholder = {
                                Text(
                                    text = if (isAr) "ابحث في المصادر أو الروابط أو الوسوم..." else "Search resources, URLs, or #tags...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (resourceQuery.isNotEmpty()) {
                                    IconButton(onClick = { resourceQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = if (isAr) "مسح" else "Clear"
                                        )
                                    }
                                }
                            },
                            shape = MaterialTheme.shapes.small,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        FilterChipRow(
                            items = listOf<ResourceKind?>(null) + ResourceKind.entries,
                            selected = resourceKindFilter,
                            labelFor = { kind ->
                                when (kind) {
                                    null -> if (isAr) "الكل" else "All"
                                    ResourceKind.COURSE -> if (isAr) "دورات" else "Course"
                                    ResourceKind.BOOK -> if (isAr) "كتب" else "Book"
                                    ResourceKind.ARTICLE -> if (isAr) "مقالات" else "Article"
                                    ResourceKind.LINK -> if (isAr) "روابط" else "Link"
                                    ResourceKind.VIDEO -> if (isAr) "فيديو" else "Video"
                                }
                            },
                            onSelect = { resourceKindFilter = it }
                        )
                    }

                    val filteredResources = remember(resources, resourceQuery, resourceKindFilter) {
                        val q = resourceQuery.trim()
                        resources.filter { res ->
                            val matchesKind = resourceKindFilter == null || res.kind == resourceKindFilter
                            val matchesQuery = q.isEmpty() ||
                                res.title.contains(q, ignoreCase = true) ||
                                res.urlOrPath.contains(q, ignoreCase = true) ||
                                res.tagsCsv.contains(q, ignoreCase = true)
                            matchesKind && matchesQuery
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = rememberScreenListPadding(hasFab = true),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredResources.isEmpty()) {
                            item {
                                val hasFilter = resourceQuery.isNotBlank() || resourceKindFilter != null
                                EmptyStateCard(
                                    icon = Icons.Rounded.LibraryBooks,
                                    title = if (hasFilter) {
                                        if (isAr) "لا توجد نتائج" else "No Matching Resources"
                                    } else {
                                        if (isAr) "مكتبة المصادر فارغة" else "No Resources Saved"
                                    },
                                    description = if (hasFilter) {
                                        if (isAr) "جرّب مسح البحث أو اختيار نوع آخر." else "Clear search or pick another resource type."
                                    } else {
                                        if (isAr) "احفظ الكتب والدورات والروابط المرجعية دون إنترنت." else "Save books, courses, links, and reference notes offline."
                                    },
                                    actionLabel = if (hasFilter) {
                                        if (isAr) "إعادة ضبط" else "Reset"
                                    } else {
                                        if (isAr) "إضافة مصدر" else "Add Resource"
                                    },
                                    onAction = {
                                        if (hasFilter) {
                                            resourceQuery = ""
                                            resourceKindFilter = null
                                        } else {
                                            editingResource = null
                                            showResourceSheet = true
                                        }
                                    }
                                )
                            }
                            if (resources.isEmpty()) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.loadSampleDataset(replaceExisting = false) },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isAr) "تحميل بيانات تجريبية" else "Load Starter Data")
                                    }
                                }
                            }
                        } else {
                            items(filteredResources, key = { it.id }) { resource ->
                                ResourceReferenceCard(
                                    resource = resource,
                                    isAr = isAr,
                                    onToggleFavorite = {
                                        coroutineScope.launch {
                                            database.resourceDao().upsert(
                                                resource.copy(isFavorite = !resource.isFavorite)
                                            )
                                        }
                                    },
                                    onCopy = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipText = resource.urlOrPath.ifBlank { resource.title }
                                        clipboard.setPrimaryClip(ClipData.newPlainText("resource", clipText))
                                        Toast.makeText(
                                            context,
                                            if (isAr) "تم النسخ إلى الحافظة" else "Copied to clipboard",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onOpen = {
                                        val target = resource.urlOrPath.trim()
                                        if (target.startsWith("http://", ignoreCase = true) ||
                                            target.startsWith("https://", ignoreCase = true)
                                        ) {
                                            val launched = runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target))
                                                context.startActivity(intent)
                                            }.isSuccess
                                            if (!launched) {
                                                Toast.makeText(
                                                    context,
                                                    if (isAr) "تعذر فتح الرابط" else "Unable to open link",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        } else {
                                            editingResource = resource
                                            showResourceSheet = true
                                        }
                                    },
                                    onEdit = {
                                        editingResource = resource
                                        showResourceSheet = true
                                    },
                                    onDelete = {
                                        coroutineScope.launch {
                                            database.resourceDao().delete(resource)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        AppFab(
            onClick = {
                when (activeTab) {
                    WorkspaceHubTab.PROJECTS -> {
                        editingProject = null
                        showProjectSheet = true
                    }
                    WorkspaceHubTab.SCHEDULE -> {
                        editingSchedule = null
                        showScheduleSheet = true
                    }
                    WorkspaceHubTab.RESOURCES -> {
                        editingResource = null
                        showResourceSheet = true
                    }
                }
            },
            icon = Icons.Rounded.Add,
            contentDescription = if (isAr) "إضافة" else "Add",
            visible = fabVisible,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    if (showProjectSheet) {
        ProjectEditorBottomSheet(
            existing = editingProject,
            isAr = isAr,
            onDismiss = { showProjectSheet = false },
            onSave = { title, description, status, progress, deadlineMillis ->
                coroutineScope.launch {
                    val now = System.currentTimeMillis()
                    val linkedTasks = editingProject?.let { proj ->
                        allTasks.filter { it.projectId == proj.id }
                    }.orEmpty()
                    val computed = computeProjectProgress(description, linkedTasks, progress)
                    val saved = editingProject?.copy(
                        title = title,
                        description = description,
                        status = status,
                        progressPercent = computed,
                        deadlineEpochMillis = deadlineMillis,
                        updatedAtEpochMillis = now
                    ) ?: ProjectEntity(
                        title = title,
                        description = description,
                        status = status,
                        progressPercent = computed,
                        deadlineEpochMillis = deadlineMillis,
                        createdAtEpochMillis = now,
                        updatedAtEpochMillis = now
                    )
                    database.projectDao().upsert(saved)
                    showProjectSheet = false
                }
            }
        )
    }

    if (showScheduleSheet) {
        ScheduleEditorBottomSheet(
            existing = editingSchedule,
            projects = projects,
            isAr = isAr,
            onDismiss = { showScheduleSheet = false },
            onSave = { title, location, categoryTag, startMillis, endMillis ->
                coroutineScope.launch {
                    val saved = editingSchedule?.copy(
                        title = title,
                        location = location,
                        categoryTag = categoryTag,
                        startAtEpochMillis = startMillis,
                        endAtEpochMillis = endMillis
                    ) ?: ScheduleEventEntity(
                        title = title,
                        location = location,
                        categoryTag = categoryTag,
                        startAtEpochMillis = startMillis,
                        endAtEpochMillis = endMillis
                    )
                    database.scheduleDao().upsert(saved)
                    showScheduleSheet = false
                }
            }
        )
    }

    if (showResourceSheet) {
        ResourceEditorBottomSheet(
            existing = editingResource,
            isAr = isAr,
            onDismiss = { showResourceSheet = false },
            onSave = { title, urlOrPath, kind, tagsCsv, progress, isFav ->
                coroutineScope.launch {
                    val saved = editingResource?.copy(
                        title = title,
                        urlOrPath = urlOrPath,
                        kind = kind,
                        tagsCsv = tagsCsv,
                        progressPercent = progress,
                        isFavorite = isFav
                    ) ?: ResourceEntity(
                        title = title,
                        urlOrPath = urlOrPath,
                        kind = kind,
                        tagsCsv = tagsCsv,
                        progressPercent = progress,
                        isFavorite = isFav
                    )
                    database.resourceDao().upsert(saved)
                    showResourceSheet = false
                }
            }
        )
    }
}

@Composable
private fun ProjectsOverviewCard(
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
private fun ProjectDetailCard(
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = if (isAr) "تعديل" else "Edit",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = if (isAr) "حذف" else "Delete",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
private fun ScheduleBlockCard(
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

            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = if (isAr) "حذف" else "Delete",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResourceReferenceCard(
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
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = if (isAr) "حذف" else "Delete",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                resource.tagsCsv
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { tag ->
                        Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(
                                text = BidiUtils.formatTag(tag),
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

@Composable
private fun ProjectEditorBottomSheet(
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
private fun ScheduleEditorBottomSheet(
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
            label = { Text(if (isAr) "الوسم / المشروع" else "Category / Project tag") },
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
private fun ResourceEditorBottomSheet(
    existing: ResourceEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, ResourceKind, String, Int, Boolean) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var urlOrPath by remember(existing) { mutableStateOf(existing?.urlOrPath ?: "") }
    var kind by remember(existing) { mutableStateOf(existing?.kind ?: ResourceKind.ARTICLE) }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }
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
        OutlinedTextField(
            value = tagsCsv,
            onValueChange = { tagsCsv = it },
            label = { Text(if (isAr) "الوسوم (مفصولة بفاصلة)" else "Tags (comma-separated)") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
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

private fun toggleProjectMilestone(
    project: ProjectEntity,
    lineIndex: Int,
    linkedTasks: List<TaskEntity>
): ProjectEntity {
    val lines = project.description.lines().toMutableList()
    if (lineIndex !in lines.indices) return project
    val line = lines[lineIndex]
    lines[lineIndex] = when {
        line.trimStart().startsWith("[ ] ") -> line.replaceFirst("[ ] ", "[x] ")
        line.trimStart().startsWith("[x] ") -> line.replaceFirst("[x] ", "[ ] ")
        line.trimStart().startsWith("- [ ] ") -> line.replaceFirst("- [ ] ", "- [x] ")
        line.trimStart().startsWith("- [x] ") -> line.replaceFirst("- [x] ", "- [ ] ")
        else -> line
    }
    val nextDesc = lines.joinToString("\n")
    val nextPercent = computeProjectProgress(nextDesc, linkedTasks, project.progressPercent)
    val nextStatus = when {
        nextPercent == 100 -> ProjectStatus.COMPLETED
        project.status == ProjectStatus.COMPLETED -> ProjectStatus.ACTIVE
        else -> project.status
    }
    return project.copy(
        description = nextDesc,
        progressPercent = nextPercent,
        status = nextStatus,
        updatedAtEpochMillis = System.currentTimeMillis()
    )
}

private fun computeProjectProgress(
    description: String,
    linkedTasks: List<TaskEntity>,
    fallbackPercent: Int
): Int {
    var totalSteps = 0
    var doneSteps = 0

    description.lines().forEach { raw ->
        val t = raw.trimStart()
        when {
            t.startsWith("[x] ") || t.startsWith("- [x] ") -> {
                totalSteps++
                doneSteps++
            }
            t.startsWith("[ ] ") || t.startsWith("- [ ] ") -> {
                totalSteps++
            }
        }
    }

    linkedTasks.forEach { task ->
        totalSteps++
        if (task.isCompleted) doneSteps++
    }

    return if (totalSteps > 0) {
        ((doneSteps.toFloat() / totalSteps.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else {
        fallbackPercent.coerceIn(0, 100)
    }
}