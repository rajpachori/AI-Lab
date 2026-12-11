package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Routing is by bank first, then by layout (D86). The previous routing keyed only on bare
 * `account no` / `credit card no`, so an ICICI savings statement went to the HDFC savings
 * parser and failed on column geometry rather than on the bank.
 */
class StatementDetectorTest {

    @Test
    fun `an ICICI savings statement is claimed by the ICICI parser`() {
        val statement = StatementDetector.parse(
            "savings.pdf",
            listOf(StatementFixtures.iciciSavingsPage()),
        )

        assertEquals(StatementKind.ICICI_SAVINGS, statement?.kind)
        assertEquals("4870", statement?.accountLast4)
    }

    @Test
    fun `an ICICI card statement is claimed by the ICICI card parser`() {
        val statement = StatementDetector.parse(
            "card.pdf",
            listOf(StatementFixtures.iciciCardPage()),
        )

        assertEquals(StatementKind.ICICI_CARD, statement?.kind)
    }

    @Test
    fun `an HDFC savings statement still reaches the HDFC parser`() {
        val statement = StatementDetector.parse(
            "hdfc-savings.pdf",
            listOf(StatementFixtures.hdfcSavingsPage()),
        )

        assertEquals(StatementKind.HDFC_SAVINGS, statement?.kind)
        assertEquals("HDFC", statement?.bank)
    }

    @Test
    fun `an HDFC card statement still reaches the HDFC card parser`() {
        val statement = StatementDetector.parse(
            "hdfc-card.pdf",
            listOf(StatementFixtures.hdfcCardPage()),
        )

        assertEquals(StatementKind.HDFC_CARD, statement?.kind)
    }

    @Test
    fun `a narration mentioning ICICI does not divert an HDFC statement`() {
        // "TOICICI" style narrations are common in HDFC savings statements.
        val statement = StatementDetector.parse(
            "hdfc-savings.pdf",
            listOf(StatementFixtures.hdfcSavingsPage(narration = "TOICICI-RAJ")),
        )

        assertEquals(StatementKind.HDFC_SAVINGS, statement?.kind)
    }

    @Test
    fun `an unreadable ICICI file is not handed to an HDFC parser`() {
        // A wrong-but-plausible parse would be worse than an honest rejection.
        val page = StatementPage(
            width = 595f,
            height = 842f,
            lines = listOf("ICICI Bank e-statement"),
            words = listOf(StatementFixtures.word("ICICI", 40f, 50f)),
        )

        assertNull(StatementDetector.parse("unknown.pdf", listOf(page)))
    }

    @Test
    fun `an unrelated PDF is not claimed`() {
        val page = StatementPage(
            width = 595f,
            height = 842f,
            lines = listOf("A shopping list"),
            words = listOf(StatementFixtures.word("Milk", 40f, 50f)),
        )

        assertNull(StatementDetector.parse("notes.pdf", listOf(page)))
    }

    @Test
    fun `no pages means no statement`() {
        assertNull(StatementDetector.parse("empty.pdf", emptyList()))
    }
}
