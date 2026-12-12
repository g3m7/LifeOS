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


@Composable
internal fun rememberNoteColors(note: NoteEntity, preset: CardThemePreset, isDark: Boolean): Triple<Color, Color, Color> {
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
internal fun NoteAccentCard(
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
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        com.personalos.app.ui.components.ConfirmDeleteDialog(isAr = isAr, onConfirm = onDelete, onDismiss = { confirmDelete = false })
    }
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
                    val sendNotify = com.personalos.app.ui.components.LocalSendToNotifications.current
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
                                DropdownMenuItem(
                                    text = { Text(if (isAr) "إرسال لمركز الإشعارات" else "Send to Notification Center") },
                                    leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                                    onClick = { menuOpen = false; sendNotify(com.personalos.app.ui.components.NotifySource("NOTE", note.id, note.title, null)) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (isAr) "نقل للسلة" else "Move to trash") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = { menuOpen = false; confirmDelete = true }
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
internal fun NoteGridCard(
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

internal fun parseRichInlineText(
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
