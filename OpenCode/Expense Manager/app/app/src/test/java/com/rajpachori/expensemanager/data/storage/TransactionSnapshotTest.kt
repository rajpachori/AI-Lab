package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionSnapshotTest {

    private fun stored(
        id: String,
        categoryId: String,
        categoryName: String,
        iconKey: String,
    ) = StoredTransaction(
        id = id,
        merchant = "Store",
        amountMinor = 100,
        direction = Direction.EXPENSE.name,
        instrument = Instrument.CASH.name,
        categoryId = categoryId,
        categoryName = categoryName,
        categoryIconKey = iconKey,
        occurredAtEpochMillis = 0,
    )

    @Test
    fun `unknown custom id resolves by its name`() {
        val row = stored("1", "cat_custom_abc", "Dining", "custom")

        assertEquals(Categories.Dining, TransactionCodec.toDomain(row).category)
    }

    @Test
    fun `retired built-in ids resolve to the workbook categories`() {
        val food = stored("2", "cat_food", "Food", "food")
        val education = stored("3", "cat_education", "Education", "education")

        assertEquals(Categories.Dining, TransactionCodec.toDomain(food).category)
        assertEquals(Categories.Learning, TransactionCodec.toDomain(education).category)
    }

    @Test
    fun `retired directions become non expense`() {
        val base = stored("4", "cat_income", "Income", "income")

        listOf("INCOME", "REFUND", "TRANSFER", "NON_EXPENSE").forEach { legacy ->
            assertEquals(
                legacy,
                Direction.NON_EXPENSE,
                TransactionCodec.toDomain(base.copy(direction = legacy)).direction,
            )
        }
        assertEquals(
            Direction.EXPENSE,
            TransactionCodec.toDomain(base.copy(direction = "EXPENSE")).direction,
        )
    }
}
