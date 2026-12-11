package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The export has to say what the app says (D88, D89). Reported on device: one card account
 * appeared under two names because the label came from the instrument, and an edited row
 * showed its time in the app but `12:00 AM` in the file.
 */
class TransactionExportsSourceAndTimeTest {

    private fun row(
        id: String,
        at: LocalDateTime = LocalDateTime.of(2026, 1, 5, 16, 55),
        instrument: Instrument = Instrument.CREDIT_CARD,
        institution: Institution? = Institution("icici", "ICICI", "8002"),
        timeMissing: Boolean = false,
        arrival: LocalDateTime? = null,
        arrivalKnown: Boolean = true,
    ) = Transaction(
        id = id,
        merchant = "Shop",
        description = null,
        amountMinor = 10_000,
        direction = Direction.EXPENSE,
        instrument = instrument,
        category = Categories.Groceries,
        institution = institution,
        occurredAt = at.atZone(AppZone).toInstant(),
        timeMissing = timeMissing,
        sourceSms = arrival?.let {
            SourceSms(
                sender = "ICICIB",
                receivedAt = it.atZone(AppZone).toInstant(),
                body = "ICICI Bank Acct XX8002 debited",
                receivedAtKnown = arrivalKnown,
            )
        },
    )

    private val cardLabel: TransactionExports.AccountLabel = { "ICICI Card 8002" }

    @Test
    fun `a card payment stored as UPI exports the same account name as one stored as a card`() {
        val card = row("card", instrument = Instrument.CREDIT_CARD)
        val upiOnCard = row("upi", instrument = Instrument.UPI)

        assertEquals("ICICI Card 8002", TransactionExports.source(card, cardLabel))
        assertEquals("ICICI Card 8002", TransactionExports.source(upiOnCard, cardLabel))
    }

    @Test
    fun `an unresolved row still falls back to the instrument label`() {
        val cash = row("cash", institution = null, instrument = Instrument.CASH)

        assertEquals("Cash", TransactionExports.source(cash, cardLabel))
        assertEquals("ICICI 8002", TransactionExports.source(row("none", instrument = Instrument.UPI), { null }))
    }

    @Test
    fun `the clipboard uses the same source as the workbook`() {
        val upiOnCard = row("upi", instrument = Instrument.UPI)
        val source = TransactionExports.tsv(listOf(upiOnCard), cardLabel)
            .lines()[1]
            .split('\t')[5]

        assertEquals("ICICI Card 8002", source)
    }

    @Test
    fun `an edited row still at midnight exports the arrival time the app shows`() {
        val edited = row(
            "edited",
            at = LocalDateTime.of(2026, 1, 5, 0, 0),
            timeMissing = true,
            arrival = LocalDateTime.of(2026, 1, 5, 16, 55),
        )

        assertEquals("4:55 PM", TransactionExports.time(edited))
    }

    @Test
    fun `a row with no clock and no arrival leaves the time blank`() {
        val untimed = row("untimed", at = LocalDateTime.of(2026, 1, 5, 0, 0), timeMissing = true)

        assertEquals("", TransactionExports.time(untimed))
        assertEquals("", TransactionExports.values(untimed)[1])
    }

    @Test
    fun `a placeholder arrival is not printed as a time`() {
        val guess = row(
            "guess",
            at = LocalDateTime.of(2026, 1, 5, 0, 0),
            timeMissing = true,
            arrival = LocalDateTime.of(2026, 1, 5, 0, 0),
            arrivalKnown = false,
        )

        assertEquals("", TransactionExports.time(guess))
    }

    @Test
    fun `a body with its own clock keeps that clock`() {
        val timed = row("timed", at = LocalDateTime.of(2026, 1, 5, 9, 5))

        assertEquals("9:05 AM", TransactionExports.time(timed))
    }

    @Test
    fun `midnight never appears for a row that only has a date`() {
        val untimed = row("untimed", at = LocalDateTime.of(2026, 1, 5, 0, 0), timeMissing = true)

        assertTrue(TransactionExports.time(untimed).isNotBlank().not())
        assertEquals("05-01-2026", TransactionExports.date(untimed))
        assertEquals(LocalDate.of(2026, 1, 5), untimed.occurredAt.atZone(AppZone).toLocalDate())
        assertEquals(LocalTime.MIDNIGHT, untimed.occurredAt.atZone(AppZone).toLocalTime())
    }
}
