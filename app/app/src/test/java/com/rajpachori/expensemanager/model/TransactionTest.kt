package com.rajpachori.expensemanager.model

import com.rajpachori.expensemanager.data.Categories
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class TransactionTest {

    private fun transaction(direction: Direction, category: Category = Categories.Groceries) =
        Transaction(
            id = "t",
            merchant = "Store",
            description = null,
            amountMinor = 50_000,
            direction = direction,
            instrument = Instrument.UNKNOWN,
            category = category,
            institution = null,
            occurredAt = Instant.EPOCH,
        )

    @Test
    fun `expense contributes its amount`() {
        assertEquals(50_000L, transaction(Direction.EXPENSE).contributionMinor)
    }

    @Test
    fun `non expense contributes nothing`() {
        assertEquals(0L, transaction(Direction.NON_EXPENSE).contributionMinor)
    }

    @Test
    fun `refund category contributes nothing even when marked expense`() {
        assertEquals(
            0L,
            transaction(Direction.EXPENSE, Categories.Refund).contributionMinor,
        )
    }
}
