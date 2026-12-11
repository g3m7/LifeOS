package com.personalos.app.core.i18n

import androidx.compose.runtime.Immutable
import com.personalos.app.ui.theme.AppLanguage

@Immutable
data class NavLabels(
    val today: String,
    val tasks: String,
    val projects: String,
    val schedule: String,
    val focus: String,
    val goals: String,
    val habits: String,
    val notes: String,
    val resources: String,
    val wallet: String,
    val reminders: String,
    val settings: String,
    val reports: String
)

object AppStrings {
    private val enNav = NavLabels(
        today = "Today",
        tasks = "Tasks",
        projects = "Projects",
        schedule = "Schedule",
        focus = "Focus",
        goals = "Goals",
        habits = "Habits",
        notes = "Notes",
        resources = "Library",
        wallet = "Wallet",
        reminders = "Alerts",
        settings = "Settings",
        reports = "Reports"
    )

    // Single-word concise Arabic labels sized for 6-per-row compact tabs
    private val arNav = NavLabels(
        today = "اليوم",
        tasks = "المهام",
        projects = "المشاريع",
        schedule = "الجدول",
        focus = "التركيز",
        goals = "الأهداف",
        habits = "العادات",
        notes = "الملاحظات",
        resources = "المصادر",
        wallet = "المحفظة",
        reminders = "التنبيهات",
        settings = "الإعدادات",
        reports = "التقارير"
    )

    fun nav(language: AppLanguage): NavLabels =
        if (language == AppLanguage.ARABIC) arNav else enNav
}