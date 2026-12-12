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
        viewModel.trashNotes(notes.map { it.id })
        showUndo(
            if (isAr) "تم حذف ${notes.size} ملاحظة" else "Deleted ${notes.size} note(s)",
            if (isAr) "تراجع" else "Undo"
        ) {
            viewModel.restoreNotes(notes.map { it.id })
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
                            showTrashMenu = true,
                            isAr = isAr,
                            trashKinds = setOf(com.personalos.app.ui.TrashItemKind.NOTE),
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
                            text = if (isAr) "ابحث في العناوين أو المحتوى..." else "Search notes, checklists, or #tags...",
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

internal fun onTogglePinSwipe(viewModel: MainViewModel, note: NoteEntity) {
    viewModel.toggleNotePinned(note)
}
