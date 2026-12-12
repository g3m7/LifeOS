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


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FolderChip(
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
internal fun FolderNameDialog(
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
internal fun FolderPickerSheet(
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
