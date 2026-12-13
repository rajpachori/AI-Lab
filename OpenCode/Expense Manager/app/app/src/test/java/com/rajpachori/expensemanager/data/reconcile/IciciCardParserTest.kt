package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IciciCardParserTest {

    private fun parse(secondAmount: String? = "348.80") = IciciCardParser.parse(
        "icici-card.pdf",
        listOf(StatementFixtures.iciciCardPage(secondAmount)),
    )!!

    @Test
    fun `reads the date, the merchant and the amount`() {
        val statement = parse()

        assertEquals(StatementKind.ICICI_CARD, statement.kind)
        assertEquals("ICICI", statement.bank)
        assertEquals(2, statement.rows.size)
        assertEquals(LocalDate.of(2026, 1, 23), statement.rows[1].date)
        assertEquals("AMAZON PAY", statement.rows[1].description)
        assertEquals(34_880L, statement.rows[1].amountMinor)
        assertEquals(Direction.EXPENSE, statement.rows[1].direction)
    }

    @Test
    fun `a CR marker right of the amount makes the row a non expense`() {
        val row = parse().rows[0]

        assertEquals("INFINITY PAYMENT RECEIVED", row.description)
        assertEquals(95_500L, row.amountMinor)
        assertEquals(Direction.NON_EXPENSE, row.direction)
    }

    @Test
    fun `reward points are not mistaken for the amount`() {
        // The reward column holds bare numbers ("0", "17") between the description and the
        // amount, so the amount column has to be found by x position.
        assertEquals(34_880L, parse().rows[1].amountMinor)
    }

    @Test
    fun `the masked card number gives the account last four`() {
        assertEquals("8002", parse().accountLast4)
    }

    @Test
    fun `the billing period comes from the statement period line`() {
        val statement = parse()

        assertEquals(LocalDate.of(2025, 12, 29), statement.periodStart)
        assertEquals(LocalDate.of(2026, 1, 28), statement.periodEnd)
    }

    @Test
    fun `every dated line must be read`() {
        val statement = parse()

        assertTrue(statement.control?.ok == true)
        assertEquals("2 transaction lines read.", statement.control?.detail)
    }

    @Test
    fun `a dated line without an amount fails the control`() {
        val statement = parse(secondAmount = null)

        assertFalse(statement.control?.ok == true)
        assertEquals("Read 1 of 2 transaction lines.", statement.control?.detail)
        assertEquals(1, statement.skipped)
    }

    @Test
    fun `rows carry no clock because the layout has none`() {
        assertTrue(parse().rows.all { it.time == null })
    }

    @Test
    fun `a file without a masked card number is not claimed`() {
        val page = StatementPage(
            width = 595f,
            height = 842f,
            lines = emptyList(),
            words = listOf(StatementFixtures.word("01/01/2026", 208f, 411f)),
        )

        assertNull(IciciCardParser.parse("x.pdf", listOf(page)))
    }

    // F17-S02 / D96: a failed control names the line it stopped on.
    @Test
    fun `a line with no amount names itself`() {
        val statement = parse(secondAmount = null)

        val control = statement.control!!
        assertFalse(control.ok)
        assertEquals("Read 1 of 2 transaction lines.", control.detail)
        val offending = control.offending!!
        assertTrue(offending, offending.startsWith("Page 1: "))
        assertTrue(offending, offending.contains("AMAZON PAY"))
        assertTrue(offending, offending.endsWith("— no amount could be read"))
    }

    @Test
    fun `a complete statement names nothing`() {
        assertNull(parse().control!!.offending)
    }
}