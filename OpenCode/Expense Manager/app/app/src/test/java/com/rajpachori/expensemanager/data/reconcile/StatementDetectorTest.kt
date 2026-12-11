package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun `an SBI savings statement is claimed by the SBI parser`() {
        val statement = StatementDetector.parse(
            "sbi-savings.pdf",
            listOf(StatementFixtures.sbiSavingsPage()),
        )

        assertEquals(StatementKind.SBI_SAVINGS, statement?.kind)
        assertEquals("SBI", statement?.bank)
        assertEquals("5525", statement?.accountLast4)
    }

    @Test
    fun `descriptions naming other banks do not divert an SBI statement`() {
        // The real statement prints "NEFT*HDFC0000240", "TOICICI" and "Statement of Account"
        // in its own rows, so both other branches would otherwise be tried first (D91).
        val statement = StatementDetector.parse(
            "sbi-savings.pdf",
            listOf(StatementFixtures.sbiSavingsPage(bankMentions = true)),
        )

        assertEquals(StatementKind.SBI_SAVINGS, statement?.kind)
    }

    @Test
    fun `an SBI credit-card statement is claimed by the SBI card parser`() {
        val statement = StatementDetector.parse(
            "sbi-card.pdf",
            listOf(StatementFixtures.sbiCardPage()),
        )

        assertEquals(StatementKind.SBI_CARD, statement?.kind)
        assertEquals("SBI", statement?.bank)
        assertEquals("55", statement?.accountLast4)
    }

    @Test
    fun `an SBI card statement is never read as SBI savings`() {
        // The card prints no CIF number, but the savings branch must not be tempted by the
        // "Statement" and "Account" words the card does print (D92).
        val statement = StatementDetector.parse(
            "sbi-card.pdf",
            listOf(StatementFixtures.sbiCardPage()),
        )

        assertNotEquals(StatementKind.SBI_SAVINGS, statement?.kind)
    }

    @Test
    fun `diagnosis names the marker that was seen`() {
        // "Unsupported statement layout" alone could not tell a stale APK from the wrong
        // PDF, which cost a round trip to work out (D92).
        val reason = StatementDetector.diagnosis(listOf(StatementFixtures.sbiCardPage()))

        assertEquals("It contains a masked card number and the SBI Card name.", reason)
    }

    @Test
    fun `diagnosis names an SBI account header`() {
        val reason = StatementDetector.diagnosis(listOf(StatementFixtures.sbiSavingsPage()))

        assertTrue(reason.contains("an SBI account header"))
    }

    @Test
    fun `diagnosis says when nothing was found`() {
        val blank = StatementPage(width = 595f, height = 842f, lines = emptyList(), words = emptyList())

        assertEquals("No bank or card marker was found in it.", StatementDetector.diagnosis(listOf(blank)))
        assertEquals("The file has no pages.", StatementDetector.diagnosis(emptyList()))
    }

    @Test
    fun `a card statement without a CIF number is not read as SBI savings`() {
        val page = StatementPage(
            width = 595f,
            height = 842f,
            lines = emptyList(),
            words = listOf(
                StatementFixtures.word("CREDIT CARD STATEMENT", 40f, 56f),
                StatementFixtures.word("XXXX", 316.7f, 82.7f, 337.5f),
                StatementFixtures.word("XX55", 379.2f, 82.7f, 400f),
            ),
        )

        val statement = StatementDetector.parse("sbi-card.pdf", listOf(page))

        assertNotEquals(StatementKind.SBI_SAVINGS, statement?.kind)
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
