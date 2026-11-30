package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Scope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The S4 acceptance test: totals are computed from rows, so these assertions prove
 * the inclusion rules (D01/D02) and the api-contract fixture numbers together.
 */
class FakeTransactionRepositoryTest {

    private val repository = FakeTransactionRepository()

    @Test
    fun `root total matches the contract fixture`() = runBlocking {
        assertEquals(89_260_000L, repository.summary().totalMinor)
    }

    @Test
    fun `2026 totals expenses only`() = runBlocking {
        val summary = repository.summary(Scope.YEAR, year = 2026)
        assertEquals(49_177_500L, summary.totalMinor)
    }

    @Test
    fun `2025 totals 4 lakh 825`() = runBlocking {
        val summary = repository.summary(Scope.YEAR, year = 2025)
        assertEquals(40_082_500L, summary.totalMinor)
    }

    @Test
    fun `june 2026 totals expenses only`() = runBlocking {
        val summary = repository.summary(Scope.MONTH, year = 2026, month = 6)
        assertEquals(13_241_800L, summary.totalMinor)
    }

    @Test
    fun `months always sum to their year`() = runBlocking {
        repository.summary().years.forEach { year ->
            assertEquals(
                "year ${year.year}",
                year.amountMinor,
                year.months.sumOf { it.amountMinor },
            )
        }
    }

    @Test
    fun `years sum to the root total`() = runBlocking {
        val summary = repository.summary()
        assertEquals(summary.totalMinor, summary.years.sumOf { it.amountMinor })
    }

    @Test
    fun `income, transfers and refunds do not count as spending`() = runBlocking {
        val june = repository.transactions(Scope.MONTH, year = 2026, month = 6)
        val income = june.single { it.id == "j26_salary" }
        val transfer = june.single { it.id == "j26_transfer" }
        val refund = june.single { it.id == "j26_refund" }

        assertEquals(Direction.NON_EXPENSE, income.direction)
        assertEquals(Categories.Income, income.category)
        assertEquals(Direction.NON_EXPENSE, transfer.direction)
        assertEquals(Categories.Transfers, transfer.category)
        assertEquals(Direction.NON_EXPENSE, refund.direction)
        assertEquals(Categories.Refund, refund.category)
        assertEquals(13_241_800L, repository.summary(Scope.MONTH, 2026, 6).totalMinor)
    }

    @Test
    fun `refunds contribute nothing to the month total`() = runBlocking {
        val june = repository.transactions(Scope.MONTH, year = 2026, month = 6)
        val expenses = june.filter { it.direction == Direction.EXPENSE }.sumOf { it.amountMinor }
        val refunds = june.filter { it.category == Categories.Refund }.sumOf { it.amountMinor }

        assertTrue(refunds > 0)
        assertEquals(expenses, repository.summary(Scope.MONTH, 2026, 6).totalMinor)
    }

    @Test
    fun `transactions are newest first`() = runBlocking {
        val rows = repository.transactions(Scope.MONTH, year = 2026, month = 6)
        val timestamps = rows.map { it.occurredAt }
        assertEquals(timestamps.sortedDescending(), timestamps)
    }

    @Test
    fun `only transactions from the requested month are returned`() = runBlocking {
        val rows = repository.transactions(Scope.MONTH, year = 2026, month = 5)
        assertFalse(rows.isEmpty())
        assertTrue(rows.all { it.occurredAt.atZone(com.rajpachori.expensemanager.model.AppZone).monthValue == 5 })
    }

    @Test
    fun `patch edits allowed fields and marks the row user edited`() = runBlocking {
        val repo = FakeTransactionRepository()
        val updated = repo.patch(
            id = "j26_kims",
            category = Categories.Dining,
            notes = "  Lunch with family  ",
            merchant = "Kims Hospital",
        )

        assertEquals("cat_dining", updated?.category?.id)
        assertEquals("Lunch with family", updated?.notes)
        assertEquals("Kims Hospital", updated?.merchant)
        assertTrue(updated?.userEdited == true)
        // Amount is untouched — it is not part of the patch surface.
        assertEquals(49_900L, updated?.amountMinor)
    }

    @Test
    fun `unknown id returns null`() = runBlocking {
        assertNull(repository.transaction("does_not_exist"))
    }

    @Test
    fun `soft delete removes the row from lists and totals`() = runBlocking {
        val repo = FakeTransactionRepository()
        val before = repo.summary(Scope.MONTH, year = 2026, month = 6).totalMinor

        assertTrue(repo.delete("j26_swiggy"))

        assertNull(repo.transaction("j26_swiggy"))
        assertFalse(repo.transactions(Scope.MONTH, year = 2026, month = 6).any { it.id == "j26_swiggy" })
        // Swiggy was ₹500 of June spending.
        assertEquals(before - 50_000L, repo.summary(Scope.MONTH, year = 2026, month = 6).totalMinor)
        // Deleting twice is a no-op rather than an error.
        assertFalse(repo.delete("j26_swiggy"))
    }

    @Test
    fun `empty data returns zero and no years`() = runBlocking {
        val empty = FakeTransactionRepository(emptyList())
        val summary = empty.summary()
        assertEquals(0L, summary.totalMinor)
        assertTrue(summary.years.isEmpty())
        assertTrue(empty.transactions().isEmpty())
    }
}
