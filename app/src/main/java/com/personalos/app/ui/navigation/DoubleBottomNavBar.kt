package com.personalos.app.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalos.app.core.i18n.AppStrings
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.PillShape

/**
 * Deterministic slim bar height:
 * 2 rows * 48.dp + 1.dp divider + 8.dp vertical padding = 105.dp (+ system nav bar insets).
 */
object DoubleNavMetrics {
    val RowHeight: Dp = 48.dp
    val IconSize: Dp = 20.dp
    val VerticalPadding: Dp = 4.dp
    val TotalBarContentHeight: Dp = (RowHeight * 2) + (VerticalPadding * 2) + 1.dp
}

/**
 * Provided to all screens so scrollable content and FABs automatically clear
 * the two-row navigation bar + system gesture insets.
 */
val LocalBottomContentPadding = staticCompositionLocalOf { PaddingValues(0.dp) }

@Composable
fun DoubleBottomNavBar(
    currentDestination: Destination,
    language: AppLanguage,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier
) {
    val navLabels = AppStrings.nav(language)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = DoubleNavMetrics.VerticalPadding)
            ) {
                NavBarRow(
                    items = Destination.topRow,
                    currentDestination = currentDestination,
                    labelFor = { it.labelSelector(navLabels) },
                    onSelect = onSelect
                )
                Spacer(modifier = Modifier.height(1.dp))
                NavBarRow(
                    items = Destination.bottomRow,
                    currentDestination = currentDestination,
                    labelFor = { it.labelSelector(navLabels) },
                    onSelect = onSelect
                )
            }
        }
    }
}

@Composable
private fun NavBarRow(
    items: List<Destination>,
    currentDestination: Destination,
    labelFor: (Destination) -> String,
    onSelect: (Destination) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(DoubleNavMetrics.RowHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { destination ->
            val isSelected = destination == currentDestination
            DoubleNavTabItem(
                destination = destination,
                label = labelFor(destination),
                selected = isSelected,
                onClick = { onSelect(destination) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DoubleNavTabItem(
    destination: Destination,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "navItemContentColor"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0f)
        },
        label = "navItemPillColor"
    )

    Column(
        modifier = modifier
            .height(DoubleNavMetrics.RowHeight)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(PillShape)
                .background(pillColor)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(DoubleNavMetrics.IconSize)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = label,
            color = contentColor,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}