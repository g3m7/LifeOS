package com.personalos.app.core.i18n

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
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

    private val monthsEn = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val monthsAr = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    /** "10 Dec" / "10 ديسمبر" (+ year when it is not the current year). Digits are always Latin. */
    fun formatFriendlyDate(
        epochMillis: Long,
        isAr: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val date = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        val month = (if (isAr) monthsAr else monthsEn)[date.monthValue - 1]
        val base = "${date.dayOfMonth} $month"
        return if (date.year == LocalDate.now(zoneId).year) base else "$base ${date.year}"
    }

    /** 12-hour clock: "7:57 PM" / "7:57 م". */
    fun formatFriendlyTime(
        epochMillis: Long,
        isAr: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val time = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime()
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val minute = time.minute.toString().padStart(2, '0')
        val suffix = when {
            isAr && time.hour < 12 -> "ص"
            isAr -> "م"
            time.hour < 12 -> "AM"
            else -> "PM"
        }
        return "$hour12:$minute $suffix"
    }

    fun formatFriendlyDateTime(epochMillis: Long, isAr: Boolean): String =
        "${formatFriendlyDate(epochMillis, isAr)} • ${formatFriendlyTime(epochMillis, isAr)}"
}
