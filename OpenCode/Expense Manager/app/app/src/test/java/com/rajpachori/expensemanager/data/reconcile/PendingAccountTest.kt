package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * An SBI card statement prints `XXXX XXXX XXXX XX55`, so the app cannot invent the account
 * from six digits of mask and must ask for the rest (D90).
 */
class PendingAccountTest {

    @Test
    fun `a statement that prints four digits needs nothing`() {
        val pending = PendingAccount("ICICI", AccountKind.SAVINGS, "4870")

        assertFalse(pending.needsLastFour)
        assertFalse(PendingAccount("ICICI", AccountKind.CREDIT_CARD, "8002").needsLastFour)
    }

    @Test
    fun `a masked card number needs its last four`() {
        val pending = PendingAccount("SBI", AccountKind.CREDIT_CARD, "55")

        assertTrue(pending.needsLastFour)
        assertTrue(PendingAccount("ICICI", AccountKind.SAVINGS, "870").needsLastFour)
        assertTrue(PendingAccount("SBI", AccountKind.CREDIT_CARD, "").needsLastFour)
    }

    @Test
    fun `the display name names the product`() {
        assertTrue(PendingAccount("SBI", AccountKind.CREDIT_CARD, "55").display.contains("Card"))
        assertFalse(PendingAccount("SBI", AccountKind.SAVINGS, "4870").display.contains("Card"))
    }
}
