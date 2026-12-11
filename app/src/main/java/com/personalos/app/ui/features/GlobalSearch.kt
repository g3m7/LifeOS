package com.personalos.app.ui.features

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalos.app.ui.MainViewModel
import com.personalos.app.ui.navigation.Destination

private data class SearchHit(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val destination: Destination,
    val sectionIndex: Int
)

private val sectionLabelsEn = listOf("Tasks", "Notes", "Reminders", "Projects", "Schedule", "Library", "Goals", "Habits", "Wallet")
private val sectionLabelsAr = listOf("المهام", "الملاحظات", "التنبيهات", "المشاريع", "الجدول", "المصادر", "الأهداف", "العادات", "المحفظة")

private fun String.hasText(q: String): Boolean = this.contains(q, ignoreCase = true)

/** Full-screen search across tasks, notes, reminders, projects, schedule, library, goals, habits and wallet. */
@Composable
fun GlobalSearchOverlay(
    viewModel: MainViewModel,
    isAr: Boolean,
    onClose: () -> Unit,
    onOpen: (Destination) -> Unit
) {
    val tasks by viewModel.allTasksFlow.collectAsStateWithLifecycle()
    val notes by viewModel.allNotesFlow.collectAsStateWithLifecycle()
    val noteFolders by viewModel.noteFoldersFlow.collectAsStateWithLifecycle()
    val vaultSettings = com.personalos.app.ui.components.LocalUserSettings.current
    val hasVault = vaultSettings.vaultLockType.isNotBlank() && vaultSettings.vaultHash.isNotBlank()
    val lockedFolderIds = remember(noteFolders) { noteFolders.filter { it.isLocked }.map { it.id }.toSet() }
    val reminders by viewModel.allRemindersFlow.collectAsStateWithLifecycle()
    val projects by viewModel.projectsFlow.collectAsStateWithLifecycle()
    val events by viewModel.scheduleFlow.collectAsStateWithLifecycle()
    val resources by viewModel.resourcesFlow.collectAsStateWithLifecycle()
    val goals by viewModel.goalsFlow.collectAsStateWithLifecycle()
    val habits by viewModel.habitsFlow.collectAsStateWithLifecycle()
    val txs by viewModel.walletTransactionsFlow.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val q = query.trim()
    val hits: List<SearchHit> = remember(q, tasks, notes, hasVault, lockedFolderIds, reminders, projects, events, resources, goals, habits, txs) {
        if (q.length < 2) {
            emptyList()
        } else {
            buildList {
                tasks.filter { it.title.hasText(q) || it.notes.hasText(q) || it.tagsCsv.hasText(q) }
                    .forEach { add(SearchHit("t_${it.id}", it.title, it.notes.lineSequence().firstOrNull().orEmpty(), Icons.Rounded.CheckCircle, Destination.TASKS, 0)) }
                // Locked notes (and notes inside locked folders) are searchable by title only; their text stays hidden.
                notes.filter { n ->
                    val locked = hasVault && (n.isLocked || (n.folderId != null && n.folderId in lockedFolderIds))
                    n.title.hasText(q) || n.tagsCsv.hasText(q) || (!locked && n.body.hasText(q))
                }.forEach { n ->
                    val locked = hasVault && (n.isLocked || (n.folderId != null && n.folderId in lockedFolderIds))
                    add(SearchHit("n_${n.id}", n.title, if (locked) "" else n.body.lineSequence().firstOrNull().orEmpty(), Icons.Rounded.Description, Destination.NOTES, 1))
                }
                reminders.filter { it.title.hasText(q) || it.body.hasText(q) }
                    .forEach { add(SearchHit("r_${it.id}", it.title, it.body, Icons.Rounded.NotificationsActive, Destination.REMINDERS, 2)) }
                projects.filter { it.title.hasText(q) || it.description.hasText(q) }
                    .forEach { add(SearchHit("p_${it.id}", it.title, it.description, Icons.Rounded.FolderCopy, Destination.PROJECTS, 3)) }
                events.filter { it.title.hasText(q) || it.location.hasText(q) || it.categoryTag.hasText(q) }
                    .forEach { add(SearchHit("e_${it.id}", it.title, it.location, Icons.Rounded.CalendarMonth, Destination.SCHEDULE, 4)) }
                resources.filter { it.title.hasText(q) || it.urlOrPath.hasText(q) || it.tagsCsv.hasText(q) }
                    .forEach { add(SearchHit("l_${it.id}", it.title, it.urlOrPath, Icons.Rounded.LibraryBooks, Destination.RESOURCES, 5)) }
                goals.filter { it.title.hasText(q) }
                    .forEach { add(SearchHit("g_${it.id}", it.title, "", Icons.Rounded.Flag, Destination.GOALS, 6)) }
                habits.filter { it.title.hasText(q) }
                    .forEach { add(SearchHit("h_${it.id}", it.title, "", Icons.Rounded.Repeat, Destination.HABITS, 7)) }
                txs.filter { it.title.hasText(q) || it.category.hasText(q) || it.note.hasText(q) }
                    .forEach { add(SearchHit("w_${it.id}", it.title, it.category, Icons.Rounded.AccountBalanceWallet, Destination.WALLET, 8)) }
            }.take(60)
        }
    }
    val grouped = remember(hits) { hits.groupBy { it.sectionIndex }.toSortedMap() }
    val labels = if (isAr) sectionLabelsAr else sectionLabelsEn

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isAr) "ابحث في كل شيء…" else "Search everything…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = if (isAr) "إغلاق" else "Close")
                }
            }

            if (q.length < 2) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isAr) "اكتب حرفين على الأقل" else "Type at least 2 characters",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (hits.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isAr) "لا توجد نتائج" else "No results",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
                ) {
                    grouped.forEach { (section, sectionHits) ->
                        item(key = "header_$section") {
                            Text(
                                text = "${labels[section]} (${sectionHits.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(sectionHits, key = { it.key }) { hit ->
                            Surface(
                                onClick = { onOpen(hit.destination) },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = hit.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hit.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hit.subtitle.isNotBlank()) {
                                            Text(
                                                text = hit.subtitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
