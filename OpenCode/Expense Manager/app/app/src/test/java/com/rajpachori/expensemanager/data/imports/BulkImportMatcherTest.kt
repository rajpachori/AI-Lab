package com.rajpachori.expensemanager.data.imports

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class BulkImportMatcherTest {

    private fun transaction(
        id: String,
        at: LocalDateTime = LocalDateTime.of(2026, 11, 1, 10, 0),
        merchant: String = "Shop",
        amountMinor: Long = 10_000,
    ) = Transaction(
        id = id,
        merchant = merchant,
        description = null,
        amountMinor = amountMinor,
        direction = Direction.EXPENSE,
        instrument = Instrument.CASH,
        category = Categories.Groceries,
        institution = null,
        occurredAt = at.atZone(AppZone).toInstant(),
    )

    @Test
    fun `finds rows that already exist`() {
        val existing = transaction("old")
        val incoming = listOf(
            transaction("same"),
            transaction("new", merchant = "Other"),
        )

        val split = BulkImportMatcher.split(listOf(existing), incoming)

        assertEquals(1, split.duplicates)
        assertEquals(listOf("new"), split.unique.map { it.id })
    }

    @Test
    fun `repeats inside the file are not treated as duplicates`() {
        val first = transaction("a")
        val second = transaction("b")

        val split = BulkImportMatcher.split(emptyList(), listOf(first, second))

        assertEquals(0, split.duplicates)
        assertEquals(2, split.unique.size)
    }

    @Test
    fun `a minute difference is a different row`() {
        val existing = transaction("old", at = LocalDateTime.of(2026, 11, 1, 10, 0))
        val later = transaction("new", at = LocalDateTime.of(2026, 11, 1, 10, 1))

        val split = BulkImportMatcher.split(listOf(existing), listOf(later))

        assertEquals(0, split.duplicates)
    }

    /**
     * The export now writes the account name, so a re-imported file must still recognise
     * rows stored under the old instrument name (D88).
     */
    @Test
    fun `card and upi spellings of one account are still duplicates`() {
        val existing = transaction("old").copy(
            instrument = Instrument.UPI,
            institution = com.rajpachori.expensemanager.model.Institution("icici", "ICICI", "8002"),
        )
        val incoming = transaction("new").copy(
            instrument = Instrument.CREDIT_CARD,
            institution = com.rajpachori.expensemanager.model.Institution("icici", "ICICI", "8002"),
        )

        val split = BulkImportMatcher.split(listOf(existing), listOf(incoming))

        assertEquals(1, split.duplicates)
        assertEquals(emptyList<Transaction>(), split.unique)
    }

    @Test
    fun `the same day and amount on another account is not a duplicate`() {
        val existing = transaction("old").copy(
            instrument = Instrument.UPI,
            institution = com.rajpachori.expensemanager.model.Institution("icici", "ICICI", "8002"),
        )
        val incoming = transaction("new").copy(
            instrument = Instrument.UPI,
            institution = com.rajpachori.expensemanager.model.Institution("icici", "ICICI", "4870"),
        )

        val split = BulkImportMatcher.split(listOf(existing), listOf(incoming))

        assertEquals(0, split.duplicates)
    }
}
