package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Scope
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
                year.months.sumOf { it.amountMinor }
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
            merchant = "Kims Hospital"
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

    // --- F19 hidden years (HIDE-01..HIDE-15, D129) ---

    private fun rowIn(year: Int, month: Int, id: String, amountMinor: Long = 100_000L) = Fixtures.transactions
        .first { it.id == "d25_swiggy" }
        .copy(
            id = id,
            merchant = "Test shop",
            amountMinor = amountMinor,
            occurredAt = LocalDateTime.of(year, month, 15, 12, 0).atZone(AppZone).toInstant(),
            sourceSms = null
        )

    @Test
    fun `hiding a year removes it from the summary and totals`() = runBlocking {
        val repo = FakeTransactionRepository()

        assertTrue(repo.hideYear(2025))

        val summary = repo.summary()
        assertEquals(listOf(2026), summary.years.map { it.year })
        assertEquals(49_177_500L, summary.totalMinor)
        assertEquals(0L, repo.summary(Scope.YEAR, year = 2025).totalMinor)
        assertEquals(listOf(2026), repo.summary(Scope.YEAR, year = 2025).years.map { it.year })
        assertEquals(0L, repo.summary(Scope.MONTH, year = 2025, month = 12).totalMinor)
    }

    @Test
    fun `hidden years are excluded from every period list but remain searchable`() = runBlocking {
        val repo = FakeTransactionRepository()
        repo.hideYear(2025)

        val all = repo.transactions(Scope.ALL)
        assertEquals(36, all.size)
        assertTrue(all.all { it.occurredAt.atZone(AppZone).year == 2026 })
        assertTrue(repo.transactions(Scope.YEAR, year = 2025).isEmpty())
        assertTrue(repo.transactions(Scope.MONTH, year = 2025, month = 12).isEmpty())

        val searchable = repo.searchableTransactions()
        assertEquals(71, searchable.size)
        assertTrue(searchable.any { it.id == "d25_kims" })
        // Transaction Info still opens a hidden-year row (HIDE-14, AC-20).
        assertEquals(110_000L, repo.transaction("d25_kims")?.amountMinor)
        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(2025), repo.hiddenYearsWithTransactions())
    }

    @Test
    fun `the guard refuses hiding the last visible year and unhiding restores everything`() = runBlocking {
        val repo = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        assertFalse(repo.hideYear(2026))
        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(2026), repo.summary().years.map { it.year })

        val singleYear = FakeTransactionRepository(Fixtures.transactions.filter { it.id.startsWith("d25_") })
        assertFalse(singleYear.hideYear(2025))
        assertTrue(singleYear.hiddenYears().isEmpty())

        repo.unhideYear(2025)
        assertTrue(repo.hiddenYears().isEmpty())
        assertTrue(repo.hiddenYearsWithTransactions().isEmpty())
        assertEquals(listOf(2026, 2025), repo.summary().years.map { it.year })
        assertEquals(89_260_000L, repo.summary().totalMinor)
        assertEquals(71, repo.transactions(Scope.ALL).size)
    }

    @Test
    fun `hiding alters no stored row and edits, imports and restores keep the year hidden`() = runBlocking {
        val repo = FakeTransactionRepository()
        val juneBefore = repo.summary(Scope.MONTH, year = 2025, month = 6).totalMinor
        val before = repo.snapshot().associateBy { it.id }

        repo.hideYear(2025)
        assertEquals(before, repo.snapshot().associateBy { it.id })

        assertNotNull(
            repo.patch("d25_kims", category = Categories.Dining, notes = "Reclassified while hidden")
        )
        assertEquals(1, repo.addAll(listOf(rowIn(2025, 6, "d25_new"))))
        repo.restoreAll(repo.snapshot())

        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(2026), repo.summary().years.map { it.year })
        assertEquals(49_177_500L, repo.summary().totalMinor)
        assertFalse(repo.transactions(Scope.ALL).any { it.id == "d25_new" })
        assertTrue(repo.searchableTransactions().any { it.id == "d25_new" })

        repo.unhideYear(2025)
        assertEquals(40_182_500L, repo.summary(Scope.YEAR, year = 2025).totalMinor)
        assertEquals(juneBefore + 100_000L, repo.summary(Scope.MONTH, year = 2025, month = 6).totalMinor)
        assertEquals(89_360_000L, repo.summary().totalMinor)
        assertEquals(
            Categories.Dining,
            repo.transaction("d25_kims")?.category
        )
    }

    @Test
    fun `restoreBackup replaces both rows and the hidden set`() = runBlocking {
        val repo = FakeTransactionRepository()
        repo.hideYear(2025)

        repo.restoreBackup(Fixtures.transactions, setOf(2026))

        assertEquals(setOf(2026), repo.hiddenYears())
        assertEquals(listOf(2025), repo.summary().years.map { it.year })
        assertEquals(40_082_500L, repo.summary().totalMinor)
        assertEquals(0L, repo.summary(Scope.YEAR, year = 2026).totalMinor)
        assertEquals(listOf(2026), repo.hiddenYearsWithTransactions())

        repo.restoreBackup(Fixtures.transactions, emptySet())
        assertTrue(repo.hiddenYears().isEmpty())
        assertEquals(89_260_000L, repo.summary().totalMinor)
    }

    @Test
    fun `hidden entries with no live rows stay stored and are listed again after an import`() = runBlocking {
        val repo = FakeTransactionRepository()
        repo.hideYear(2025)
        val only2026 = repo.snapshot().filter { it.occurredAt.atZone(AppZone).year == 2026 }

        repo.restoreAll(only2026)
        assertEquals(setOf(2025), repo.hiddenYears())
        assertTrue(repo.hiddenYearsWithTransactions().isEmpty())
        assertEquals(listOf(2026), repo.summary().years.map { it.year })

        assertEquals(1, repo.addAll(listOf(rowIn(2025, 8, "later_2025"))))
        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(2025), repo.hiddenYearsWithTransactions())
        assertEquals(listOf(2026), repo.summary().years.map { it.year })
        assertTrue(repo.searchableTransactions().any { it.id == "later_2025" })
        assertFalse(repo.transactions(Scope.ALL).any { it.id == "later_2025" })
    }

    @Test
    fun `zero visible years keep the hidden set and a later unhidden import reappears`() = runBlocking {
        // Q9: deleting/replacing the last visible year's rows does not auto-unhide it.
        val repo = FakeTransactionRepository(Fixtures.transactions, initialHiddenYears = setOf(2025))
        val only2025 = repo.snapshot().filter { it.occurredAt.atZone(AppZone).year == 2025 }

        repo.restoreAll(only2025)
        assertEquals(0L, repo.summary().totalMinor)
        assertTrue(repo.summary().years.isEmpty())
        assertTrue(repo.transactions(Scope.ALL).isEmpty())
        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(2025), repo.hiddenYearsWithTransactions())

        repo.addAll(listOf(rowIn(2026, 7, "later_2026", amountMinor = 250_000L)))
        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(2026), repo.summary().years.map { it.year })
        assertEquals(250_000L, repo.summary().totalMinor)
        assertEquals(listOf(2025), repo.hiddenYearsWithTransactions())
    }

    @Test
    fun `unhiding a year that is not hidden is a no-op and notifies only real changes`() = runBlocking {
        val visibilityChanges = mutableListOf<Set<Int>>()
        val repo = FakeTransactionRepository(onVisibilityChanged = { visibilityChanges.add(it) })

        assertTrue(repo.hideYear(2025))
        assertEquals(listOf(setOf(2025)), visibilityChanges)

        // Nothing was hidden under 2024, so there is no change to persist (Q7 keeps the set live).
        repo.unhideYear(2024)

        assertEquals(setOf(2025), repo.hiddenYears())
        assertEquals(listOf(setOf(2025)), visibilityChanges)
        assertEquals(listOf(2026), repo.summary().years.map { it.year })

        repo.unhideYear(2025)
        assertTrue(repo.hiddenYears().isEmpty())
        assertEquals(listOf(setOf(2025), emptySet<Int>()), visibilityChanges)
        assertEquals(listOf(2026, 2025), repo.summary().years.map { it.year })
    }
}
