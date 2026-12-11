package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A masked suffix is not always four digits (D87). `XX870` and `4870` are the same account,
 * and comparing them as strings is what made a whole statement match nothing.
 */
class SuffixMatchTest {

    @Test
    fun `the same four digits match`() {
        assertTrue(suffixMatches("4870", "4870"))
    }

    @Test
    fun `a three digit tail matches`() {
        assertTrue(suffixMatches("4870", "870"))
    }

    @Test
    fun `a two digit tail matches`() {
        assertTrue(suffixMatches("4870", "70"))
    }

    @Test
    fun `a suffix that is not a tail does not match`() {
        assertFalse(suffixMatches("4870", "9999"))
        assertFalse(suffixMatches("4870", "873"))
    }

    @Test
    fun `a longer suffix never matches`() {
        assertFalse(suffixMatches("870", "4870"))
        assertFalse(suffixMatches("4870", "54870"))
    }

    @Test
    fun `one digit is too weak`() {
        assertFalse(suffixMatches("4870", "0"))
    }

    @Test
    fun `blank input never matches`() {
        assertFalse(suffixMatches("", "870"))
        assertFalse(suffixMatches("4870", null))
        assertFalse(suffixMatches("4870", ""))
    }

    @Test
    fun `punctuation and masking are ignored`() {
        assertTrue(suffixMatches("4870", "XX870"))
        assertTrue(suffixMatches("4,870", " 870 "))
    }

    /**
     * The SBI card case (D95). The statement prints `XXXX XXXX XXXX XX55`, so it is the one
     * holding the mask; the SMS holds `9555`. The old one-directional rule compared `55` with
     * itself and answered no on every row, which is why the card digits never confirmed a
     * match no matter how exact the transaction was.
     */
    @Test
    fun `a short printed mask agrees with the fuller digits`() {
        assertTrue(suffixAgrees("55", "9555"))
    }

    @Test
    fun `agreement does not depend on which side is longer`() {
        assertTrue(suffixAgrees("9555", "55"))
        assertTrue(suffixAgrees("4870", "870"))
        assertTrue(suffixAgrees("870", "4870"))
        assertTrue(suffixAgrees("4870", "4870"))
    }

    @Test
    fun `different digits never agree, whichever way round`() {
        // `55` *is* a tail of `1255`, so that pair agrees; these do not.
        assertFalse(suffixAgrees("55", "1266"))
        assertFalse(suffixAgrees("4870", "9999"))
        assertFalse(suffixAgrees("4870", "8701"))
    }

    @Test
    fun `a single digit is still too weak`() {
        assertFalse(suffixAgrees("5", "9555"))
    }

    @Test
    fun `blank input never agrees`() {
        assertFalse(suffixAgrees("", "9555"))
        assertFalse(suffixAgrees("55", null))
        assertFalse(suffixAgrees(null, null))
    }
}
