@file:OptIn(ExperimentalTextApi::class)

package com.personalos.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.personalos.app.R

/**
 * Cairo (OFL) variable font: one file covers Arabic + Latin glyphs so both
 * languages share the same visual rhythm. Weights are mapped explicitly so
 * FontWeight.Medium / SemiBold / Bold keep working across the app.
 */
val AppFontFamily: FontFamily = FontFamily(
    listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold
    ).map { weight ->
        Font(
            resId = R.font.cairo_variable,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    }
)

/**
 * Typography is built per language:
 *  - textDirection follows the CONTENT (first strong character) so English user data
 *    inside an Arabic UI keeps correct punctuation / list-marker order, and vice versa.
 *  - textAlign follows the UI language (Right for Arabic, Left for English) so every
 *    screen stays visually aligned even when the data language differs.
 */
fun personalOsTypography(language: AppLanguage): Typography {
    val isArabic = language == AppLanguage.ARABIC
    val direction = if (isArabic) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr
    val align = if (isArabic) TextAlign.Right else TextAlign.Left

    fun TextStyle.app(): TextStyle = copy(
        fontFamily = AppFontFamily,
        textDirection = direction,
        textAlign = align
    )

    val base = Typography()

    return Typography(
        displayLarge = base.displayLarge.app(),
        displayMedium = base.displayMedium.app(),
        displaySmall = base.displaySmall.app(),
        headlineLarge = base.headlineLarge.app(),
        headlineMedium = TextStyle(
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 32.sp
        ).app(),
        headlineSmall = base.headlineSmall.app(),
        titleLarge = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 28.sp
        ).app(),
        titleMedium = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp
        ).app(),
        titleSmall = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ).app(),
        bodyLarge = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ).app(),
        bodyMedium = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ).app(),
        bodySmall = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp
        ).app(),
        labelLarge = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ).app(),
        labelMedium = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp
        ).app(),
        labelSmall = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp
        ).app()
    )
}

/**
 * Tabular numbers (tnum) for timers, wallet balances, dates, and counters.
 * Digits are always Latin (0-9) across the whole app by design.
 */
object TabularTextStyles {
    val heroMetric = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontFeatureSettings = "tnum"
    )
    val cardMetric = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontFeatureSettings = "tnum"
    )
    val inlineNumeric = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    )
    val compactNumeric = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
}
