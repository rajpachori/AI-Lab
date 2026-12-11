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
}
