package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SbiCardParserTest {

    private fun parse(
        thirdAmount: String? = "1,320.00",
        thirdMarker: String = "D",
        printedDebits: String = "2,000.00",
        printedCredits: String = "5,000.00",
        printedFees: String = "0.00",
        includeSummary: Boolean = true,
    ) = SbiCardParser.parse(
        "sbi-card.pdf",
        listOf(
            StatementFixtures.sbiCardPage(
                thirdAmount = thirdAmount,
                thirdMarker = thirdMarker,
                printedDebits = printedDebits,
                printedCredits = printedCredits,
                printedFees = printedFees,
                includeSummary = includeSummary,
            ),
        ),
    )!!

    @Test
    fun `reads the three-word dates and both directions`() {
        val statement = parse()

        assertEquals(StatementKind.SBI_CARD, statement.kind)
        assertEquals("SBI", statement.bank)
        assertEquals(3, statement.rows.size)
        assertEquals(LocalDate.of(2026, 2, 1), statement.rows[0].date)
        assertEquals(Direction.NON_EXPENSE, statement.rows[0].direction)
        assertEquals(500_000L, statement.rows[0].amountMinor)
        assertEquals(LocalDate.of(2026, 1, 22), statement.rows[1].date)
        assertEquals(Direction.EXPENSE, statement.rows[1].direction)
        assertEquals(68_000L, statement.rows[1].amountMinor)
        assertEquals(LocalDate.of(2026, 2, 2), statement.rows[2].date)
        assertEquals(132_000L, statement.rows[2].amountMinor)
    }

    @Test
    fun `the mask and the period come from the header`() {
        val statement = parse()

        // The statement prints XXXX XXXX XXXX XX55, so only the tail is known; the four
        // digits are asked for rather than invented (D90).
        assertEquals("55", statement.accountLast4)
        assertEquals(LocalDate.of(2026, 1, 23), statement.periodStart)
        assertEquals(LocalDate.of(2026, 2, 22), statement.periodEnd)
    }

    @Test
    fun `a card number printing all four digits is kept whole`() {
        val statement = SbiCardParser.parse(
            "sbi-card.pdf",
            listOf(StatementFixtures.sbiCardPage(maskedCard = "2655")),
        )!!

        assertEquals("2655", statement.accountLast4)
    }

    @Test
    fun `a wrapped merchant name belongs to its own row`() {
        val descriptions = parse().rows.map { it.description }

        assertEquals("PAYMENT RECEIVED VIA UPI TRANSACTIONS FOR CARDHOLDER", descriptions[0])
        assertEquals("ACME STORES BENGALURU", descriptions[1])
        assertEquals("UPI-EXAMPLE MERCHANT", descriptions[2])
    }

    @Test
    fun `the marker decides the direction, not the column`() {
        // The card has one money column and a letter after it, so a row is a credit only
        // because it says so. Reading direction from position would mark both rows alike.
        assertEquals(Direction.NON_EXPENSE, parse().rows[0].direction)
        assertEquals(Direction.EXPENSE, parse().rows[1].direction)
    }

    @Test
    fun `an instalment marker is a debit`() {
        val statement = parse(thirdMarker = "M")

        assertEquals(Direction.EXPENSE, statement.rows[2].direction)
        assertTrue(statement.control?.ok == true)
    }

    @Test
    fun `a page whose columns sit elsewhere still reads`() {
        // The reference statement's second page prints its amounts about nine points right
        // of the first page's, so no absolute x can be trusted (D92).
        val statement = SbiCardParser.parse(
            "sbi-card.pdf",
            listOf(StatementFixtures.sbiCardNextPage()),
        )!!

        assertEquals(1, statement.rows.size)
        assertEquals(LocalDate.of(2026, 2, 18), statement.rows[0].date)
        assertEquals(73_700L, statement.rows[0].amountMinor)
        assertEquals(Direction.EXPENSE, statement.rows[0].direction)
        assertTrue(statement.control?.ok == true)
    }

    @Test
    fun `rows carry no clock because the layout has none`() {
        assertTrue(parse().rows.all { it.time == null })
    }

    @Test
    fun `a statement that agrees with its own summary passes the control`() {
        val statement = parse()

        assertTrue(statement.control?.ok == true)
        assertEquals("3 rows reconciled to the printed totals.", statement.control?.detail)
    }

    @Test
    fun `a dated row with no amount is counted as unread`() {
        val statement = parse(thirdAmount = null)

        assertFalse(statement.control?.ok == true)
        assertEquals("Read 2 of 3 dated rows.", statement.control?.detail)
        assertEquals(1, statement.skipped)
        assertEquals(2, statement.rows.size)
    }

    @Test
    fun `a marker the legend does not define leaves the row unread`() {
        // Guessing a direction would put the amount on the wrong side of a printed total,
        // so an unknown letter is reported rather than assumed to be a debit.
        val statement = parse(thirdMarker = "Q")

        assertFalse(statement.control?.ok == true)
        assertEquals("Read 2 of 3 dated rows.", statement.control?.detail)
        assertEquals(1, statement.skipped)
    }

    @Test
    fun `a debit total that disagrees with the printed total fails`() {
        val statement = parse(printedDebits = "2,001.00")

        assertFalse(statement.control?.ok == true)
        assertEquals("Debits do not add up to the printed total.", statement.control?.detail)
    }

    @Test
    fun `a credit total that disagrees with the printed total fails`() {
        val statement = parse(printedCredits = "5,001.00")

        assertFalse(statement.control?.ok == true)
        assertEquals("Credits do not add up to the printed total.", statement.control?.detail)
    }

    @Test
    fun `fees and interest count towards the debit total`() {
        // The summary counts fees apart from purchases, but both are money out on the card,
        // so a fee column that does not match the rows has to fail the control.
        val statement = parse(printedFees = "20.00")

        assertFalse(statement.control?.ok == true)
        assertEquals("Debits do not add up to the printed total.", statement.control?.detail)
    }

    @Test
    fun `a statement without its summary is incomplete rather than trusted`() {
        val statement = parse(includeSummary = false)

        assertFalse(statement.control?.ok == true)
        assertEquals("The statement summary could not be read.", statement.control?.detail)
        assertEquals(3, statement.rows.size)
    }

    @Test
    fun `a file without a masked card number is not claimed`() {
        val withoutMask = StatementPage(
            width = 611f,
            height = 1008f,
            lines = emptyList(),
            words = listOf(StatementFixtures.word("ACCOUNT", 22f, 277.9f)),
        )

        assertNull(SbiCardParser.parse("x.pdf", listOf(withoutMask)))
    }
    // F17-S02 / D96: a failed control names the line it stopped on, not only a count.
    @Test
    fun `an unread marker names the line it could not read`() {
        val statement = parse(thirdMarker = "Z")

        val control = statement.control!!
        assertFalse(control.ok)
        assertEquals("Read 2 of 3 dated rows.", control.detail)
        val offending = control.offending!!
        assertTrue(offending, offending.startsWith("Page 1: "))
        assertTrue(offending, offending.contains("UPI-EXAMPLE MERCHANT"))
        assertTrue(offending, offending.contains("marker \"Z\" is not in the legend"))
    }

    @Test
    fun `a line with no amount says so`() {
        val statement = parse(thirdAmount = null)

        val offending = statement.control!!.offending!!
        assertTrue(offending, offending.contains("UPI-EXAMPLE MERCHANT"))
        assertTrue(offending, offending.endsWith("— no amount could be read"))
    }

    @Test
    fun `a complete statement names nothing`() {
        assertNull(parse().control!!.offending)
    }
}