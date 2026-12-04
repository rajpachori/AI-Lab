package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HdfcSavingsParserTest {

    private fun word(text: String, x0: Float, top: Float) =
        StatementWord(text, x0, x0 + 40f, top)

    @Test
    fun `reads withdrawals deposits and wrapped narrations`() {
        val words = listOf(
            word("01/04/25", 33f, 251f),
            word("IMPS-RAJ", 68f, 251f),
            word("0000509110743616", 290f, 251f),
            word("35,000.00", 500f, 251f),
            word("109,587.25", 590f, 251f),
            word("IN-XXXX5525-REQPAY", 68f, 268f),
            word("01/04/25", 33f, 285f),
            word("IBBILLPAYDR", 68f, 285f),
            word("87036.00", 420f, 285f),
            word("22,551.25", 590f, 285f),
        )
        val page = StatementPage(
            width = 638f,
            height = 842f,
            lines = listOf(
                "AccountNo : 50100041046479",
                "StatementFrom : 01/04/2025 To : 16/02/2026",
            ),
            words = words,
        )

        val statement = HdfcSavingsParser.parse("savings.pdf", listOf(page))!!

        assertEquals("6479", statement.accountLast4)
        assertEquals(LocalDate.of(2025, 4, 1), statement.periodStart)
        assertEquals(LocalDate.of(2026, 2, 16), statement.periodEnd)
        assertEquals(2, statement.rows.size)
        assertEquals(Direction.NON_EXPENSE, statement.rows[0].direction)
        assertEquals(3_500_000L, statement.rows[0].amountMinor)
        assertTrue(statement.rows[0].description.contains("REQPAY"))
        assertEquals(Direction.EXPENSE, statement.rows[1].direction)
        assertEquals(8_703_600L, statement.rows[1].amountMinor)
        assertEquals("0000509110743616", statement.rows[0].reference)
        assertTrue(statement.control?.ok == true)
    }

    @Test
    fun `a broken balance chain is flagged`() {
        val words = listOf(
            word("01/04/25", 33f, 251f),
            word("IMPS-RAJ", 68f, 251f),
            word("35,000.00", 500f, 251f),
            word("109,587.25", 590f, 251f),
            word("01/04/25", 33f, 285f),
            word("IBBILLPAYDR", 68f, 285f),
            word("87036.00", 420f, 285f),
            word("22,551.24", 590f, 285f),
        )
        val page = StatementPage(
            width = 638f,
            height = 842f,
            lines = listOf(
                "AccountNo : 50100041046479",
                "StatementFrom : 01/04/2025 To : 16/02/2026",
            ),
            words = words,
        )

        val statement = HdfcSavingsParser.parse("savings.pdf", listOf(page))!!

        assertTrue(statement.control?.ok == false)
    }
}
