package com.personalos.app.core.i18n

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Unicode Bidirectional Isolate characters prevent RTL Arabic layouts
 * from flipping minus signs, currency codes, timers, ISO dates, or #tags.
 */
object BidiUtils {
    private const val LRI = "\u2066" // Left-to-Right Isolate
    private const val PDI = "\u2069" // Pop Directional Isolate

    fun isolateLtr(value: String): String = "$LRI$value$PDI"

    fun formatCurrency(
        amountMinorUnits: Long,
        currencyCode: String = "EGP",
        signed: Boolean = false
    ): String {
        val negative = amountMinorUnits < 0
        val absMajor = kotlin.math.abs(amountMinorUnits) / 100.0
        val symbols = DecimalFormatSymbols(Locale.US)
        val formatter = DecimalFormat("#,##0.00", symbols)
        val sign = when {
            negative -> "-"
            signed && amountMinorUnits > 0 -> "+"
            else -> ""
        }
        return isolateLtr("$sign${formatter.format(absMajor)} $currencyCode")
    }

    fun formatTimer(secondsRemaining: Int): String {
        val safe = secondsRemaining.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return isolateLtr(String.format(Locale.US, "%02d:%02d", mins, secs))
    }

    fun formatTag(rawTag: String): String {
        val clean = rawTag.trim().removePrefix("#")
        return if (clean.isEmpty()) "" else isolateLtr("#$clean")
    }

    fun formatShortDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val formatted = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
            .withZone(zoneId)
            .format(Instant.ofEpochMilli(epochMillis))
        return isolateLtr(formatted)
    }

    fun formatTime24h(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val formatted = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
            .withZone(zoneId)
            .format(Instant.ofEpochMilli(epochMillis))
        return isolateLtr(formatted)
    }
}