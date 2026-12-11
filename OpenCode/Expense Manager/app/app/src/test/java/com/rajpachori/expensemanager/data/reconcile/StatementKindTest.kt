package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bank and the product live on the kind (D86). Before this, every reconciler branch
 * compared against `HDFC_CARD` / `HDFC_SAVINGS`, so a new bank would silently take the
 * savings path — including reading a credit-card row as a bank row.
 */
class StatementKindTest {

    @Test
    fun `each kind knows its bank`() {
        assertEquals("HDFC", StatementKind.HDFC_SAVINGS.bank)
        assertEquals("HDFC", StatementKind.HDFC_CARD.bank)
        assertEquals("ICICI", StatementKind.ICICI_SAVINGS.bank)
        assertEquals("ICICI", StatementKind.ICICI_CARD.bank)
        assertEquals("SBI", StatementKind.SBI_SAVINGS.bank)
        assertEquals("SBI", StatementKind.SBI_CARD.bank)
    }

    @Test
    fun `each kind knows whether it is a card`() {
        assertFalse(StatementKind.HDFC_SAVINGS.isCard)
        assertTrue(StatementKind.HDFC_CARD.isCard)
        assertFalse(StatementKind.ICICI_SAVINGS.isCard)
        assertTrue(StatementKind.ICICI_CARD.isCard)
        assertFalse(StatementKind.SBI_SAVINGS.isCard)
        assertTrue(StatementKind.SBI_CARD.isCard)
    }

    @Test
    fun `the account kind follows the product`() {
        assertEquals(AccountKind.SAVINGS, StatementKind.ICICI_SAVINGS.accountKind)
        assertEquals(AccountKind.CREDIT_CARD, StatementKind.ICICI_CARD.accountKind)
        assertEquals(AccountKind.SAVINGS, StatementKind.HDFC_SAVINGS.accountKind)
        assertEquals(AccountKind.CREDIT_CARD, StatementKind.HDFC_CARD.accountKind)
        assertEquals(AccountKind.SAVINGS, StatementKind.SBI_SAVINGS.accountKind)
        assertEquals(AccountKind.CREDIT_CARD, StatementKind.SBI_CARD.accountKind)
    }

    @Test
    fun `every kind can name itself in a sentence`() {
        // The unsupported-statement message is built from these, so a new kind cannot ship
        // without appearing in it (D92).
        assertEquals("HDFC savings", StatementKind.HDFC_SAVINGS.label)
        assertEquals("HDFC credit card", StatementKind.HDFC_CARD.label)
        assertEquals("ICICI savings", StatementKind.ICICI_SAVINGS.label)
        assertEquals("ICICI credit card", StatementKind.ICICI_CARD.label)
        assertEquals("SBI savings", StatementKind.SBI_SAVINGS.label)
        assertEquals("SBI credit card", StatementKind.SBI_CARD.label)
    }

    @Test
    fun `a statement takes its bank from its kind`() {
        val statement = ParsedStatement(
            fileName = "x.pdf",
            kind = StatementKind.ICICI_SAVINGS,
            accountLast4 = "4870",
            periodStart = null,
            periodEnd = null,
            rows = emptyList(),
        )

        assertEquals("ICICI", statement.bank)
    }
}
