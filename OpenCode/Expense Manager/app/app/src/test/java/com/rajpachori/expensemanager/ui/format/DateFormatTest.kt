package com.rajpachori.expensemanager.ui.format

import com.rajpachori.expensemanager.model.AppZone
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class DateFormatTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int = 11, minute: Int = 2) =
        LocalDateTime.of(year, month, day, hour, minute).atZone(AppZone).toInstant()

    @Test
    fun `row date matches the list mockup`() {
        assertEquals("30 Jun", formatRowDate(at(2026, 6, 30)))
        assertEquals("29 Jun", formatRowDate(at(2026, 6, 29)))
    }
    @Test
    fun `row date includes the year when the list spans years`() {
        assertEquals("30 Jun 2026", formatRowDate(at(2026, 6, 30), includeYear = true))
        assertEquals("31 Dec 2025", formatRowDate(at(2025, 12, 31), includeYear = true))
    }

    @Test
    fun `full timestamp includes the year`() {
        assertEquals("Tue, 30th Jun 2026, 11:02 AM", formatFullTimestamp(at(2026, 6, 30)))
    }

    @Test
    fun `date only drops the clock for rows whose source had no time`() {
        assertEquals("Tue, 30th Jun 2026", formatDateOnly(at(2026, 6, 30)))
    }

    // --- D84: what the clock on Transaction Info is worth ---

    @Test
    fun `an explicit clock is shown as it is`() {
        assertEquals(
            "Tue, 30th Jun 2026, 11:02 AM",
            formatTransactionTimestamp(at(2026, 6, 30), timeMissing = false),
        )
    }

    @Test
    fun `a clock taken from the sms arrival is shown normally`() {
        // The body carried only a date, so the time is the message's arrival (D78).
        assertEquals(
            "Wed, 9th Dec 2026, 10:41 AM",
            formatTransactionTimestamp(
                occurredAt = at(2026, 12, 9, 10, 41),
                timeMissing = true,
                arrivalAt = at(2026, 12, 9, 10, 41),
            ),
        )
    }

    @Test
    fun `a placeholder midnight shows the arrival instead of 12 00 AM`() {
        // The reported case: the row was still stored at midnight while the message card
        // showed 10:41 AM, so the header claimed a time the message never had.
        assertEquals(
            "Wed, 9th Dec 2026, 10:41 AM",
            formatTransactionTimestamp(
                occurredAt = at(2026, 12, 9, 0, 0),
                timeMissing = true,
                arrivalAt = at(2026, 12, 9, 10, 41),
            ),
        )
    }

    @Test
    fun `the arrival time never moves the row to another day`() {
        assertEquals(
            "Wed, 9th Dec 2026, 11:58 PM",
            formatTransactionTimestamp(
                occurredAt = at(2026, 12, 9, 0, 0),
                timeMissing = true,
                // A late-night arrival that lands after midnight must not shift the date.
                arrivalAt = at(2026, 12, 9, 23, 58),
            ),
        )
    }

    @Test
    fun `no clock and no known arrival falls back to the date alone`() {
        assertEquals(
            "Tue, 30th Jun 2026 · Time not in source",
            formatTransactionTimestamp(at(2026, 6, 30, 0, 0), timeMissing = true),
        )
    }

    @Test
    fun `ordinal suffixes are correct`() {
        assertEquals("1st", ordinal(1))
        assertEquals("2nd", ordinal(2))
        assertEquals("3rd", ordinal(3))
        assertEquals("4th", ordinal(4))
        assertEquals("11th", ordinal(11))
        assertEquals("12th", ordinal(12))
        assertEquals("13th", ordinal(13))
        assertEquals("21st", ordinal(21))
        assertEquals("22nd", ordinal(22))
        assertEquals("23rd", ordinal(23))
        assertEquals("31st", ordinal(31))
    }

    @Test
    fun `month labels match the tree`() {
        assertEquals("Jan", monthShortName(1))
        assertEquals("Jun", monthShortName(6))
        assertEquals("Dec", monthShortName(12))
    }
}
