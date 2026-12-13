package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SbiSavingsParserTest {

    private fun parse(
        secondBalance: String = "41,947.42",
        secondCredit: String? = "500.00",
        broughtForward: String = "41,467.42",
        debitCount: String = "2",
        creditCount: String = "1",
        totalDebits: String = "1,020.00",
        totalCredits: String = "500.00",
        closing: String = "40,947.42",
        includeSummary: Boolean = true,
    ) = SbiSavingsParser.parse(
        "sbi-savings.pdf",
        listOf(
            StatementFixtures.sbiSavingsPage(
                secondBalance = secondBalance,
                secondCredit = secondCredit,
                broughtForward = broughtForward,
                debitCount = debitCount,
                creditCount = creditCount,
                totalDebits = totalDebits,
                totalCredits = totalCredits,
                closing = closing,
                includeSummary = includeSummary,
            ),
        ),
    )!!

    @Test
    fun `reads debits credits and the dates`() {
        val statement = parse()

        assertEquals(StatementKind.SBI_SAVINGS, statement.kind)
        assertEquals("SBI", statement.bank)
        assertEquals(3, statement.rows.size)
        assertEquals(LocalDate.of(2026, 1, 1), statement.rows[0].date)
        assertEquals(Direction.EXPENSE, statement.rows[0].direction)
        assertEquals(2_000L, statement.rows[0].amountMinor)
        assertEquals(Direction.NON_EXPENSE, statement.rows[1].direction)
        assertEquals(50_000L, statement.rows[1].amountMinor)
        assertEquals(Direction.EXPENSE, statement.rows[2].direction)
        assertEquals(100_000L, statement.rows[2].amountMinor)
    }

    @Test
    fun `the account last four and the period come from the header`() {
        val statement = parse()

        assertEquals("5525", statement.accountLast4)
        assertEquals(LocalDate.of(2026, 1, 1), statement.periodStart)
        assertEquals(LocalDate.of(2026, 11, 30), statement.periodEnd)
    }

    @Test
    fun `the transaction date wins over a later value date`() {
        // The real statement prints PMSBY and PMJJBY renewals with a transaction date in May
        // and a value date in July, because that is when the debit was posted. An SMS carries
        // the transaction date, so that is the one matching needs (D91).
        val row = parse().rows[2]

        assertEquals(LocalDate.of(2026, 1, 3), row.date)
    }

    @Test
    fun `the value date column does not create a second row`() {
        assertEquals(3, parse().rows.size)
    }

    @Test
    fun `a description above on and below the date line lands on one row`() {
        val rows = parse().rows

        assertEquals(
            "WDL TFR SBIY0000000000000000000001/P/ ACME STORES BENGALURU",
            rows[0].description,
        )
        assertEquals(
            "DEP TFR SBIY0000000000000000000002/P/ SALARY CREDIT",
            rows[1].description,
        )
        assertEquals("DEBIT ATMCard annual fee REF 478679*2133", rows[2].description)
    }

    @Test
    fun `an empty money cell is a dash, not a zero`() {
        val rows = parse().rows

        // The credit row prints a dash where the debit would be and vice versa; reading a dash
        // as zero would put an amount in the wrong column.
        assertEquals(2_000L, rows[0].amountMinor)
        assertEquals(50_000L, rows[1].amountMinor)
        assertTrue(rows.all { it.amountMinor > 0 })
    }

    @Test
    fun `the printed summary and the footer never enter a description`() {
        val descriptions = parse().rows.joinToString(" ") { it.description }

        assertFalse(descriptions.contains("Brought"))
        assertFalse(descriptions.contains("Total"))
        assertFalse(descriptions.contains("Page"))
        assertFalse(descriptions.contains("Closing"))
    }

    @Test
    fun `rows carry no clock because the layout has none`() {
        assertTrue(parse().rows.all { it.time == null })
    }

    @Test
    fun `a statement that agrees with its own summary passes the control`() {
        val statement = parse()

        assertTrue(statement.control?.ok == true)
        assertEquals("3 rows reconciled to the closing balance.", statement.control?.detail)
    }

    @Test
    fun `a dated row with no amount is counted as unread`() {
        val statement = parse(secondCredit = null)

        assertFalse(statement.control?.ok == true)
        assertEquals("Read 2 of 3 dated rows.", statement.control?.detail)
        assertEquals(1, statement.skipped)
        assertEquals(2, statement.rows.size)
    }

    @Test
    fun `a row count that disagrees with the printed counts fails`() {
        val statement = parse(debitCount = "3")

        assertFalse(statement.control?.ok == true)
        assertEquals(
            "Read 3 of 4 rows (3 debit, 1 credit).",
            statement.control?.detail,
        )
    }

    @Test
    fun `a debit total that disagrees with the printed total fails`() {
        val statement = parse(totalDebits = "1,021.00")

        assertFalse(statement.control?.ok == true)
        assertEquals("Debits do not add up to the printed total.", statement.control?.detail)
    }

    @Test
    fun `a credit total that disagrees with the printed total fails`() {
        val statement = parse(totalCredits = "501.00")

        assertFalse(statement.control?.ok == true)
        assertEquals("Credits do not add up to the printed total.", statement.control?.detail)
    }

    @Test
    fun `an opening balance that disagrees with the printed one fails`() {
        val statement = parse(broughtForward = "41,000.00")

        assertFalse(statement.control?.ok == true)
        assertEquals(
            "The opening balance does not match the printed one.",
            statement.control?.detail,
        )
    }

    @Test
    fun `a broken balance chain is flagged with the offending row`() {
        val statement = parse(secondBalance = "41,000.00")

        assertFalse(statement.control?.ok == true)
        assertEquals("Balance chain breaks on 2026-01-02.", statement.control?.detail)
    }

    @Test
    fun `a closing balance that disagrees with the printed one fails`() {
        val statement = parse(closing = "1.00")

        assertFalse(statement.control?.ok == true)
        assertEquals(
            "The closing balance does not match the printed one.",
            statement.control?.detail,
        )
    }

    @Test
    fun `a statement without its summary is incomplete rather than trusted`() {
        val statement = parse(includeSummary = false)

        assertFalse(statement.control?.ok == true)
        assertEquals("The statement summary could not be read.", statement.control?.detail)
        assertEquals(3, statement.rows.size)
    }

    @Test
    fun `a file without the SBI account header is not claimed`() {
        val withoutHeader = StatementPage(
            width = 595f,
            height = 842f,
            lines = emptyList(),
            words = listOf(StatementFixtures.word("01/01/2026", 27.5f, 204.8f)),
        )

        assertNull(SbiSavingsParser.parse("x.pdf", listOf(withoutHeader)))
    }

    // F17-S02 / D96: a broken balance chain names the row and both figures.
    @Test
    fun `a broken chain names the row and both balances`() {
        // Row 2 credits 500.00 onto 41,467.42, so 41,947.42 is the only balance that
        // continues the chain; the fixture prints one rupee more.
        val statement = parse(secondBalance = "41,948.42")

        val control = statement.control!!
        assertFalse(control.ok)
        assertEquals("Balance chain breaks on 2026-01-02.", control.detail)
        val offending = control.offending!!
        assertTrue(offending, offending.contains("2026-01-02"))
        assertTrue(offending, offending.contains("SALARY CREDIT"))
        assertTrue(offending, offending.contains("₹500"))
        assertTrue(offending, offending.contains("printed ₹41,948.42, expected ₹41,947.42"))
    }

    @Test
    fun `a complete statement names nothing`() {
        assertNull(parse().control!!.offending)
    }
}