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


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NoteEditorBottomSheet(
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
