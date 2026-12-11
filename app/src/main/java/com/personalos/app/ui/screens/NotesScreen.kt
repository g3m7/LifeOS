package com.personalos.app.ui.screens

import com.personalos.app.ui.components.SwipeActionBox
import com.personalos.app.ui.components.LocalShowUndo
import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.local.NoteEntity
import com.personalos.app.data.security.CardThemePreset
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.data.security.TrashedItemRecord
import com.personalos.app.data.security.UserSettingsState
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.personalos.app.ui.components.LocalPreferencesStore
import com.personalos.app.ui.components.LocalUserSettings
import com.personalos.app.ui.theme.LocalIsDarkTheme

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
    onRestoreNote: (NoteEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isAr = language == AppLanguage.ARABIC
    val isDark = LocalIsDarkTheme.current
    val prefsStore = LocalPreferencesStore.current
    val showUndo = LocalShowUndo.current
    val settings = LocalUserSettings.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)

    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showPageThemePicker by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var itemThemeTarget by remember { mutableStateOf<NoteEntity?>(null) }

    val noteTrashItems = remember(settings.trashItems) {
        settings.trashItems.filter { it.type == "NOTE" }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    ScreenTopHeader(
                        title = if (isAr) "الملاحظات" else "Notes",
                        subtitle = if (isAr) {
                            "بطاقات وقوائم تحقق (${BidiUtils.isolateLtr("${state.totalNotesCount}")})"
                        } else {
                            "Accent cards & rich notes (${state.totalNotesCount})"
                        }
                    )
                }
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { showPageThemePicker = !showPageThemePicker }) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = if (isAr) "ثيم الصفحة" else "Page Theme",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    BadgedBox(
                        badge = {
                            if (noteTrashItems.isNotEmpty()) {
                                Badge { Text("${noteTrashItems.size}") }
                            }
                        }
                    ) {
                        IconButton(onClick = { showTrashSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = if (isAr) "سلة المهملات" else "Trash",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (showPageThemePicker) {
                ThemePresetStrip(
                    title = if (isAr) "ثيم صفحة الملاحظات (12 ثيم)" else "Notes Page Theme (12 Presets)",
                    selected = settings.pageThemes["NOTES"] ?: CardThemePreset.DEFAULT,
                    isAr = isAr,
                    isDark = isDark,
                    onSelect = { preset ->
                        scope.launch { prefsStore.setPageTheme("NOTES", preset) }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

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
                state = listState,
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
                                if (isAr) "جرّب مسح البحث أو تغيير الفلتر المختار." else "Try clearing your search query or switching the active filter."
                            } else {
                                if (isAr) "دوّن ملخصات الدراسة وقوائم المهام القابلة للتحديد." else "Capture rich study notes, highlights, and toggleable checklists."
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
                            val resolvedTheme = settings.resolveThemeFor("NOTES", "note_${note.id}")
                            SwipeActionBox(
                                onSwipeRight = { onTogglePin(note) },
                                onSwipeLeft = { val recId = "note_${note.id}_${System.currentTimeMillis()}"
                                scope.launch {
                                    prefsStore.moveToTrash(
                                        TrashedItemRecord(
                                            id = recId, type = "NOTE", title = note.title, body = note.body,
                                            tagsCsv = note.tagsCsv, extraMeta = note.isPinned.toString(),
                                            deletedAtEpochMillis = System.currentTimeMillis()
                                        )
                                    )
                                }
                                onDeleteNote(note)
                                showUndo(
                                    if (isAr) "تم حذف الملاحظة" else "Note deleted",
                                    if (isAr) "تراجع" else "Undo"
                                ) {
                                    onRestoreNote(note)
                                    scope.launch { prefsStore.removeFromTrash(recId) }
                                } }
                            ) {
                                NoteAccentCard(
                                note = note,
                                resolvedPreset = resolvedTheme,
                                isDark = isDark,
                                isAr = isAr,
                                onTogglePin = { onTogglePin(note) },
                                onPickTheme = { itemThemeTarget = note },
                                onToggleLine = { lineIdx -> onToggleChecklistLine(note, lineIdx) },
                                onClick = {
                                    editingNote = note
                                    showSheet = true
                                },
                                onDelete = {
                                    scope.launch {
                                        prefsStore.moveToTrash(
                                            TrashedItemRecord(
                                                id = "note_${note.id}_${System.currentTimeMillis()}",
                                                type = "NOTE",
                                                title = note.title,
                                                body = note.body,
                                                tagsCsv = note.tagsCsv,
                                                extraMeta = note.isPinned.toString(),
                                                deletedAtEpochMillis = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    onDeleteNote(note)
                                }
                            )
                            }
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
                            val resolvedTheme = settings.resolveThemeFor("NOTES", "note_${note.id}")
                            SwipeActionBox(
                                onSwipeRight = { onTogglePin(note) },
                                onSwipeLeft = { val recId = "note_${note.id}_${System.currentTimeMillis()}"
                                scope.launch {
                                    prefsStore.moveToTrash(
                                        TrashedItemRecord(
                                            id = recId, type = "NOTE", title = note.title, body = note.body,
                                            tagsCsv = note.tagsCsv, extraMeta = note.isPinned.toString(),
                                            deletedAtEpochMillis = System.currentTimeMillis()
                                        )
                                    )
                                }
                                onDeleteNote(note)
                                showUndo(
                                    if (isAr) "تم حذف الملاحظة" else "Note deleted",
                                    if (isAr) "تراجع" else "Undo"
                                ) {
                                    onRestoreNote(note)
                                    scope.launch { prefsStore.removeFromTrash(recId) }
                                } }
                            ) {
                                NoteAccentCard(
                                note = note,
                                resolvedPreset = resolvedTheme,
                                isDark = isDark,
                                isAr = isAr,
                                onTogglePin = { onTogglePin(note) },
                                onPickTheme = { itemThemeTarget = note },
                                onToggleLine = { lineIdx -> onToggleChecklistLine(note, lineIdx) },
                                onClick = {
                                    editingNote = note
                                    showSheet = true
                                },
                                onDelete = {
                                    scope.launch {
                                        prefsStore.moveToTrash(
                                            TrashedItemRecord(
                                                id = "note_${note.id}_${System.currentTimeMillis()}",
                                                type = "NOTE",
                                                title = note.title,
                                                body = note.body,
                                                tagsCsv = note.tagsCsv,
                                                extraMeta = note.isPinned.toString(),
                                                deletedAtEpochMillis = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    onDeleteNote(note)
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
                editingNote = null
                showSheet = true
            },
            icon = Icons.Rounded.Add,
            contentDescription = if (isAr) "ملاحظة جديدة" else "Add Note",
            visible = fabVisible,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    if (showSheet) {
        val currentItemPreset = editingNote?.let { settings.itemThemes["note_${it.id}"] } ?: CardThemePreset.DEFAULT
        NoteEditorBottomSheet(
            existing = editingNote,
            initialTheme = currentItemPreset,
            isAr = isAr,
            isDark = isDark,
            onDismiss = { showSheet = false },
            onSave = { title, body, tags, pinned, chosenTheme ->
                editingNote?.let { existing ->
                    scope.launch { prefsStore.setItemTheme("note_${existing.id}", chosenTheme) }
                }
                onSaveNote(editingNote, title, body, tags, pinned)
                showSheet = false
            }
        )
    }

    itemThemeTarget?.let { target ->
        ItemThemeDialog(
            title = if (isAr) "ثيم الملاحظة: ${target.title}" else "Note Theme: ${target.title}",
            selected = settings.itemThemes["note_${target.id}"] ?: CardThemePreset.DEFAULT,
            isAr = isAr,
            isDark = isDark,
            onSelect = { preset ->
                scope.launch { prefsStore.setItemTheme("note_${target.id}", preset) }
                itemThemeTarget = null
            },
            onDismiss = { itemThemeTarget = null }
        )
    }

    if (showTrashSheet) {
        TrashModalSheet(
            title = if (isAr) "سلة مهملات الملاحظات" else "Notes Trash",
            items = noteTrashItems,
            isAr = isAr,
            onRestore = { rec ->
                onSaveNote(null, rec.title, rec.body, rec.tagsCsv, rec.extraMeta.toBooleanStrictOrNull() ?: false)
                scope.launch { prefsStore.removeFromTrash(rec.id) }
            },
            onDeleteForever = { rec ->
                scope.launch { prefsStore.removeFromTrash(rec.id) }
            },
            onDismiss = { showTrashSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemePresetStrip(
    title: String,
    selected: CardThemePreset,
    isAr: Boolean,
    isDark: Boolean,
    onSelect: (CardThemePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    val colors = selected.resolveColors(isDark)
    val swatch = if (colors != null) {
        Brush.linearGradient(listOf(colors.first, colors.second))
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
    }
    Surface(
        onClick = { open = true },
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isAr) selected.labelAr else selected.labelEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThemePresetGrid(
                    title = title,
                    selected = selected,
                    isAr = isAr,
                    isDark = isDark,
                    onSelect = {
                        onSelect(it)
                        open = false
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemePresetGrid(
    title: String,
    selected: CardThemePreset,
    isAr: Boolean,
    isDark: Boolean,
    onSelect: (CardThemePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardThemePreset.entries.forEach { preset ->
                    val isSelected = preset == selected
                    val colors = preset.resolveColors(isDark)
                    val swatchBrush = if (colors != null) {
                        Brush.linearGradient(listOf(colors.first, colors.second))
                    } else {
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                    Surface(
                        onClick = { onSelect(preset) },
                        shape = PillShape,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(swatchBrush)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                            Text(
                                text = if (isAr) preset.labelAr else preset.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ItemThemeDialog(
    title: String,
    selected: CardThemePreset,
    isAr: Boolean,
    isDark: Boolean,
    onSelect: (CardThemePreset) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            ThemePresetGrid(
                title = if (isAr) "اختر ثيم البطاقة" else "Choose Card Theme",
                selected = selected,
                isAr = isAr,
                isDark = isDark,
                onSelect = onSelect
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isAr) "إغلاق" else "Close")
            }
        }
    )
}

@Composable
internal fun TrashModalSheet(
    title: String,
    items: List<TrashedItemRecord>,
    isAr: Boolean,
    onRestore: (TrashedItemRecord) -> Unit,
    onDeleteForever: (TrashedItemRecord) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (items.isEmpty()) {
                Text(
                    text = if (isAr) "سلة المهملات فارغة حالياً." else "Trash is currently empty.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title.ifBlank { if (isAr) "بدون عنوان" else "Untitled" },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = BidiUtils.formatFriendlyDate(item.deletedAtEpochMillis, isAr),
                                        style = TabularTextStyles.compactNumeric,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onRestore(item) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestoreFromTrash,
                                            contentDescription = if (isAr) "استعادة" else "Restore",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteForever(item) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteForever,
                                            contentDescription = if (isAr) "حذف نهائي" else "Delete forever",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isAr) "تم" else "Done")
            }
        }
    )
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
    resolvedPreset: CardThemePreset,
    isDark: Boolean,
    isAr: Boolean,
    onTogglePin: () -> Unit,
    onPickTheme: () -> Unit,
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
        resolvedPreset,
        isDark,
        surface,
        surfaceVariant,
        semantic,
        primaryColor,
        outlineVariant
    ) {
        resolvedPreset.resolveColors(isDark) ?: when {
            note.isPinned -> Triple(
                semantic.cardGradientStart,
                semantic.cardGradientEnd,
                primaryColor.copy(alpha = 0.35f)
            )
            else -> when (abs(note.id.hashCode()) % 4) {
                0 -> Triple(semantic.infoContainer.copy(alpha = 0.32f), surface, outlineVariant)
                1 -> Triple(semantic.successContainer.copy(alpha = 0.28f), surface, outlineVariant)
                2 -> Triple(semantic.warningContainer.copy(alpha = 0.28f), surface, outlineVariant)
                else -> Triple(surface, surfaceVariant.copy(alpha = 0.65f), outlineVariant)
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

    val highlightBg = semantic.warningContainer.copy(alpha = 0.85f)
    val highlightFg = semantic.onWarningContainer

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
                    maxLines = 2,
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
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = if (isAr) "المزيد" else "More",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isAr) "لون البطاقة" else "Card theme") },
                            leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onPickTheme()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "نقل للسلة" else "Move to trash") },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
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
                                imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (isChecked) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = parseRichInlineText(label, highlightBg, highlightFg),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else if (trimmed.startsWith("# ")) {
                        Text(
                            text = trimmed.removePrefix("# "),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (raw.isNotBlank()) {
                        Text(
                            text = parseRichInlineText(raw, highlightBg, highlightFg),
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
                text = BidiUtils.formatFriendlyDate(note.updatedAtEpochMillis, isAr),
                style = TabularTextStyles.compactNumeric,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun parseRichInlineText(
    text: String,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|==[^=]+==|\*[^*]+\*)""")
    var lastIdx = 0
    for (match in tokenRegex.findAll(text)) {
        if (match.range.first > lastIdx) {
            append(text.substring(lastIdx, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.removeSurrounding("**"))
                }
            }
            token.startsWith("==") && token.endsWith("==") -> {
                withStyle(SpanStyle(background = highlightBg, color = highlightFg, fontWeight = FontWeight.Medium)) {
                    append(token.removeSurrounding("=="))
                }
            }
            token.startsWith("*") && token.endsWith("*") -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.removeSurrounding("*"))
                }
            }
            else -> append(token)
        }
        lastIdx = match.range.last + 1
    }
    if (lastIdx < text.length) {
        append(text.substring(lastIdx))
    }
}

@Composable
private fun NoteEditorBottomSheet(
    existing: NoteEntity?,
    initialTheme: CardThemePreset,
    isAr: Boolean,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, CardThemePreset) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var newChecklistItem by remember { mutableStateOf("") }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }
    var isPinned by remember(existing) { mutableStateOf(existing?.isPinned ?: false) }
    var chosenTheme by remember(existing, initialTheme) { mutableStateOf(initialTheme) }

    fun appendLine(prefix: String, content: String = "") {
        val line = if (content.isBlank()) prefix else "$prefix$content"
        body = if (body.isBlank()) line else "${body.trimEnd()}\n$line"
    }

    fun wrapFormat(marker: String, sample: String) {
        body = if (body.isBlank()) "$marker$sample$marker" else "$body $marker$sample$marker"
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
        onSave = { onSave(title, body, tagsCsv, isPinned, chosenTheme) }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "العنوان" else "Title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // شريط أدوات محرر الملاحظات المتقدم (Rich Text Toolbar)
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { wrapFormat("**", if (isAr) "نص عريض" else "bold") }) {
                    Icon(Icons.Rounded.FormatBold, contentDescription = "Bold")
                }
                IconButton(onClick = { wrapFormat("*", if (isAr) "مائل" else "italic") }) {
                    Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic")
                }
                IconButton(onClick = { wrapFormat("==", if (isAr) "تمييز" else "highlight") }) {
                    Icon(Icons.Rounded.Highlight, contentDescription = "Highlight")
                }
                IconButton(onClick = { appendLine("# ", if (isAr) "عنوان فرعي" else "Heading") }) {
                    Icon(Icons.Rounded.Title, contentDescription = "Heading")
                }
                IconButton(onClick = { appendLine("• ") }) {
                    Icon(Icons.Rounded.FormatListBulleted, contentDescription = "Bullet")
                }
                IconButton(onClick = { appendLine("- [ ] ") }) {
                    Icon(Icons.Rounded.CheckBox, contentDescription = "Checklist")
                }
            }
        }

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
                onClick = {
                    appendLine("- [ ] ", newChecklistItem.trim())
                    newChecklistItem = ""
                },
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
            label = { Text(if (isAr) "المحتوى (**عريض**، ==تمييز==، - [ ] قائمة)" else "Body (**bold**, ==highlight==, - [ ] checklist)") },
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

        ThemePresetStrip(
            title = if (isAr) "ثيم هذه الملاحظة" else "Card Theme",
            selected = chosenTheme,
            isAr = isAr,
            isDark = isDark,
            onSelect = { chosenTheme = it }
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