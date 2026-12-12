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
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.GridView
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
    val trash = com.personalos.app.ui.components.LocalTrash.current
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

    val gridMode = when (activeTab) {
        WorkspaceHubTab.PROJECTS -> "PROJECTS" in settings.gridSections
        WorkspaceHubTab.RESOURCES -> "RESOURCES" in settings.gridSections
        else -> false
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                trailing = if (activeTab == WorkspaceHubTab.SCHEDULE) null else ({
                    val section = if (activeTab == WorkspaceHubTab.PROJECTS) "PROJECTS" else "RESOURCES"
                    IconButton(onClick = { viewModel.setGridSection(section, !gridMode) }) {
                        Icon(
                            imageVector = if (gridMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                            contentDescription = if (isAr) "تبديل العرض" else "Toggle view",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }),
                showTrashMenu = true,
                isAr = isAr,
                trashKinds = when (activeTab) {
                    WorkspaceHubTab.PROJECTS -> setOf(com.personalos.app.ui.TrashItemKind.PROJECT)
                    WorkspaceHubTab.SCHEDULE -> setOf(com.personalos.app.ui.TrashItemKind.EVENT)
                    WorkspaceHubTab.RESOURCES -> setOf(com.personalos.app.ui.TrashItemKind.RESOURCE)
                },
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
                        "Time blocks & daily completion"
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
                            val projectCard: @Composable (com.personalos.app.data.local.ProjectEntity) -> Unit = { project ->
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
                                        trash?.moveToTrash?.invoke(com.personalos.app.ui.TrashItemKind.PROJECT, project.id, project.title)
                                    }
                                )
                                                        }
                            if (gridMode) {
                                items(filteredProjects.chunked(2), key = { it.first().id }) { pair ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        pair.forEach { item -> Box(modifier = Modifier.weight(1f)) { projectCard(item) } }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(filteredProjects, key = { it.id }) { project -> projectCard(project) }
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
                                        "Plan study blocks and events with start/end times."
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
                                            trash?.moveToTrash?.invoke(com.personalos.app.ui.TrashItemKind.EVENT, event.id, event.title)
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
                                    text = if (isAr) "ابحث في المصادر أو الروابط أو التصنيفات..." else "Search resources, URLs, or #tags...",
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
                            val resourceCard: @Composable (com.personalos.app.data.local.ResourceEntity) -> Unit = { resource ->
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
                                        trash?.moveToTrash?.invoke(com.personalos.app.ui.TrashItemKind.RESOURCE, resource.id, resource.title)
                                    }
                                )
                                                        }
                            if (gridMode) {
                                items(filteredResources.chunked(2), key = { it.first().id }) { pair ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        pair.forEach { item -> Box(modifier = Modifier.weight(1f)) { resourceCard(item) } }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(filteredResources, key = { it.id }) { resource -> resourceCard(resource) }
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
            categorySuggestions = resources.map { categoryOf(it.tagsCsv) }.filter { it.isNotEmpty() }.distinct().sorted(),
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
