package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The line a failed control names (F17-S02, D96).
 *
 * The rule this pins: the parser writes the sentence while it still has the printed words, and
 * nothing downstream re-derives it. A count on its own ("Read 3 of 4 dated rows") is what the
 * story exists to replace.
 */
class StatementOffendingTest {

    private fun band(vararg texts: String) = texts.mapIndexed { index, text ->
        StatementWord(text = text, x0 = index * 40f, x1 = index * 40f + 30f, top = 100f)
    }

    @Test
    fun `a table line is quoted with its page`() {
        val line = StatementOffending.line(3, band("18", "Feb", "26", "TRENT", "LIMITED", "399.00"))

        assertEquals("Page 3: 18 Feb 26 TRENT LIMITED 399.00", line)
    }

    @Test
    fun `whitespace inside a printed line is collapsed`() {
        val line = StatementOffending.text("Line", "  18/02/2026|   14:32   TRENT  ")

        assertEquals("Line: 18/02/2026| 14:32 TRENT", line)
    }

    @Test
    fun `a long line is cut rather than wrapped`() {
        val line = StatementOffending.text("Page 2", "A".repeat(200))

        assertTrue(line.endsWith("…"))
        assertTrue("length was ${line.length}", line.length <= "Page 2: ".length + 96)
    }

    @Test
    fun `a row carries its date description and amount`() {
        val row = StatementRow(
            date = java.time.LocalDate.of(2026, 1, 2),
            time = null,
            description = "SALARY CREDIT",
            amountMinor = 50_000,
            direction = com.rajpachori.expensemanager.model.Direction.NON_EXPENSE,
            reference = null,
            kind = StatementKind.SBI_SAVINGS,
            accountLast4 = "5525",
        )

        assertEquals("2026-01-02 · SALARY CREDIT · ₹500", StatementOffending.row(row))
    }

    @Test
    fun `a note is appended after an em dash`() {
        val row = StatementRow(
            date = java.time.LocalDate.of(2026, 1, 2),
            time = null,
            description = "SALARY",
            amountMinor = 50_000,
            direction = com.rajpachori.expensemanager.model.Direction.NON_EXPENSE,
            reference = null,
            kind = StatementKind.SBI_SAVINGS,
            accountLast4 = "5525",
        )

        val text = StatementOffending.row(row, StatementOffending.balances(41_948_42, 41_947_42))

        assertTrue(text, text.endsWith("— printed ₹41,948.42, expected ₹41,947.42"))
    }

    @Test
    fun `a row without a description still reads`() {
        val row = StatementRow(
            date = java.time.LocalDate.of(2026, 1, 2),
            time = null,
            description = "",
            amountMinor = 1_000,
            direction = com.rajpachori.expensemanager.model.Direction.EXPENSE,
            reference = null,
            kind = StatementKind.SBI_SAVINGS,
            accountLast4 = "5525",
        )

        assertEquals("2026-01-02 · ₹10", StatementOffending.row(row))
    }

    @Test
    fun `a passing control carries no offending line`() {
        // The field is optional so every control that passes, and every parser that predates
        // the story, stays valid without inventing a line.
        assertNull(StatementControl(true, "3 rows read.").offending)
    }
}
