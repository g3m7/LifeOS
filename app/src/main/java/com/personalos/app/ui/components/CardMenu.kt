package com.personalos.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalos.app.ui.TrashItemKind
import java.util.concurrent.TimeUnit

/** Confirmation shown before anything is moved to the trash. */
@Composable
fun ConfirmDeleteDialog(
    isAr: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "نقل إلى سلة المهملات؟" else "Move to Trash?") },
        text = {
            Text(
                if (isAr) "تقدر تستعيده من سلة المهملات خلال 30 يوم."
                else "You can restore it from the Trash within 30 days."
            )
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(
                    text = if (isAr) "نقل للسلة" else "Move to Trash",
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") }
        }
    )
}

/** The single ⋮ menu used on every card: optional Edit + Delete (with confirmation). */
@Composable
fun CardOverflowMenu(
    isAr: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    notify: NotifySource? = null,
    extraItems: @Composable (close: () -> Unit) -> Unit = {}
) {
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val sendNotify = LocalSendToNotifications.current
    Box(modifier = modifier) {
        IconButton(onClick = { open = true }, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = if (isAr) "المزيد" else "More",
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onEdit != null) {
                DropdownMenuItem(
                    text = { Text(if (isAr) "تعديل" else "Edit") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = { open = false; onEdit() }
                )
            }
            if (notify != null) {
                DropdownMenuItem(
                    text = { Text(if (isAr) "إرسال لمركز الإشعارات" else "Send to Notification Center") },
                    leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                    onClick = { open = false; sendNotify(notify) }
                )
            }
            extraItems { open = false }
            DropdownMenuItem(
                text = { Text(if (isAr) "نقل إلى السلة" else "Move to Trash", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = { open = false; confirm = true }
            )
        }
    }
    if (confirm) {
        ConfirmDeleteDialog(isAr = isAr, onConfirm = onDelete, onDismiss = { confirm = false })
    }
}

/** Header ⋮ menu: opens the trash, filtered to this section's item kinds (null = everything). */
@Composable
fun HeaderTrashMenu(isAr: Boolean, kinds: Set<TrashItemKind>?) {
    val trash = LocalTrash.current ?: return
    var open by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    val count = trash.items.count { kinds == null || it.kind in kinds }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = if (isAr) "المزيد" else "More",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (isAr) "سلة المهملات ($count)" else "Trash ($count)"
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                onClick = { open = false; sheet = true }
            )
        }
    }
    if (sheet) {
        TrashSheet(isAr = isAr, kinds = kinds, onDismiss = { sheet = false })
    }
}

private fun sectionLabel(kind: TrashItemKind, isAr: Boolean): String = when (kind) {
    TrashItemKind.TASK -> if (isAr) "المهام" else "Tasks"
    TrashItemKind.PROJECT -> if (isAr) "المشاريع" else "Projects"
    TrashItemKind.EVENT -> if (isAr) "الجدول" else "Schedule"
    TrashItemKind.GOAL -> if (isAr) "الأهداف" else "Goals"
    TrashItemKind.HABIT -> if (isAr) "العادات" else "Habits"
    TrashItemKind.NOTE -> if (isAr) "الملاحظات" else "Notes"
    TrashItemKind.RESOURCE -> if (isAr) "المصادر" else "Resources"
    TrashItemKind.WALLET_ACCOUNT -> if (isAr) "حسابات المحفظة" else "Wallet accounts"
    TrashItemKind.WALLET_TX -> if (isAr) "معاملات المحفظة" else "Wallet transactions"
    TrashItemKind.WALLET_DEBT -> if (isAr) "ديون المحفظة" else "Wallet debts"
    TrashItemKind.WALLET_BILL -> if (isAr) "فواتير المحفظة" else "Wallet bills"
    TrashItemKind.REMINDER -> if (isAr) "التنبيهات" else "Reminders"
}

/** Trash list with restore. "Empty trash" (permanent) only appears when [kinds] is null. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashSheet(
    isAr: Boolean,
    kinds: Set<TrashItemKind>?,
    onDismiss: () -> Unit
) {
    val trash = LocalTrash.current ?: return
    val shown = trash.items.filter { kinds == null || it.kind in kinds }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmForever by remember { mutableStateOf<com.personalos.app.ui.TrashItemUi?>(null) }
    val now = System.currentTimeMillis()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isAr) "سلة المهملات" else "Trash",
                    style = MaterialTheme.typography.titleLarge
                )
                if (kinds == null && shown.isNotEmpty()) {
                    TextButton(onClick = { confirmEmpty = true }) {
                        Icon(
                            Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (isAr) "  إفراغ" else "  Empty",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Text(
                text = if (isAr) "العناصر بتتمسح نهائياً بعد 30 يوم." else "Items are deleted permanently after 30 days.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (shown.isEmpty()) {
                Text(
                    text = if (isAr) "السلة فاضية." else "Trash is empty.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn {
                    items(shown, key = { "${it.kind}_${it.id}" }) { item ->
                        val daysLeft = (30L - TimeUnit.MILLISECONDS.toDays(now - item.deletedAtEpochMillis))
                            .coerceIn(0L, 30L)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title.ifBlank { if (isAr) "بدون عنوان" else "Untitled" },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sectionLabel(item.kind, isAr) + " · " +
                                        (if (isAr) "باقي $daysLeft يوم" else "$daysLeft days left"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { trash.restore(item.kind, item.id) }) {
                                Text(if (isAr) "استعادة" else "Restore")
                            }
                            IconButton(onClick = { confirmForever = item }) {
                                Icon(
                                    Icons.Rounded.DeleteForever,
                                    contentDescription = if (isAr) "حذف نهائي" else "Delete forever",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    confirmForever?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmForever = null },
            title = { Text(if (isAr) "حذف نهائي؟" else "Delete permanently?") },
            text = {
                Text(
                    if (isAr) "\"${target.title}\" هيتمسح نهائياً ومش هتقدر ترجعه."
                    else "\"${target.title}\" will be deleted permanently and cannot be restored."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmForever = null; trash.deleteForever(target.kind, target.id) }) {
                    Text(if (isAr) "حذف نهائي" else "Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmForever = null }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(if (isAr) "إفراغ السلة نهائياً؟" else "Empty Trash permanently?") },
            text = {
                Text(
                    if (isAr) "كل العناصر هتتمسح ومش هتقدر ترجعها."
                    else "Everything in the trash will be deleted and cannot be restored."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmEmpty = false; trash.emptyAll() }) {
                    Text(if (isAr) "إفراغ" else "Empty", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        )
    }
}


/** First (and only) category stored in the legacy comma-separated column. */
fun categoryOf(csv: String): String = csv.substringBefore(',').trim()

/** One category per item: a text field plus tap-to-fill suggestions of categories already in use. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CategoryField(
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    isAr: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.replace(",", "")) },
            label = { Text(if (isAr) "التصنيف" else "Category") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val shown = suggestions.filter { it.isNotBlank() && !it.equals(value.trim(), ignoreCase = true) }.take(8)
        if (shown.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                shown.forEach { cat ->
                    androidx.compose.material3.AssistChip(onClick = { onValueChange(cat) }, label = { Text(cat) })
                }
            }
        }
    }
}
