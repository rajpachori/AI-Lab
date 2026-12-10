package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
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

    // --- D80: rows whose source carried no clock time ---

    @Test    fun `a snapshot written before d80 infers a missing time from midnight`() {
        val row = stored("5", "cat_misc", "Miscellaneous", "misc")
        val midnight = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant()
        val noon = java.time.LocalDateTime.of(2026, 11, 25, 12, 0).atZone(AppZone).toInstant()

        assertEquals(
            true,
            TransactionCodec.toDomain(row.copy(occurredAtEpochMillis = midnight.toEpochMilli())).timeMissing,
        )
        assertEquals(
            false,
            TransactionCodec.toDomain(row.copy(occurredAtEpochMillis = noon.toEpochMilli())).timeMissing,
        )
    }

    @Test
    fun `an explicit flag wins over the timestamp`() {
        val row = stored("6", "cat_misc", "Miscellaneous", "misc")
        val midnight = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant()

        // A message that really did say 00:00 stays a known time.
        assertEquals(
            false,
            TransactionCodec.toDomain(
                row.copy(occurredAtEpochMillis = midnight.toEpochMilli(), timeMissing = false),
            ).timeMissing,
        )
    }

    @Test
    fun `the missing time flag survives a round trip`() {
        val row = stored("7", "cat_misc", "Miscellaneous", "misc")
        val late = java.time.LocalDateTime.of(2026, 11, 25, 21, 14).atZone(AppZone).toInstant()

        val domain = TransactionCodec.toDomain(
            row.copy(occurredAtEpochMillis = late.toEpochMilli(), timeMissing = true),
        )
        val restored = TransactionCodec.decode(TransactionCodec.encode(listOf(domain)))

        assertEquals(true, restored?.single()?.timeMissing)
        assertEquals(domain, restored?.single())
    }
}
