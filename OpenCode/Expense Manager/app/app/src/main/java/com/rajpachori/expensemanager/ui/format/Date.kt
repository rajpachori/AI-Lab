package com.rajpachori.expensemanager.ui.format

import com.rajpachori.expensemanager.model.AppZone
import java.time.Instant
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val InLocale = Locale("en", "IN")

private val weekdayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", InLocale)
private val monthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", InLocale)
private val dayMonthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", InLocale)
private val dayMonthYearFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", InLocale)

/**
 * Compact date used in list rows and the tree: "30 Jun", or "30 Jun 2026" when
 * [includeYear] is set.
 *
 * A month- or year-scoped list shows the period in its header, so repeating the year is
 * noise. All Transactions and Search span years, and two rows from different years used
 * to look identical (F04-B01, D77).
 */
fun formatRowDate(
    occurredAt: Instant,
    includeYear: Boolean = false,
    zone: java.time.ZoneId = AppZone,
): String {
    val local = occurredAt.atZone(zone)
    return (if (includeYear) dayMonthYearFormat else dayMonthFormat).format(local)
}

/**
 * Header line on Transaction Info and the Add date preview (D56):
 * "Tue, 18th Dec 2025, 8:26 PM".
 */
fun formatFullTimestamp(occurredAt: Instant, zone: java.time.ZoneId = AppZone): String {
    val local = occurredAt.atZone(zone)
    return buildString {
        append(weekdayFormat.format(local))
        append(", ")
        append(ordinal(local.dayOfMonth))
        append(' ')
        append(monthFormat.format(local))
        append(' ')
        append(local.year)
        append(", ")
        append(clockLabel(local))
    }
}

/**
 * The same line without the clock: "Tue, 18th Dec 2025". Used when the source carried
 * no time, so the row does not claim a time it never had (D80).
 */
fun formatDateOnly(occurredAt: Instant, zone: java.time.ZoneId = AppZone): String {
    val local = occurredAt.atZone(zone)
    return buildString {
        append(weekdayFormat.format(local))
        append(", ")
        append(ordinal(local.dayOfMonth))
        append(' ')
        append(monthFormat.format(local))
        append(' ')
        append(local.year)
    }
}

/**
 * The header line on Transaction Info (D84).
 *
 * - a body that carried a clock: the plain full timestamp;
 * - a body with no clock whose arrival was stored: the arrival's time-of-day on the
 *   row's own date. Storage is aligned to that at startup, but the display checks anyway,
 *   so a row that still sits at midnight shows the arrival instead of `12:00 AM`;
 * - no clock and no known arrival (historic/bulk rows, or an SMS that has left the
 *   device): the date alone, so the row never claims a time it never had (D80).
 */
fun formatTransactionTimestamp(
    occurredAt: Instant,
    timeMissing: Boolean,
    arrivalAt: Instant? = null,
    zone: java.time.ZoneId = AppZone,
): String {
    if (!timeMissing) return formatFullTimestamp(occurredAt, zone)

    val local = occurredAt.atZone(zone)
    val isPlaceholder = local.toLocalTime() == LocalTime.MIDNIGHT
    if (!isPlaceholder) return formatFullTimestamp(occurredAt, zone)

    if (arrivalAt == null) return formatDateOnly(occurredAt, zone) + " · Time not in source"

    // Midnight is the signature the old parser left for a clockless body, so the arrival
    // supplies the time-of-day while the body keeps the date (D78).
    val arrivalTime = arrivalAt.atZone(zone).toLocalTime().withSecond(0).withNano(0)
    return formatFullTimestamp(local.with(arrivalTime).toInstant(), zone)
}

/**
 * Manual 12-hour clock: `en-IN` formats the meridiem as lowercase "am", while the
 * mockups and Indian banking SMS both use "AM". Formatting it directly avoids
 * being at the mercy of locale data updates.
 */
private fun clockLabel(local: java.time.ZonedDateTime): String {
    val hour = local.hour % 12
    val displayHour = if (hour == 0) 12 else hour
    val meridiem = if (local.hour < 12) "AM" else "PM"
    return String.format(Locale.ROOT, "%d:%02d %s", displayHour, local.minute, meridiem)
}

/** Short month label for the tree rows: 1 -> "Jan". */
fun monthShortName(month: Int): String =
    Month.of(month).getDisplayName(TextStyle.SHORT, InLocale)

/** English ordinal suffix: 1st, 2nd, 3rd, 11th, 21st, 30th. */
internal fun ordinal(day: Int): String = when {
    day in 11..13 -> "${day}th"
    day % 10 == 1 -> "${day}st"
    day % 10 == 2 -> "${day}nd"
    day % 10 == 3 -> "${day}rd"
    else -> "${day}th"
}
