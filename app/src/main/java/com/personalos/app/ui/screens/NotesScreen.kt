package com.personalos.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.NoteEntity
import com.personalos.app.ui.NoteFilterKind
import com.personalos.app.ui.NotesUiState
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
import kotlin.math.abs

@Composable
fun NotesScreen(
    state: NotesUiState,
    language: AppLanguage,
    onSelectFilter: (NoteFilterKind) -> Unit,
    onSelectTag: (String?) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onToggleChecklistLine: (NoteEntity, Int) -> Unit,
    onSaveNote: (NoteEntity?, String, String, String, Boolean) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAr = language == AppLanguage.ARABIC
    val fabBottomPadding = LocalBottomContentPadding.current.calculateBottomPadding()

    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    val displayedNotes = remember(state.notes, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            state.notes
        } else {
            state.notes.filter { note ->
                note.title.contains(q, ignoreCase = true) ||
                    note.body.contains(q, ignoreCase = true) ||
                    note.tagsCsv.contains(q, ignoreCase = true)
            }
        }
    }

    val pinnedNotes = remember(displayedNotes) { displayedNotes.filter { it.isPinned } }
    val otherNotes = remember(displayedNotes) { displayedNotes.filter { !it.isPinned } }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopHeader(
                title = if (isAr) "الملاحظات" else "Notes",
                subtitle = if (isAr) {
                    "بطاقات وقوائم تحقق (${BidiUtils.isolateLtr("${state.totalNotesCount}")})"
                } else {
                    "Accent cards & interactive checklists (${state.totalNotesCount})"
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (isAr) "ابحث في العناوين أو المحتوى أو الوسوم..." else "Search notes, checklists, or #tags...",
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
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = if (isAr) "مسح البحث" else "Clear search"
                                )
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FilterChipRow(
                    items = NoteFilterKind.entries,
                    selected = state.filter,
                    labelFor = { kind ->
                        when (kind) {
                            NoteFilterKind.ALL -> if (isAr) "الكل" else "All"
                            NoteFilterKind.PINNED -> if (isAr) "المثبتة" else "Pinned"
                            NoteFilterKind.CHECKLISTS -> if (isAr) "قوائم" else "Checklists"
                        }
                    },
                    onSelect = onSelectFilter
                )

                if (state.availableTags.isNotEmpty()) {
                    FilterChipRow(
                        items = listOf<String?>(null) + state.availableTags,
                        selected = state.selectedTag,
                        labelFor = { tag ->
                            tag?.let { BidiUtils.formatTag(it) } ?: if (isAr) "كل الوسوم" else "All tags"
                        },
                        onSelect = onSelectTag
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = rememberScreenListPadding(hasFab = true),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayedNotes.isEmpty()) {
                    item {
                        val hasActiveSearchOrFilter = searchQuery.isNotBlank() ||
                            state.filter != NoteFilterKind.ALL ||
                            state.selectedTag != null

                        EmptyStateCard(
                            icon = Icons.Rounded.Description,
                            title = if (hasActiveSearchOrFilter) {
                                if (isAr) "لا توجد نتائج مطابقة" else "No Matching Notes"
                            } else {
                                if (isAr) "لا توجد ملاحظات بعد" else "No Notes Yet"
                            },
                            description = if (hasActiveSearchOrFilter) {
                                if (isAr) {
                                    "جرّب مسح البحث أو تغيير الفلتر المختار."
                                } else {
                                    "Try clearing your search query or switching the active filter."
                                }
                            } else {
                                if (isAr) {
                                    "دوّن ملخصات الدراسة وقوائم المهام القابلة للتحديد."
                                } else {
                                    "Capture study notes, ideas, and toggleable checklists offline."
                                }
                            },
                            actionLabel = if (hasActiveSearchOrFilter) {
                                if (isAr) "إعادة ضبط" else "Reset Filters"
                            } else {
                                if (isAr) "ملاحظة جديدة" else "New Note"
                            },
                            onAction = {
                                if (hasActiveSearchOrFilter) {
                                    searchQuery = ""
                                    onSelectFilter(NoteFilterKind.ALL)
                                    onSelectTag(null)
                                } else {
                                    editingNote = null
                                    showSheet = true
                                }
                            }
                        )
                    }
                } else {
                    if (pinnedNotes.isNotEmpty()) {
                        item(key = "section_pinned") {
                            NotesGroupLabel(
                                title = if (isAr) "المثبتة" else "Pinned",
                                count = pinnedNotes.size
                            )
                        }
                        items(pinnedNotes, key = { it.id }) { note ->
                            NoteAccentCard(
                                note = note,
                                isAr = isAr,
                                onTogglePin = { onTogglePin(note) },
                                onToggleLine = { lineIdx -> onToggleChecklistLine(note, lineIdx) },
                                onClick = {
                                    editingNote = note
                                    showSheet = true
                                },
                                onDelete = { onDeleteNote(note) }
                            )
                        }
                    }

                    if (otherNotes.isNotEmpty()) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(key = "section_others") {
                                NotesGroupLabel(
                                    title = if (isAr) "الملاحظات" else "All Notes",
                                    count = otherNotes.size
                                )
                            }
                        }
                        items(otherNotes, key = { it.id }) { note ->
                            NoteAccentCard(
                                note = note,
                                isAr = isAr,
                                onTogglePin = { onTogglePin(note) },
                                onToggleLine = { lineIdx -> onToggleChecklistLine(note, lineIdx) },
                                onClick = {
                                    editingNote = note
                                    showSheet = true
                                },
                                onDelete = { onDeleteNote(note) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingNote = null
                showSheet = true
            },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (isAr) "ملاحظة جديدة" else "Add Note"
            )
        }
    }

    if (showSheet) {
        NoteEditorBottomSheet(
            existing = editingNote,
            isAr = isAr,
            onDismiss = { showSheet = false },
            onSave = { title, body, tags, pinned ->
                onSaveNote(editingNote, title, body, tags, pinned)
                showSheet = false
            }
        )
    }
}

@Composable
private fun NotesGroupLabel(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = BidiUtils.isolateLtr("$count"),
            style = TabularTextStyles.compactNumeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteAccentCard(
    note: NoteEntity,
    isAr: Boolean,
    onTogglePin: () -> Unit,
    onToggleLine: (Int) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val (startColor, endColor, borderColor) = remember(
        note.id,
        note.isPinned,
        note.tagsCsv,
        surface,
        surfaceVariant,
        semantic,
        primaryColor,
        outlineVariant
    ) {
        when {
            note.isPinned -> Triple(
                semantic.cardGradientStart,
                semantic.cardGradientEnd,
                primaryColor.copy(alpha = 0.35f)
            )
            else -> when (abs(note.id.hashCode()) % 4) {
                0 -> Triple(
                    semantic.infoContainer.copy(alpha = 0.32f),
                    surface,
                    outlineVariant
                )
                1 -> Triple(
                    semantic.successContainer.copy(alpha = 0.28f),
                    surface,
                    outlineVariant
                )
                2 -> Triple(
                    semantic.warningContainer.copy(alpha = 0.28f),
                    surface,
                    outlineVariant
                )
                else -> Triple(
                    surface,
                    surfaceVariant.copy(alpha = 0.65f),
                    outlineVariant
                )
            }
        }
    }

    val lines = remember(note.body) { note.body.lines() }
    val checklistStats = remember(lines) {
        var total = 0
        var done = 0
        lines.forEach { raw ->
            val trimmed = raw.trimStart()
            when {
                trimmed.startsWith("- [x] ") || trimmed.startsWith("[x] ") -> {
                    total++
                    done++
                }
                trimmed.startsWith("- [ ] ") || trimmed.startsWith("[ ] ") -> {
                    total++
                }
            }
        }
        done to total
    }

    AccentGradientCard(
        startColor = startColor,
        endColor = endColor,
        borderColor = borderColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (checklistStats.second > 0) {
                    Surface(
                        shape = PillShape,
                        color = if (checklistStats.first == checklistStats.second) {
                            semantic.successContainer
                        } else {
                            surface.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = BidiUtils.isolateLtr("${checklistStats.first}/${checklistStats.second}"),
                            style = TabularTextStyles.compactNumeric,
                            color = if (checklistStats.first == checklistStats.second) {
                                semantic.onSuccessContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (isAr) "تثبيت" else "Pin",
                        tint = if (note.isPinned) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (note.body.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trimStart()
                    val isUnchecked = trimmed.startsWith("- [ ] ") || trimmed.startsWith("[ ] ")
                    val isChecked = trimmed.startsWith("- [x] ") || trimmed.startsWith("[x] ")

                    if (isUnchecked || isChecked) {
                        val label = trimmed
                            .removePrefix("- [ ] ")
                            .removePrefix("- [x] ")
                            .removePrefix("[ ] ")
                            .removePrefix("[x] ")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleLine(idx) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isChecked) {
                                    Icons.Rounded.CheckBox
                                } else {
                                    Icons.Rounded.CheckBoxOutlineBlank
                                },
                                contentDescription = null,
                                tint = if (isChecked) {
                                    semantic.success
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (isChecked) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    }
                                ),
                                color = if (isChecked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    } else if (raw.isNotBlank()) {
                        Text(
                            text = raw,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                note.tagsCsv
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { tag ->
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                        ) {
                            Text(
                                text = BidiUtils.formatTag(tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = BidiUtils.formatShortDate(note.updatedAtEpochMillis),
                style = TabularTextStyles.compactNumeric,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NoteEditorBottomSheet(
    existing: NoteEntity?,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var newChecklistItem by remember { mutableStateOf("") }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }
    var isPinned by remember(existing) { mutableStateOf(existing?.isPinned ?: false) }

    fun appendChecklistItem() {
        val clean = newChecklistItem.trim()
        val line = if (clean.isEmpty()) "- [ ] " else "- [ ] $clean"
        body = if (body.isBlank()) {
            line
        } else {
            "${body.trimEnd()}\n$line"
        }
        newChecklistItem = ""
    }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "ملاحظة جديدة" else "New Note"
        } else {
            if (isAr) "تعديل الملاحظة" else "Edit Note"
        },
        saveLabel = if (isAr) "حفظ الملاحظة" else "Save Note",
        saveEnabled = title.isNotBlank() || body.isNotBlank(),
        onDismiss = onDismiss,
        onSave = { onSave(title, body, tagsCsv, isPinned) }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "العنوان" else "Title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newChecklistItem,
                onValueChange = { newChecklistItem = it },
                label = { Text(if (isAr) "أضف عنصر قائمة تحقق" else "Add checklist item") },
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(
                onClick = { appendChecklistItem() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlaylistAdd,
                    contentDescription = if (isAr) "إضافة عنصر" else "Add checklist item"
                )
            }
        }

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text(if (isAr) "المحتوى (- [ ] لعناصر القائمة)" else "Note body (- [ ] for checklist lines)") },
            shape = MaterialTheme.shapes.small,
            minLines = 4,
            maxLines = 8,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isAr) "تثبيت الملاحظة أعلى القائمة" else "Pin note to top",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(checked = isPinned, onCheckedChange = { isPinned = it })
        }
    }
}