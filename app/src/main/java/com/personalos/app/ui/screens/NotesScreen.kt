package com.personalos.app.ui.screens

import com.personalos.app.ui.components.SwipeActionBox
import com.personalos.app.ui.components.LocalShowUndo
import com.personalos.app.ui.components.rememberFabVisible
import com.personalos.app.ui.components.AppFab
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.data.local.NoteFolderEntity
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.features.AttachmentThumb
import com.personalos.app.ui.features.NoteAttachment
import com.personalos.app.ui.features.NoteAttachments
import com.personalos.app.ui.features.VaultSetupDialog
import com.personalos.app.ui.features.VaultUnlockDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.runtime.saveable.rememberSaveable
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: MainViewModel,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isAr = language == AppLanguage.ARABIC
    val isDark = LocalIsDarkTheme.current
    val prefsStore = LocalPreferencesStore.current
    val showUndo = LocalShowUndo.current
    val settings = LocalUserSettings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val fabVisible = rememberFabVisible(listState)

    val state by viewModel.notesUiState.collectAsStateWithLifecycle()
    val folders by viewModel.noteFoldersFlow.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showPageThemePicker by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var itemThemeTarget by remember { mutableStateOf<NoteEntity?>(null) }
    var folderFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var gridMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var folderDialogFor by remember { mutableStateOf<NoteFolderEntity?>(null) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var folderMenuFor by remember { mutableStateOf<String?>(null) }
    var moveTargetIds by remember { mutableStateOf<Set<String>?>(null) }
    var showSetup by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val selectionMode = selectedIds.isNotEmpty()
    val hasVault = settings.vaultLockType.isNotBlank() && settings.vaultHash.isNotBlank()
    val folderById = remember(folders) { folders.associateBy { it.id } }
    val noteTrashItems = remember(settings.trashItems) { settings.trashItems.filter { it.type == "NOTE" } }

    fun isLockedNote(n: NoteEntity): Boolean =
        hasVault && (n.isLocked || (n.folderId?.let { folderById[it]?.isLocked } == true))

    fun isHidden(n: NoteEntity): Boolean = isLockedNote(n) && !vaultUnlocked

    /** Runs [action] once the vault is set up and unlocked (asks for the pattern/password if needed). */
    fun requireVault(action: () -> Unit) {
        when {
            !hasVault -> {
                pendingAction = action
                showSetup = true
            }
            vaultUnlocked -> action()
            else -> {
                pendingAction = action
                showUnlock = true
            }
        }
    }

    BackHandler(enabled = selectionMode) { selectedIds = emptySet() }

    val displayedNotes = remember(state.notes, searchQuery, folderFilter, vaultUnlocked, hasVault, folderById) {
        val q = searchQuery.trim()
        state.notes
            .filter { folderFilter == null || it.folderId == folderFilter }
            .filter { note ->
                if (q.isEmpty()) {
                    true
                } else {
                    val hidden = isHidden(note)
                    note.title.contains(q, ignoreCase = true) ||
                        note.tagsCsv.contains(q, ignoreCase = true) ||
                        (!hidden && note.body.contains(q, ignoreCase = true))
                }
            }
    }

    val currentFolder = folderFilter?.let { folderById[it] }
    val folderGate = currentFolder != null && currentFolder.isLocked && hasVault && !vaultUnlocked

    fun openNote(note: NoteEntity) {
        val open = {
            editingNote = note
            showSheet = true
        }
        if (isHidden(note)) requireVault(open) else open()
    }

    fun toggleSelect(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun shareNote(note: NoteEntity) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, note.title + "\n\n" + note.body)
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun deleteNotes(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        val recIds = notes.map { "note_${it.id}_${System.currentTimeMillis()}_${it.id.take(4)}" }
        scope.launch {
            notes.forEachIndexed { i, note ->
                prefsStore.moveToTrash(
                    TrashedItemRecord(
                        id = recIds[i],
                        type = "NOTE",
                        title = note.title,
                        body = note.body,
                        tagsCsv = note.tagsCsv,
                        extraMeta = note.isPinned.toString(),
                        deletedAtEpochMillis = System.currentTimeMillis()
                    )
                )
            }
        }
        viewModel.trashNotes(notes.map { it.id })
        showUndo(
            if (isAr) "تم حذف ${notes.size} ملاحظة" else "Deleted ${notes.size} note(s)",
            if (isAr) "تراجع" else "Undo"
        ) {
            viewModel.restoreNotes(notes.map { it.id })
            scope.launch { recIds.forEach { prefsStore.removeFromTrash(it) } }
        }
    }

    val selectedNotes = remember(selectedIds, state.notes) { state.notes.filter { it.id in selectedIds } }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (selectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = if (isAr) "إلغاء التحديد" else "Clear selection")
                    }
                    Text(
                        text = if (isAr) "${BidiUtils.isolateLtr("${selectedIds.size}")} محدد" else "${selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { selectedIds = displayedNotes.map { it.id }.toSet() }) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = if (isAr) "تحديد الكل" else "Select all")
                    }
                    IconButton(onClick = {
                        viewModel.setNotesPinned(selectedIds, selectedNotes.any { !it.isPinned })
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Rounded.PushPin, contentDescription = if (isAr) "تثبيت" else "Pin")
                    }
                    IconButton(onClick = {
                        val ids = selectedIds
                        val lockIt = selectedNotes.any { !it.isLocked }
                        requireVault {
                            viewModel.setNotesLocked(ids, lockIt)
                            selectedIds = emptySet()
                        }
                    }) {
                        val allLocked = selectedNotes.isNotEmpty() && selectedNotes.all { it.isLocked }
                        Icon(
                            if (allLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (isAr) "قفل" else "Lock"
                        )
                    }
                    IconButton(onClick = { moveTargetIds = selectedIds }) {
                        Icon(Icons.Rounded.Folder, contentDescription = if (isAr) "نقل إلى مجلد" else "Move to folder")
                    }
                    IconButton(onClick = {
                        val list = selectedNotes
                        selectedIds = emptySet()
                        deleteNotes(list)
                    }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = if (isAr) "حذف" else "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        ScreenTopHeader(
                            title = if (isAr) "الملاحظات" else "Notes",
                            subtitle = if (isAr) {
                                "${BidiUtils.isolateLtr("${state.totalNotesCount}")} ملاحظة • ${BidiUtils.isolateLtr("${folders.size}")} مجلد"
                            } else {
                                "${state.totalNotesCount} notes • ${folders.size} folders"
                            }
                        )
                    }
                    Row(modifier = Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = { gridMode = !gridMode }) {
                            Icon(
                                imageVector = if (gridMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = if (isAr) "تبديل العرض" else "Toggle view",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showPageThemePicker = !showPageThemePicker }) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = if (isAr) "ثيم الصفحة" else "Page Theme",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        BadgedBox(badge = { if (noteTrashItems.isNotEmpty()) Badge { Text("${noteTrashItems.size}") } }) {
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
            }

            if (showPageThemePicker) {
                ThemePresetStrip(
                    title = if (isAr) "ثيم صفحة الملاحظات (12 ثيم)" else "Notes Page Theme (12 Presets)",
                    selected = settings.pageThemes["NOTES"] ?: CardThemePreset.DEFAULT,
                    isAr = isAr,
                    isDark = isDark,
                    onSelect = { preset -> scope.launch { prefsStore.setPageTheme("NOTES", preset) } },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Folder tabs
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "folder_all") {
                    FolderChip(
                        label = if (isAr) "الكل" else "All",
                        selected = folderFilter == null,
                        locked = false,
                        onClick = { folderFilter = null }
                    )
                }
                items(folders, key = { "folder_${it.id}" }) { folder ->
                    Box {
                        FolderChip(
                            label = folder.name,
                            selected = folderFilter == folder.id,
                            locked = folder.isLocked && hasVault,
                            onClick = { folderFilter = folder.id },
                            onLongClick = { folderMenuFor = folder.id }
                        )
                        DropdownMenu(
                            expanded = folderMenuFor == folder.id,
                            onDismissRequest = { folderMenuFor = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isAr) "إعادة تسمية" else "Rename") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    folderMenuFor = null
                                    folderDialogFor = folder
                                    showFolderDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (folder.isLocked) {
                                            if (isAr) "إلغاء قفل المجلد" else "Unlock folder"
                                        } else {
                                            if (isAr) "قفل المجلد" else "Lock folder"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(if (folder.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null)
                                },
                                onClick = {
                                    folderMenuFor = null
                                    requireVault { viewModel.setNoteFolderLocked(folder, !folder.isLocked) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isAr) "حذف المجلد (الملاحظات تبقى)" else "Delete folder (notes stay)") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    folderMenuFor = null
                                    if (folderFilter == folder.id) folderFilter = null
                                    viewModel.deleteNoteFolder(folder)
                                }
                            )
                        }
                    }
                }
                item(key = "folder_add") {
                    FolderChip(
                        label = if (isAr) "مجلد جديد" else "New folder",
                        selected = false,
                        locked = false,
                        icon = Icons.Rounded.CreateNewFolder,
                        onClick = {
                            folderDialogFor = null
                            showFolderDialog = true
                        }
                    )
                }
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
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = if (isAr) "مسح البحث" else "Clear search")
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
                    onSelect = viewModel::setNoteFilter
                )

                if (state.availableTags.isNotEmpty()) {
                    FilterChipRow(
                        items = listOf<String?>(null) + state.availableTags,
                        selected = state.selectedTag,
                        labelFor = { tag -> tag?.let { BidiUtils.formatTag(it) } ?: if (isAr) "كل الوسوم" else "All tags" },
                        onSelect = viewModel::setNoteTagFilter
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when {
                folderGate -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isAr) "هذا المجلد مقفول" else "This folder is locked",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { requireVault { } }) {
                            Text(if (isAr) "فتح القفل" else "Unlock")
                        }
                    }
                }

                displayedNotes.isEmpty() -> {
                    val hasActiveSearchOrFilter = searchQuery.isNotBlank() ||
                        state.filter != NoteFilterKind.ALL ||
                        state.selectedTag != null
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = rememberScreenListPadding(hasFab = true)
                    ) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Description,
                                title = if (hasActiveSearchOrFilter) {
                                    if (isAr) "لا توجد نتائج مطابقة" else "No Matching Notes"
                                } else if (folderFilter != null) {
                                    if (isAr) "المجلد فارغ" else "This folder is empty"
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
                                        viewModel.setNoteFilter(NoteFilterKind.ALL)
                                        viewModel.setNoteTagFilter(null)
                                    } else {
                                        editingNote = null
                                        showSheet = true
                                    }
                                }
                            )
                        }
                    }
                }

                gridMode -> {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = rememberScreenListPadding(hasFab = true),
                        verticalItemSpacing = 10.dp,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(count = displayedNotes.size, key = { displayedNotes[it].id }) { gridIndex ->
                            val note = displayedNotes[gridIndex]
                            NoteGridCard(
                                note = note,
                                resolvedPreset = settings.resolveThemeFor("NOTES", "note_${note.id}"),
                                isDark = isDark,
                                isAr = isAr,
                                hidden = isHidden(note),
                                locked = isLockedNote(note),
                                selected = note.id in selectedIds,
                                onClick = { if (selectionMode) toggleSelect(note.id) else openNote(note) },
                                onLongClick = { toggleSelect(note.id) }
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = rememberScreenListPadding(hasFab = true),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(displayedNotes, key = { it.id }) { note ->
                            val hidden = isHidden(note)
                            SwipeActionBox(
                                onSwipeRight = if (selectionMode) null else ({ onTogglePinSwipe(viewModel, note) }),
                                onSwipeLeft = if (selectionMode) null else ({ deleteNotes(listOf(note)) })
                            ) {
                                NoteAccentCard(
                                    note = note,
                                    resolvedPreset = settings.resolveThemeFor("NOTES", "note_${note.id}"),
                                    isDark = isDark,
                                    isAr = isAr,
                                    hidden = hidden,
                                    locked = isLockedNote(note),
                                    selected = note.id in selectedIds,
                                    selectionMode = selectionMode,
                                    folderName = if (folderFilter == null) note.folderId?.let { folderById[it]?.name } else null,
                                    onTogglePin = { viewModel.toggleNotePinned(note) },
                                    onPickTheme = { itemThemeTarget = note },
                                    onToggleLine = { idx -> viewModel.toggleNoteChecklistLine(note, idx) },
                                    onClick = { if (selectionMode) toggleSelect(note.id) else openNote(note) },
                                    onLongClick = { toggleSelect(note.id) },
                                    onToggleLock = {
                                        requireVault { viewModel.setNotesLocked(listOf(note.id), !note.isLocked) }
                                    },
                                    onMoveToFolder = { moveTargetIds = setOf(note.id) },
                                    onShare = { shareNote(note) },
                                    onToTask = { viewModel.convertNoteToTask(note, isAr) },
                                    onToReminder = { viewModel.convertNoteToReminder(note, isAr) },
                                    onDelete = { deleteNotes(listOf(note)) }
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
            visible = fabVisible && !selectionMode,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }

    if (showSheet) {
        val currentItemPreset = editingNote?.let { settings.itemThemes["note_${it.id}"] } ?: CardThemePreset.DEFAULT
        NoteEditorBottomSheet(
            existing = editingNote,
            initialTheme = currentItemPreset,
            initialFolderId = editingNote?.folderId ?: folderFilter,
            folders = folders,
            hasVault = hasVault,
            isAr = isAr,
            isDark = isDark,
            requireVault = { action -> requireVault(action) },
            onDismiss = { showSheet = false },
            onSave = { title, body, tags, pinned, chosenTheme, folderId, locked, attachmentsJson ->
                editingNote?.let { existing ->
                    scope.launch { prefsStore.setItemTheme("note_${existing.id}", chosenTheme) }
                }
                viewModel.saveNote(
                    existing = editingNote,
                    title = title,
                    body = body,
                    tagsCsv = tags,
                    isPinned = pinned,
                    folderId = folderId,
                    isLocked = locked,
                    attachmentsJson = attachmentsJson
                )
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
                viewModel.saveNote(null, rec.title, rec.body, rec.tagsCsv, rec.extraMeta.toBooleanStrictOrNull() ?: false)
                scope.launch { prefsStore.removeFromTrash(rec.id) }
            },
            onDeleteForever = { rec -> scope.launch { prefsStore.removeFromTrash(rec.id) } },
            onDismiss = { showTrashSheet = false }
        )
    }

    if (showFolderDialog) {
        FolderNameDialog(
            isAr = isAr,
            initial = folderDialogFor?.name ?: "",
            isRename = folderDialogFor != null,
            onSave = { name ->
                viewModel.saveNoteFolder(folderDialogFor, name)
                showFolderDialog = false
            },
            onDismiss = { showFolderDialog = false }
        )
    }

    moveTargetIds?.let { ids ->
        FolderPickerSheet(
            isAr = isAr,
            folders = folders,
            onPick = { folderId ->
                viewModel.moveNotesToFolder(ids, folderId)
                moveTargetIds = null
                selectedIds = emptySet()
            },
            onNewFolder = {
                moveTargetIds = null
                folderDialogFor = null
                showFolderDialog = true
            },
            onDismiss = { moveTargetIds = null }
        )
    }

    if (showSetup) {
        VaultSetupDialog(
            isAr = isAr,
            onSave = { type, secret -> viewModel.setVaultCredential(type, secret) },
            onDone = {
                showSetup = false
                pendingAction?.invoke()
                pendingAction = null
            },
            onDismiss = {
                showSetup = false
                pendingAction = null
            }
        )
    }

    if (showUnlock) {
        VaultUnlockDialog(
            isAr = isAr,
            lockType = settings.vaultLockType,
            onSubmit = { viewModel.unlockVault(it) },
            onSuccess = {
                showUnlock = false
                pendingAction?.invoke()
                pendingAction = null
            },
            onDismiss = {
                showUnlock = false
                pendingAction = null
            }
        )
    }
}

private fun onTogglePinSwipe(viewModel: MainViewModel, note: NoteEntity) {
    viewModel.toggleNotePinned(note)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChip(
    label: String,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onLongClick: (() -> Unit)? = null
) {
    Surface(
        shape = PillShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .clip(PillShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (locked) Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun FolderNameDialog(
    isAr: Boolean,
    initial: String,
    isRename: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isRename) {
                    if (isAr) "إعادة تسمية المجلد" else "Rename folder"
                } else {
                    if (isAr) "مجلد جديد" else "New folder"
                }
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (isAr) "اسم المجلد" else "Folder name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(if (isAr) "حفظ" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderPickerSheet(
    isAr: Boolean,
    folders: List<NoteFolderEntity>,
    onPick: (String?) -> Unit,
    onNewFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (isAr) "نقل إلى مجلد" else "Move to folder",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            ListItem(
                headlineContent = { Text(if (isAr) "بدون مجلد" else "No folder") },
                leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                modifier = Modifier.clickable { onPick(null) }
            )
            folders.forEach { folder ->
                ListItem(
                    headlineContent = { Text(folder.name) },
                    leadingContent = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                    trailingContent = {
                        if (folder.isLocked) Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.clickable { onPick(folder.id) }
                )
            }
            ListItem(
                headlineContent = { Text(if (isAr) "مجلد جديد..." else "New folder...") },
                leadingContent = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                modifier = Modifier.clickable { onNewFolder() }
            )
            Spacer(Modifier.height(16.dp))
        }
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

@Composable
private fun rememberNoteColors(note: NoteEntity, preset: CardThemePreset, isDark: Boolean): Triple<Color, Color, Color> {
    val semantic = MaterialTheme.semanticColors
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    return remember(note.id, note.isPinned, preset, isDark, surface, surfaceVariant, semantic, primaryColor, outlineVariant) {
        preset.resolveColors(isDark) ?: when {
            note.isPinned -> Triple(semantic.cardGradientStart, semantic.cardGradientEnd, primaryColor.copy(alpha = 0.35f))
            else -> when (abs(note.id.hashCode()) % 4) {
                0 -> Triple(semantic.infoContainer.copy(alpha = 0.32f), surface, outlineVariant)
                1 -> Triple(semantic.successContainer.copy(alpha = 0.28f), surface, outlineVariant)
                2 -> Triple(semantic.warningContainer.copy(alpha = 0.28f), surface, outlineVariant)
                else -> Triple(surface, surfaceVariant.copy(alpha = 0.65f), outlineVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteAccentCard(
    note: NoteEntity,
    resolvedPreset: CardThemePreset,
    isDark: Boolean,
    isAr: Boolean,
    hidden: Boolean,
    locked: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    folderName: String?,
    onTogglePin: () -> Unit,
    onPickTheme: () -> Unit,
    onToggleLine: (Int) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleLock: () -> Unit,
    onMoveToFolder: () -> Unit,
    onShare: () -> Unit,
    onToTask: () -> Unit,
    onToReminder: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val surface = MaterialTheme.colorScheme.surface
    val (startColor, endColor, borderColor) = rememberNoteColors(note, resolvedPreset, isDark)

    val lines = remember(note.body) { note.body.lines() }
    val attachmentCount = remember(note.attachmentsJson) { NoteAttachments.parse(note.attachmentsJson).size }
    val checklistStats = remember(lines) {
        var total = 0
        var done = 0
        lines.forEach { raw ->
            val trimmed = raw.trimStart()
            when {
                trimmed.startsWith("- [x] ") || trimmed.startsWith("[x] ") -> { total++; done++ }
                trimmed.startsWith("- [ ] ") || trimmed.startsWith("[ ] ") -> total++
            }
        }
        done to total
    }

    val highlightBg = semantic.warningContainer.copy(alpha = 0.85f)
    val highlightFg = semantic.onWarningContainer

    AccentGradientCard(
        startColor = startColor,
        endColor = endColor,
        borderColor = if (selected) MaterialTheme.colorScheme.primary else borderColor,
        onClick = onClick,
        onLongClick = onLongClick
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
                if (locked) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!hidden && checklistStats.second > 0) {
                    Surface(
                        shape = PillShape,
                        color = if (checklistStats.first == checklistStats.second) semantic.successContainer else surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = BidiUtils.isolateLtr("${checklistStats.first}/${checklistStats.second}"),
                            style = TabularTextStyles.compactNumeric,
                            color = if (checklistStats.first == checklistStats.second) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (selectionMode) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isAr) "تثبيت" else "Pin",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                onClick = { menuOpen = false; onPickTheme() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (note.isLocked) (if (isAr) "إلغاء القفل" else "Remove lock") else (if (isAr) "قفل الملاحظة" else "Lock note")) },
                                leadingIcon = { Icon(if (note.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null) },
                                onClick = { menuOpen = false; onToggleLock() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isAr) "نقل إلى مجلد" else "Move to folder") },
                                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                onClick = { menuOpen = false; onMoveToFolder() }
                            )
                            if (!hidden) {
                                DropdownMenuItem(
                                    text = { Text(if (isAr) "مشاركة" else "Share") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = { menuOpen = false; onShare() }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isAr) "تحويل إلى مهمة" else "Make a task") },
                                    leadingIcon = { Icon(Icons.Rounded.TaskAlt, contentDescription = null) },
                                    onClick = { menuOpen = false; onToTask() }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isAr) "تنبيه غداً 9 ص" else "Remind me tomorrow 9:00") },
                                    leadingIcon = { Icon(Icons.Rounded.Alarm, contentDescription = null) },
                                    onClick = { menuOpen = false; onToReminder() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (isAr) "نقل للسلة" else "Move to trash") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = { menuOpen = false; onDelete() }
                            )
                        }
                    }
                }
            }
        }

        if (hidden) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (isAr) "المحتوى مقفول، اضغط للفتح" else "Locked — tap to unlock",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (note.body.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                lines.forEachIndexed { idx, raw ->
                    val trimmed = raw.trimStart()
                    val isUnchecked = trimmed.startsWith("- [ ] ") || trimmed.startsWith("[ ] ")
                    val isChecked = trimmed.startsWith("- [x] ") || trimmed.startsWith("[x] ")

                    if (isUnchecked || isChecked) {
                        val label = trimmed.removePrefix("- [ ] ").removePrefix("- [x] ").removePrefix("[ ] ").removePrefix("[x] ")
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
                    } else if (trimmed == "---") {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    } else if (trimmed.startsWith("> ")) {
                        Text(
                            text = parseRichInlineText(trimmed.removePrefix("> "), highlightBg, highlightFg),
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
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
                if (folderName != null) {
                    Surface(shape = PillShape, color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(folderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
                if (attachmentCount > 0) {
                    Surface(shape = PillShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(12.dp))
                            Text(BidiUtils.isolateLtr("$attachmentCount"), style = TabularTextStyles.compactNumeric)
                        }
                    }
                }
                note.tagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                    Surface(shape = PillShape, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)) {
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

@Composable
private fun NoteGridCard(
    note: NoteEntity,
    resolvedPreset: CardThemePreset,
    isDark: Boolean,
    isAr: Boolean,
    hidden: Boolean,
    locked: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val (startColor, endColor, borderColor) = rememberNoteColors(note, resolvedPreset, isDark)
    val preview = remember(note.body) {
        note.body.lines()
            .map {
                it.trim().removePrefix("- [ ] ").removePrefix("- [x] ").removePrefix("[ ] ").removePrefix("[x] ")
                    .removePrefix("# ").removePrefix("> ").replace("**", "").replace("==", "").replace("~~", "")
            }
            .filter { it.isNotBlank() && it != "---" }
            .joinToString("\n")
    }
    val attachmentCount = remember(note.attachmentsJson) { NoteAttachments.parse(note.attachmentsJson).size }

    AccentGradientCard(
        startColor = startColor,
        endColor = endColor,
        borderColor = if (selected) MaterialTheme.colorScheme.primary else borderColor,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            } else if (locked) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            } else if (note.isPinned) {
                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
        }
        if (hidden) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isAr) "مقفولة" else "Locked",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (preview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = BidiUtils.formatFriendlyDate(note.updatedAtEpochMillis, isAr),
                style = TabularTextStyles.compactNumeric,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (attachmentCount > 0) {
                Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun parseRichInlineText(
    text: String,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|==[^=]+==|~~[^~]+~~|\*[^*]+\*)""")
    var lastIdx = 0
    for (match in tokenRegex.findAll(text)) {
        if (match.range.first > lastIdx) {
            append(text.substring(lastIdx, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(token.removeSurrounding("**")) }
            }
            token.startsWith("==") && token.endsWith("==") -> {
                withStyle(SpanStyle(background = highlightBg, color = highlightFg, fontWeight = FontWeight.Medium)) {
                    append(token.removeSurrounding("=="))
                }
            }
            token.startsWith("~~") && token.endsWith("~~") -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(token.removeSurrounding("~~")) }
            }
            token.startsWith("*") && token.endsWith("*") -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(token.removeSurrounding("*")) }
            }
            else -> append(token)
        }
        lastIdx = match.range.last + 1
    }
    if (lastIdx < text.length) {
        append(text.substring(lastIdx))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteEditorBottomSheet(
    existing: NoteEntity?,
    initialTheme: CardThemePreset,
    initialFolderId: String?,
    folders: List<NoteFolderEntity>,
    hasVault: Boolean,
    isAr: Boolean,
    isDark: Boolean,
    requireVault: (() -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, CardThemePreset, String?, Boolean, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var bodyValue by remember(existing) { mutableStateOf(TextFieldValue(existing?.body ?: "")) }
    var newChecklistItem by remember { mutableStateOf("") }
    var tagsCsv by remember(existing) { mutableStateOf(existing?.tagsCsv ?: "") }
    var isPinned by remember(existing) { mutableStateOf(existing?.isPinned ?: false) }
    var chosenTheme by remember(existing, initialTheme) { mutableStateOf(initialTheme) }
    var folderId by remember(existing) { mutableStateOf(initialFolderId) }
    var locked by remember(existing) { mutableStateOf(existing?.isLocked ?: false) }
    val originalAttachments = remember(existing) { NoteAttachments.parse(existing?.attachmentsJson ?: "[]") }
    var attachments by remember(existing) { mutableStateOf(originalAttachments) }
    val addedThisSession = remember { mutableStateListOf<NoteAttachment>() }
    var pendingCamera by remember { mutableStateOf<NoteAttachment?>(null) }

    val pickDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val added = withContext(Dispatchers.IO) { NoteAttachments.importFromUri(context, uri) }
                if (added != null) {
                    attachments = attachments + added
                    addedThisSession.add(added)
                }
            }
        }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = pendingCamera
        if (p != null) {
            if (ok) {
                attachments = attachments + p
                addedThisSession.add(p)
            } else {
                NoteAttachments.delete(context, p)
            }
        }
        pendingCamera = null
    }

    fun wrap(marker: String, sample: String) {
        val text = bodyValue.text
        val start = bodyValue.selection.min
        val end = bodyValue.selection.max
        bodyValue = if (start == end) {
            TextFieldValue(
                text.substring(0, start) + marker + sample + marker + text.substring(end),
                TextRange(start + marker.length, start + marker.length + sample.length)
            )
        } else {
            TextFieldValue(
                text.substring(0, start) + marker + text.substring(start, end) + marker + text.substring(end),
                TextRange(start + marker.length, end + marker.length)
            )
        }
    }

    fun linePrefix(prefix: String) {
        val text = bodyValue.text
        val pos = bodyValue.selection.min
        val lineStart = if (pos == 0) 0 else text.lastIndexOf('\n', pos - 1) + 1
        bodyValue = if (text.startsWith(prefix, lineStart)) {
            TextFieldValue(text.removeRange(lineStart, lineStart + prefix.length), TextRange((pos - prefix.length).coerceAtLeast(lineStart)))
        } else {
            TextFieldValue(text.substring(0, lineStart) + prefix + text.substring(lineStart), TextRange(pos + prefix.length))
        }
    }

    fun insertAtCursor(snippet: String) {
        val text = bodyValue.text
        val pos = bodyValue.selection.max
        bodyValue = TextFieldValue(text.substring(0, pos) + snippet + text.substring(pos), TextRange(pos + snippet.length))
    }

    fun appendChecklistLine(content: String) {
        val t = bodyValue.text
        val line = "- [ ] $content"
        val newText = if (t.isBlank()) line else "${t.trimEnd()}\n$line"
        bodyValue = TextFieldValue(newText, TextRange(newText.length))
    }

    val dismissAndCleanup = {
        addedThisSession.forEach { NoteAttachments.delete(context, it) }
        onDismiss()
    }

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "ملاحظة جديدة" else "New Note"
        } else {
            if (isAr) "تعديل الملاحظة" else "Edit Note"
        },
        saveLabel = if (isAr) "حفظ الملاحظة" else "Save Note",
        saveEnabled = title.isNotBlank() || bodyValue.text.isNotBlank(),
        onDismiss = dismissAndCleanup,
        onSave = {
            originalAttachments.filter { it !in attachments }.forEach { NoteAttachments.delete(context, it) }
            onSave(title, bodyValue.text, tagsCsv, isPinned, chosenTheme, folderId, locked, NoteAttachments.toJson(attachments))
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

        // Formatting toolbar: acts on the selection / cursor position
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { wrap("**", if (isAr) "عريض" else "bold") }) { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold") }
                IconButton(onClick = { wrap("*", if (isAr) "مائل" else "italic") }) { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic") }
                IconButton(onClick = { wrap("~~", if (isAr) "مشطوب" else "strike") }) { Icon(Icons.Rounded.FormatStrikethrough, contentDescription = "Strikethrough") }
                IconButton(onClick = { wrap("==", if (isAr) "تمييز" else "highlight") }) { Icon(Icons.Rounded.Highlight, contentDescription = "Highlight") }
                IconButton(onClick = { linePrefix("# ") }) { Icon(Icons.Rounded.Title, contentDescription = "Heading") }
                IconButton(onClick = { linePrefix("• ") }) { Icon(Icons.Rounded.FormatListBulleted, contentDescription = "Bullet") }
                IconButton(onClick = { linePrefix("1. ") }) { Icon(Icons.Rounded.FormatListNumbered, contentDescription = "Numbered") }
                IconButton(onClick = { linePrefix("> ") }) { Icon(Icons.Rounded.FormatQuote, contentDescription = "Quote") }
                IconButton(onClick = { linePrefix("- [ ] ") }) { Icon(Icons.Rounded.CheckBox, contentDescription = "Checklist") }
                IconButton(onClick = { insertAtCursor("\n---\n") }) { Icon(Icons.Rounded.HorizontalRule, contentDescription = "Divider") }
            }
        }

        OutlinedTextField(
            value = bodyValue,
            onValueChange = { bodyValue = it },
            label = { Text(if (isAr) "المحتوى" else "Body") },
            shape = MaterialTheme.shapes.small,
            minLines = 5,
            maxLines = 10,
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
                onClick = {
                    if (newChecklistItem.isNotBlank()) {
                        appendChecklistLine(newChecklistItem.trim())
                        newChecklistItem = ""
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.PlaylistAdd, contentDescription = if (isAr) "إضافة عنصر" else "Add checklist item")
            }
        }

        // Attachments
        Text(
            text = if (isAr) "المرفقات" else "Attachments",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pickDocument.launch(arrayOf("*/*")) }, shape = MaterialTheme.shapes.small) {
                Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isAr) "ملف" else "File")
            }
            OutlinedButton(onClick = { pickDocument.launch(arrayOf("image/*")) }, shape = MaterialTheme.shapes.small) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isAr) "صورة" else "Image")
            }
            OutlinedButton(
                onClick = {
                    val (target, uri) = NoteAttachments.newCameraTarget(context)
                    pendingCamera = target
                    takePicture.launch(uri)
                },
                shape = MaterialTheme.shapes.small
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isAr) "كاميرا" else "Camera")
            }
        }
        attachments.forEach { att ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { NoteAttachments.open(context, att) }
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (att.isImage) {
                        AttachmentThumb(context, att, 44.dp)
                    } else {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(32.dp))
                    }
                    Text(
                        text = att.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { attachments = attachments - att }) {
                        Icon(Icons.Rounded.Close, contentDescription = if (isAr) "إزالة" else "Remove")
                    }
                }
            }
        }

        OutlinedTextField(
            value = tagsCsv,
            onValueChange = { tagsCsv = it },
            label = { Text(if (isAr) "الوسوم (مفصولة بفاصلة)" else "Tags (comma-separated)") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Folder
        Text(
            text = if (isAr) "المجلد" else "Folder",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = folderId == null,
                onClick = { folderId = null },
                label = { Text(if (isAr) "بدون" else "None") }
            )
            folders.forEach { f ->
                FilterChip(
                    selected = folderId == f.id,
                    onClick = { folderId = f.id },
                    label = { Text(f.name) },
                    leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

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
                text = if (isAr) "قفل هذه الملاحظة" else "Lock this note",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = locked,
                onCheckedChange = { want ->
                    if (want) requireVault { locked = true } else locked = false
                }
            )
        }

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
