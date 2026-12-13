package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IciciSavingsParserTest {

    private fun parse(
        secondBalance: String = "26868.44",
        secondAmount: String? = "55.00",
    ) = IciciSavingsParser.parse(
        "icici-savings.pdf",
        listOf(StatementFixtures.iciciSavingsPage(secondBalance, secondAmount)),
    )!!

    @Test
    fun `reads withdrawals deposits and the dates`() {
        val statement = parse()

        assertEquals(StatementKind.ICICI_SAVINGS, statement.kind)
        assertEquals("ICICI", statement.bank)
        assertEquals(3, statement.rows.size)
        assertEquals(LocalDate.of(2026, 1, 1), statement.rows[0].date)
        assertEquals(Direction.EXPENSE, statement.rows[0].direction)
        assertEquals(1_000L, statement.rows[0].amountMinor)
        assertEquals(Direction.NON_EXPENSE, statement.rows[1].direction)
        assertEquals(5_500L, statement.rows[1].amountMinor)
    }

    @Test
    fun `the account last four and the period come from the header`() {
        val statement = parse()

        assertEquals("4870", statement.accountLast4)
        assertEquals(LocalDate.of(2026, 1, 1), statement.periodStart)
        assertEquals(LocalDate.of(2026, 11, 30), statement.periodEnd)
    }

    @Test
    fun `remarks wrapping above and below the date line land on the right row`() {
        val rows = parse().rows

        assertEquals("SWIGGY UPI/SWIGGY/paytmqr@/NO REMARKS/YES", rows[0].description)
        assertEquals("SALARY NEFT/CREDIT", rows[1].description)
    }

    @Test
    fun `a long narration is not split into the next row`() {
        // The last remark line of a long row sits closer to the next row's date line than to
        // its own, which is why rows are bounded by where they start rather than by distance.
        assertEquals(
            "LONG NARRATION/LINE/ONE NARRATION/LINE/TWO END",
            parse().rows[2].description,
        )
    }

    @Test
    fun `the repeated table header and the footer never enter a description`() {
        val description = parse().rows[0].description

        assertFalse(description.contains("Withdrawal"))
        assertFalse(description.contains("Balance"))
        assertFalse(description.contains("icici.bank.in"))
        assertFalse(description.contains("OTP"))
    }

    @Test
    fun `a consistent running balance passes the completeness control`() {
        val statement = parse()

        assertTrue(statement.control?.ok == true)
        assertEquals(
            "3 rows reconciled to the closing balance.",
            statement.control?.detail,
        )
    }

    @Test
    fun `a broken balance chain is flagged with the offending row`() {
        val statement = parse(secondBalance = "26860.44")

        assertFalse(statement.control?.ok == true)
        assertEquals("Balance chain breaks on 2026-01-01.", statement.control?.detail)
    }

    @Test
    fun `a dated row with no amount is counted as unread`() {
        val statement = parse(secondAmount = null)

        assertFalse(statement.control?.ok == true)
        assertEquals("Read 2 of 3 dated rows.", statement.control?.detail)
        assertEquals(1, statement.skipped)
        assertEquals(2, statement.rows.size)
    }

    @Test
    fun `a file without the ICICI account header is not claimed`() {
        val withoutHeader = StatementPage(
            width = 595f,
            height = 842f,
            lines = emptyList(),
            words = listOf(StatementFixtures.word("01.01.2026", 61f, 253f)),
        )

        assertEquals(null, IciciSavingsParser.parse("x.pdf", listOf(withoutHeader)))
    }

    @Test
    fun `rows carry no clock because the layout has none`() {
        assertTrue(parse().rows.all { it.time == null })
    }

    // F17-S02 / D96: a broken balance chain names the row and both figures.
    @Test
    fun `a broken chain names the row and both balances`() {
        val statement = parse(secondBalance = "26869.44")

        val control = statement.control!!
        assertFalse(control.ok)
        assertEquals("Balance chain breaks on 2026-01-01.", control.detail)
        val offending = control.offending!!
        assertTrue(offending, offending.contains("2026-01-01"))
        assertTrue(offending, offending.contains("SALARY"))
        assertTrue(offending, offending.contains("printed ₹26,869.44, expected ₹26,868.44"))
    }

    @Test
    fun `a row with no amount names itself`() {
        val statement = parse(secondAmount = null)

        val control = statement.control!!
        assertFalse(control.ok)
        val offending = control.offending!!
        assertTrue(offending, offending.startsWith("Page 1: "))
        assertTrue(offending, offending.contains("SALARY"))
        assertTrue(offending, offending.contains("amount columns were read, expected 2"))
    }

    @Test
    fun `a complete statement names nothing`() {
        assertNull(parse().control!!.offending)
    }
}