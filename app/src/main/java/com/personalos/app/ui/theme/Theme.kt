package com.personalos.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat

enum class AppThemeMode { SYSTEM, LIGHT, DARK, AMOLED, MIDNIGHT }

enum class AppLanguage(val code: String, val layoutDirection: LayoutDirection) {
    ENGLISH("en", LayoutDirection.Ltr),
    ARABIC("ar", LayoutDirection.Rtl);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

/**
 * The RESOLVED dark flag (respects the in-app theme override, not only the system setting).
 * Screens must read this instead of calling isSystemInDarkTheme() directly.
 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

val MaterialTheme.semanticColors: SemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSemanticColors.current

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun PersonalOsTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    language: AppLanguage = AppLanguage.ENGLISH,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED, AppThemeMode.MIDNIGHT -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        isDark && themeMode == AppThemeMode.AMOLED -> DarkColorScheme.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF0A0A0A),
            surfaceVariant = Color(0xFF151515),
            outline = Color(0xFF3A3A3A),
            outlineVariant = Color(0xFF242424)
        )
        isDark && themeMode == AppThemeMode.MIDNIGHT -> DarkColorScheme.copy(
            background = Color(0xFF0A1024),
            surface = Color(0xFF111936),
            surfaceVariant = Color(0xFF1A2347),
            outline = Color(0xFF3B4A7A),
            outlineVariant = Color(0xFF26325C)
        )
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }
    val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors
    val typography = remember(language) { personalOsTypography(language) }

    // Keep status/navigation bar icon contrast in sync with the in-app theme (not just the system one).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides language.layoutDirection,
        LocalSemanticColors provides semanticColors,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = PersonalOsShapes,
            content = content
        )
    }
}
