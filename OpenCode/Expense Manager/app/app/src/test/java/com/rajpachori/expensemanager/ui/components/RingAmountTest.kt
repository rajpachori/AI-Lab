package com.rajpachori.expensemanager.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The ring shrank to 180dp (D99). The chord the amount sits on went from about 204dp to
 * about 149dp, so a long total has to step down a size or it clips - which is what these
 * cases pin, using the totals the app actually prints.
 */
class RingAmountTest {

    @Test
    fun `a short total keeps the headline size`() {
        assertEquals(RingAmountSize.LARGE, ringAmountSize("₹625"))
        assertEquals(RingAmountSize.LARGE, ringAmountSize("₹1,001"))
        assertEquals(RingAmountSize.LARGE, ringAmountSize("₹2,05,874"))
    }

    @Test
    fun `a total with paise steps down`() {
        // The All Transactions ring in the reported screenshot: ten characters at 26sp
        // would fill the chord exactly.
        assertEquals(RingAmountSize.MEDIUM, ringAmountSize("₹41,002.99"))
        assertEquals(RingAmountSize.MEDIUM, ringAmountSize("₹1,52,39,057"))
    }

    @Test
    fun `the amount itself is what is measured`() {
        // Not the raw paise count: the formatted string is what gets drawn.
        assertEquals(RingAmountSize.LARGE, ringAmountSize(62_500L))
        assertEquals(RingAmountSize.MEDIUM, ringAmountSize(4_100_299L))
    }
}
