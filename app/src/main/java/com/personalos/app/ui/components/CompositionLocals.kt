package com.personalos.app.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.personalos.app.ui.TrashItemKind
import com.personalos.app.ui.TrashItemUi
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.data.security.UserSettingsState

/**
 * App-wide shared state, provided ONCE in AppScaffold so screens no longer build their own
 * SecurePreferencesStore / collect their own settings flow.
 */
val LocalUserSettings = compositionLocalOf { UserSettingsState() }

val LocalPreferencesStore = staticCompositionLocalOf<SecurePreferencesStore> {
    error("LocalPreferencesStore not provided (wrap content in AppScaffold)")
}

/** Opens the global search overlay. Null => no search button is drawn (e.g. previews). */
val LocalOnOpenSearch = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Opens the quick-add sheet (long-press on any FAB). Null => long-press does nothing. */
val LocalOnQuickAdd = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Shows a snackbar with an action: (message, actionLabel, onAction). Used for swipe-delete "Undo".
 * Default is a no-op so previews / tests never crash.
 */
val LocalShowUndo = staticCompositionLocalOf<(String, String, () -> Unit) -> Unit> { { _, _, _ -> } }

/**
 * One trash for every section. [moveToTrash] soft-deletes and shows an Undo snackbar;
 * [restore] brings an item back; [emptyAll] permanently deletes everything in the trash.
 */
class TrashActions(
    val items: List<TrashItemUi>,
    val moveToTrash: (kind: TrashItemKind, id: String, title: String) -> Unit,
    val restore: (kind: TrashItemKind, id: String) -> Unit,
    val deleteForever: (kind: TrashItemKind, id: String) -> Unit,
    val emptyAll: () -> Unit
)

val LocalTrash = compositionLocalOf<TrashActions?> { null }

/** Opens Settings (gear in the top bar). Null => no gear (e.g. already on Settings). */
val LocalOnOpenSettings = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Navigate to any destination (used by in-hub tab chips). */
val LocalNavigate = staticCompositionLocalOf<(com.personalos.app.ui.navigation.Destination) -> Unit> { {} }
