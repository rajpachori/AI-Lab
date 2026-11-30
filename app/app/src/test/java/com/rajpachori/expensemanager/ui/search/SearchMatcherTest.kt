package com.rajpachori.expensemanager.ui.search

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SearchMatcherTest {

    private val transaction = Transaction(
        id = "search_1",
        merchant = "Cafe Coffee Day",
        description = "Breakfast",
        amountMinor = 25_050,
        direction = Direction.EXPENSE,
        instrument = Instrument.UPI,
        category = Categories.Dining,
        institution = null,
        occurredAt = LocalDateTime.of(2026, 11, 26, 9, 30).atZone(AppZone).toInstant(),
        notes = "Met Anshita",
    )

    @Test
    fun `blank query matches nothing`() {
        assertFalse(transaction.matchesSearch(""))
        assertFalse(transaction.matchesSearch("   "))
    }

    @Test
    fun `merchant search is case insensitive`() {
        assertTrue(transaction.matchesSearch("cafe"))
        assertTrue(transaction.matchesSearch("COFFEE DAY"))
    }

    @Test
    fun `matches category description and notes`() {
        assertTrue(transaction.matchesSearch("dining"))
        assertTrue(transaction.matchesSearch("breakfast"))
        assertTrue(transaction.matchesSearch("anshita"))
    }

    @Test
    fun `matches amount in grouped and plain forms`() {
        assertTrue(transaction.matchesSearch("250.50"))
        assertTrue(transaction.matchesSearch("₹250.50"))
        assertTrue(transaction.matchesSearch("25050"))
    }

    @Test
    fun `matches date`() {
        assertTrue(transaction.matchesSearch("2026-11-26"))
        assertTrue(transaction.matchesSearch("26 Nov 2026"))
    }

    @Test
    fun `no match returns false`() {
        assertFalse(transaction.matchesSearch("petrol"))
    }
}
