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


internal fun toggleProjectMilestone(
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

internal fun computeProjectProgress(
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
