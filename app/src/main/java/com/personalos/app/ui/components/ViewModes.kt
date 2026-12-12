package com.personalos.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** How a section lays out its cards. LIST = one per row, GRID = two per row, STACKED = compact deck. */
enum class ViewMode { LIST, GRID, STACKED }

/** Persists the chosen mode for a section: (section, mode name). */
val LocalSetViewMode = compositionLocalOf<(String, String) -> Unit> { { _, _ -> } }

@Composable
fun rememberViewMode(section: String): ViewMode {
    val raw = LocalUserSettings.current.viewModes[section]
    return ViewMode.entries.firstOrNull { it.name == raw } ?: ViewMode.LIST
}

/** Header button that cycles List -> Grid -> Stacked for [section]. */
@Composable
fun ViewModeToggle(section: String, isAr: Boolean) {
    val mode = rememberViewMode(section)
    val setMode = LocalSetViewMode.current
    val next = ViewMode.entries[(mode.ordinal + 1) % ViewMode.entries.size]
    IconButton(onClick = { setMode(section, next.name) }) {
        Icon(
            imageVector = when (mode) {
                ViewMode.LIST -> Icons.Rounded.ViewStream
                ViewMode.GRID -> Icons.Rounded.GridView
                ViewMode.STACKED -> Icons.Rounded.ViewAgenda
            },
            contentDescription = if (isAr) "تبديل العرض (قائمة / شبكة / مكدّس)" else "Switch view (list / grid / stacked)",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Drop-in replacement for LazyListScope.items that honours the section's view mode.
 * STACKED shows each card as a compact, clipped tile (title area only) with tight spacing.
 */
fun <T> LazyListScope.modeItems(
    mode: ViewMode,
    list: List<T>,
    key: (T) -> Any,
    content: @Composable (T) -> Unit
) {
    when (mode) {
        ViewMode.LIST -> items(list, key = key) { content(it) }
        ViewMode.GRID -> items(list.chunked(2), key = { "grid_${key(it.first())}" }) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { entry -> Box(modifier = Modifier.weight(1f)) { content(entry) } }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
        ViewMode.STACKED -> items(list, key = key) { entry ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 104.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Box(modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true)) {
                    content(entry)
                }
            }
        }
    }
}
