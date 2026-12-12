package com.personalos.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.LocalNavigate

/** Tab chips shown inside the Tasks hub (Tasks / Reminders). */
@Composable
fun TasksHubTabs(current: Destination, isAr: Boolean) {
    val navigate = LocalNavigate.current
    FilterChipRow(
        items = listOf(Destination.TASKS, Destination.REMINDERS),
        selected = current,
        labelFor = { d ->
            when (d) {
                Destination.REMINDERS -> if (isAr) "التنبيهات" else "Reminders"
                else -> if (isAr) "المهام" else "Tasks"
            }
        },
        onSelect = { navigate(it) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
}
