package com.personalos.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personalos.app.ui.navigation.LocalBottomContentPadding
import com.personalos.app.ui.theme.PillShape
import com.personalos.app.ui.theme.semanticColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun rememberScreenListPadding(hasFab: Boolean = true): PaddingValues {
    val navBottom = LocalBottomContentPadding.current.calculateBottomPadding()
    return PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = navBottom + if (hasFab) 72.dp else 8.dp
    )
}

@Composable
fun ScreenTopHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    trashKinds: Set<com.personalos.app.ui.TrashItemKind>? = null,
    showTrashMenu: Boolean = false,
    isAr: Boolean = false,
    viewSection: String? = null,
    themeSection: String? = null
) {
    var trashOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var menuOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var themeOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val onSearch = LocalOnOpenSearch.current
    val onSettings = LocalOnOpenSettings.current
    val trash = LocalTrash.current
    val viewMode = if (viewSection != null) rememberViewMode(viewSection) else ViewMode.LIST
    val setViewMode = LocalSetViewMode.current
    val hasMenu = themeSection != null || viewSection != null || onSettings != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // Only two actions stay visible: search and trash. Everything else lives in the ⋮ menu.
        if (onSearch != null) {
            IconButton(onClick = onSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = if (isAr) "بحث" else "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showTrashMenu && trash != null) {
            val count = trash.items.count { trashKinds == null || it.kind in trashKinds }
            IconButton(onClick = { trashOpen = true }) {
                androidx.compose.material3.BadgedBox(
                    badge = { if (count > 0) androidx.compose.material3.Badge { Text("$count") } }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = if (isAr) "سلة المهملات" else "Trash",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (trailing != null) {
            trailing()
        }
        if (hasMenu) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = if (isAr) "المزيد" else "More",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (themeSection != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (isAr) "ثيم هذه الصفحة" else "Page theme") },
                            leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                            onClick = { menuOpen = false; themeOpen = true }
                        )
                    }
                    if (viewSection != null) {
                        ViewMode.entries.forEach { mode ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        when (mode) {
                                            ViewMode.LIST -> if (isAr) "عرض: قائمة" else "View: List"
                                            ViewMode.GRID -> if (isAr) "عرض: شبكة" else "View: Grid"
                                            ViewMode.STACKED -> if (isAr) "عرض: مكدّس" else "View: Stacked"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        when (mode) {
                                            ViewMode.LIST -> Icons.Rounded.ViewStream
                                            ViewMode.GRID -> Icons.Rounded.GridView
                                            ViewMode.STACKED -> Icons.Rounded.ViewAgenda
                                        },
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    if (mode == viewMode) Icon(Icons.Rounded.Check, contentDescription = null)
                                },
                                onClick = { menuOpen = false; setViewMode(viewSection, mode.name) }
                            )
                        }
                    }
                    if (onSettings != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (isAr) "الإعدادات" else "Settings") },
                            leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                            onClick = { menuOpen = false; onSettings() }
                        )
                    }
                }
            }
        }
    }
    if (trashOpen) {
        TrashSheet(isAr = isAr, kinds = trashKinds, onDismiss = { trashOpen = false })
    }
    if (themeOpen && themeSection != null) {
        com.personalos.app.ui.screens.SectionThemeSheet(section = themeSection, isAr = isAr, onDismiss = { themeOpen = false })
    }
}

@Composable
fun AccentGradientCard(
    modifier: Modifier = Modifier,
    startColor: Color = MaterialTheme.semanticColors.cardGradientStart,
    endColor: Color = MaterialTheme.semanticColors.cardGradientEnd,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val brush = Brush.linearGradient(colors = listOf(startColor, endColor))
    val shape = MaterialTheme.shapes.medium

    if (onClick != null && onLongClick != null) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            shape = shape,
            border = BorderStroke(1.dp, borderColor),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .background(brush)
                    .padding(16.dp),
                content = content
            )
        }
    } else if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            border = BorderStroke(1.dp, borderColor),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .background(brush)
                    .padding(16.dp),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            border = BorderStroke(1.dp, borderColor),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .background(brush)
                    .padding(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
fun <T> FilterChipRow(
    items: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(item) },
                label = {
                    Text(
                        text = labelFor(item),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                shape = PillShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

/**
 * One-handed ModalBottomSheet wrapper with a single clear Save button at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormModalSheet(
    title: String,
    saveLabel: String,
    saveEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )

            content()

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onSave,
                enabled = saveEnabled,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(text = saveLabel, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * Slim rounded progress bar (replaces Material's LinearProgressIndicator which, in recent
 * versions, draws a gap + a "stop dot" at the track end that looks like a rendering glitch).
 * Fills from the start edge, so it is automatically right-to-left in Arabic.
 */
@Composable
fun AppProgressBar(
    progress: Float,
    modifier: Modifier = Modifier.fillMaxWidth(),
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 6.dp
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "appProgress"
    )
    Box(
        modifier = modifier
            .height(height)
            .clip(PillShape)
            .background(trackColor)
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .clip(PillShape)
                    .background(color)
            )
        }
    }
}

/**
 * Swipe actions that work the same in LTR and RTL because they use PHYSICAL directions:
 * drag right = [onSwipeRight] (e.g. done), drag left = [onSwipeLeft] (e.g. delete).
 * The card springs back after the action; the caller decides what happens to the data.
 */
@Composable
fun SwipeActionBox(
    modifier: Modifier = Modifier,
    onSwipeRight: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
    rightIcon: ImageVector = Icons.Rounded.Check,
    rightColor: Color = MaterialTheme.semanticColors.success,
    leftIcon: ImageVector = Icons.Rounded.Delete,
    leftColor: Color = MaterialTheme.semanticColors.error,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var widthPx by remember { mutableIntStateOf(1) }
    val currentRight by rememberUpdatedState(onSwipeRight)
    val currentLeft by rememberUpdatedState(onSwipeLeft)

    Box(modifier = modifier.onSizeChanged { widthPx = it.width.coerceAtLeast(1) }) {
        val x = offsetX.value
        if (x != 0f) {
            // Physical layout: background icon must sit on the revealed physical side.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val showRight = x > 0f
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .background((if (showRight) rightColor else leftColor).copy(alpha = 0.18f)),
                    contentAlignment = if (showRight) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = if (showRight) rightIcon else leftIcon,
                        contentDescription = null,
                        tint = if (showRight) rightColor else leftColor,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .size(26.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val dx = offsetX.value
                            val threshold = widthPx * 0.30f
                            scope.launch {
                                if (dx > threshold) currentRight?.invoke()
                                else if (dx < -threshold) currentLeft?.invoke()
                                offsetX.animateTo(0f)
                            }
                        },
                        onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            var next = offsetX.value + dragAmount
                            if (next > 0f && currentRight == null) next = 0f
                            if (next < 0f && currentLeft == null) next = 0f
                            val limit = widthPx * 0.6f
                            scope.launch { offsetX.snapTo(next.coerceIn(-limit, limit)) }
                        }
                    )
                }
        ) {
            content()
        }
    }
}

/** True while the list is at the top or being scrolled up; false while scrolling down. */
@Composable
fun rememberFabVisible(listState: LazyListState): Boolean {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val delta = if (index != prevIndex) (index - prevIndex) * 10_000 else offset - prevOffset
                if (index == 0 && offset < 40) {
                    visible = true
                } else if (delta > 0) {
                    visible = false
                } else if (delta < 0) {
                    visible = true
                }
                prevIndex = index
                prevOffset = offset
            }
    }
    return visible
}

/**
 * App-wide floating action button. Tap = [onClick]; long-press opens the global quick-add sheet.
 * Hides while scrolling down (pass the list's [visible] from [rememberFabVisible]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppFab(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    visible: Boolean = true
) {
    val quickAdd = LocalOnQuickAdd.current
    val bottomPadding = LocalBottomContentPadding.current.calculateBottomPadding()
    Box(modifier = modifier.padding(end = 16.dp, bottom = bottomPadding)) {
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = quickAdd
                    )
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxHeight()) {
                    Icon(imageVector = icon, contentDescription = contentDescription)
                }
            }
        }
    }
}
