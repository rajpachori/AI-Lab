package com.rajpachori.expensemanager.data.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Four digits identify an account; fewer only recognise one (D90). The device report behind
 * this: an ICICI savings row sat on `ICICI 870` because the SMS mask `XX870` had been accepted
 * as an identity of its own.
 */
class AccountNumbersTest {

    @Test
    fun `exactly four digits is a confirmed identity`() {
        assertEquals("4870", AccountNumbers.confirmed("4870"))
        assertEquals("4870", AccountNumbers.confirmed(" 4870 "))
        assertEquals("4870", AccountNumbers.confirmed("XX4870"))
    }

    @Test
    fun `fewer than four digits is never a confirmed identity`() {
        assertNull(AccountNumbers.confirmed("870"))
        assertNull(AccountNumbers.confirmed("70"))
        assertNull(AccountNumbers.confirmed("4"))
        assertNull(AccountNumbers.confirmed(""))
        assertNull(AccountNumbers.confirmed(null))
    }

    @Test
    fun `more than four digits is a mistake to correct, not a number to truncate`() {
        assertNull(AccountNumbers.confirmed("48701"))
        assertNull(AccountNumbers.confirmed("123456"))
        assertNull(AccountNumbers.confirmed("1234567890123456"))
    }

    @Test
    fun `a stored longer suffix normalises to its last four`() {
        assertEquals("4870", AccountNumbers.lastFour("12344870"))
        assertEquals("2655", AccountNumbers.lastFour("5254 1234 5678 2655"))
        assertEquals("4870", AccountNumbers.lastFour("4870"))
    }

    @Test
    fun `a short stored suffix has no last four`() {
        assertNull(AccountNumbers.lastFour("870"))
        assertNull(AccountNumbers.lastFour(null))
    }

    @Test
    fun `a three digit mask belongs to the account it ends`() {
        assertTrue(AccountNumbers.maskMatches("4870", "870"))
    }

    @Test
    fun `a two digit mask belongs to the account it ends`() {
        assertTrue(AccountNumbers.maskMatches("2655", "55"))
    }

    @Test
    fun `a mask that is not a tail does not belong`() {
        assertFalse(AccountNumbers.maskMatches("4870", "9999"))
        assertFalse(AccountNumbers.maskMatches("4870", "873"))
    }

    @Test
    fun `a mask longer than the account never belongs`() {
        assertFalse(AccountNumbers.maskMatches("870", "4870"))
        assertFalse(AccountNumbers.maskMatches("2655", "512655"))
    }

    @Test
    fun `one digit is too weak`() {
        assertFalse(AccountNumbers.maskMatches("4870", "0"))
    }

    @Test
    fun `digits are read from masked and punctuated text`() {
        assertEquals("55", AccountNumbers.digitsOf("XXXX XXXX XXXX XX55"))
        assertEquals("4870", AccountNumbers.digitsOf("4,870"))
        assertNull(AccountNumbers.digitsOf("none"))
        assertNull(AccountNumbers.digitsOf(null))
    }
}
