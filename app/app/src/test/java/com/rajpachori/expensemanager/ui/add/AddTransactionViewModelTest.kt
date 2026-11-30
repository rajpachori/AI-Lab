package com.rajpachori.expensemanager.ui.add

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AddTransactionViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `manual transaction is saved and appears in totals`() = runTest {
        val repository = FakeTransactionRepository(emptyList())
        var prepared = false
        val vm = AddTransactionViewModel(
            repository = repository,
            prepareForRealData = { prepared = true },
            now = { Instant.parse("2026-11-26T10:00:00Z") },
        )

        vm.save(
            amountMinor = 129_900,
            merchant = "Cafe Coffee Day",
            category = Categories.Dining,
            direction = Direction.EXPENSE,
            notes = "Breakfast",
        )

        assertTrue(prepared)
        assertTrue(vm.state.value.saved)
        val row = repository.transactions(Scope.ALL).single()
        assertEquals("Cafe Coffee Day", row.merchant)
        assertEquals(129_900L, row.amountMinor)
        assertEquals("cat_dining", row.category.id)
        assertEquals("Breakfast", row.notes)
        assertTrue(row.id.startsWith("manual_"))
        assertEquals(129_900L, repository.summary(Scope.ALL).totalMinor)
    }

    @Test
    fun `invalid amount is ignored`() = runTest {
        val repository = FakeTransactionRepository(emptyList())
        val vm = AddTransactionViewModel(
            repository = repository,
            prepareForRealData = {},
            now = { Instant.EPOCH },
        )

        vm.save(0, "Shop", Categories.Dining, Direction.EXPENSE, "")

        assertFalse(vm.state.value.saved)
        assertTrue(repository.transactions(Scope.ALL).isEmpty())
    }

    @Test
    fun `manual save keeps tag source and chosen timestamp`() = runTest {
        val repository = FakeTransactionRepository(emptyList())
        val vm = AddTransactionViewModel(
            repository = repository,
            prepareForRealData = {},
            now = { Instant.EPOCH },
        )
        val chosen = Instant.parse("2026-11-18T18:45:00Z")

        vm.save(
            amountMinor = 45_000,
            merchant = "Auto",
            category = Categories.Transport,
            direction = Direction.EXPENSE,
            notes = "",
            tag = "Work",
            occurredAt = chosen,
            source = SourceAccount.Bank,
        )

        val row = repository.transactions(Scope.ALL).single()
        assertEquals("Work", row.tag)
        assertEquals(Instrument.BANK, row.instrument)
        assertEquals(chosen, row.occurredAt)
    }
}
