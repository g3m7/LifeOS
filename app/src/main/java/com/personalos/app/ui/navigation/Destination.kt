package com.personalos.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.personalos.app.core.i18n.NavLabels

enum class Destination(
    val row: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelSelector: (NavLabels) -> String
) {
    // Row 0 (6 items)
    TODAY(0, Icons.Rounded.WbSunny, Icons.Outlined.WbSunny, { it.today }),
    TASKS(0, Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle, { it.tasks }),
    PROJECTS(0, Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy, { it.projects }),
    SCHEDULE(0, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, { it.schedule }),
    FOCUS(0, Icons.Rounded.Timer, Icons.Outlined.Timer, { it.focus }),
    GOALS(0, Icons.Rounded.Flag, Icons.Outlined.Flag, { it.goals }),

    // Row 1 (6 items)
    HABITS(1, Icons.Rounded.Repeat, Icons.Outlined.Repeat, { it.habits }),
    NOTES(1, Icons.Rounded.Description, Icons.Outlined.Description, { it.notes }),
    RESOURCES(1, Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks, { it.resources }),
    WALLET(1, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, { it.wallet }),
    REMINDERS(1, Icons.Rounded.NotificationsActive, Icons.Outlined.NotificationsActive, { it.reminders }),
    SETTINGS(1, Icons.Rounded.Settings, Icons.Outlined.Settings, { it.settings }),

    // Row 2 = reachable screens that are NOT shown in the two-row bottom bar
    REPORTS(2, Icons.Rounded.BarChart, Icons.Outlined.BarChart, { it.reports });

    companion object {
        val topRow: List<Destination> = entries.filter { it.row == 0 }
        val bottomRow: List<Destination> = entries.filter { it.row == 1 }
    }
}

/**
 * The 6 hubs shown in the bottom bar. Each hub groups related screens (Destinations),
 * which are switched with the tab chips inside the screens. Settings lives in the top bar.
 */
enum class Hub(
    val home: Destination,
    val members: List<Destination>,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelAr: String,
    val labelEn: String
) {
    TODAY(Destination.TODAY, listOf(Destination.TODAY, Destination.REPORTS), Destination.TODAY.selectedIcon, Destination.TODAY.unselectedIcon, "اليوم", "Today"),
    TASKS(Destination.TASKS, listOf(Destination.TASKS, Destination.REMINDERS), Destination.TASKS.selectedIcon, Destination.TASKS.unselectedIcon, "المهام", "Tasks"),
    WORK(Destination.PROJECTS, listOf(Destination.PROJECTS, Destination.SCHEDULE, Destination.RESOURCES), Destination.PROJECTS.selectedIcon, Destination.PROJECTS.unselectedIcon, "العمل", "Work"),
    NOTES(Destination.NOTES, listOf(Destination.NOTES), Destination.NOTES.selectedIcon, Destination.NOTES.unselectedIcon, "الملاحظات", "Notes"),
    WALLET(Destination.WALLET, listOf(Destination.WALLET), Destination.WALLET.selectedIcon, Destination.WALLET.unselectedIcon, "المحفظة", "Wallet"),
    GROWTH(Destination.GOALS, listOf(Destination.GOALS, Destination.HABITS, Destination.FOCUS), Destination.GOALS.selectedIcon, Destination.GOALS.unselectedIcon, "النمو", "Growth");

    fun label(isAr: Boolean): String = if (isAr) labelAr else labelEn

    companion object {
        fun of(destination: Destination): Hub? = entries.firstOrNull { destination in it.members }
    }
}
