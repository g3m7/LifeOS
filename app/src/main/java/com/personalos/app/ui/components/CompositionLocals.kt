package com.personalos.app.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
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
