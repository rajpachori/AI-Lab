package com.rajpachori.expensemanager.ui.transactions

import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.PeriodSelection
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

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionListViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(period: PeriodSelection = PeriodSelection.month(2026, 6)) = TransactionListViewModel(period, FakeTransactionRepository())

    @Test
    fun `month shows its total and newest first rows`() = runTest {
        val state = viewModel().state.value

        assertFalse(state.loading)
        assertEquals(PeriodSelection.month(2026, 6), state.period)
        assertEquals(13_241_800L, state.summary?.totalMinor)
        assertEquals(11, state.rows.size)
        assertEquals(state.rows.map { it.occurredAt }.sortedDescending(), state.rows.map { it.occurredAt })
        // The refund and transfer are present in the list, but not in the total.
        assertTrue(state.rows.any { it.id == "j26_refund" })
        assertTrue(state.rows.any { it.id == "j26_transfer" })
    }

    @Test
    fun `switching to a year refreshes total and rows`() = runTest {
        val vm = viewModel()

        vm.selectPeriod(PeriodSelection.year(2026))

        assertEquals(49_177_500L, vm.state.value.summary?.totalMinor)
        assertEquals(36, vm.state.value.rows.size)
        assertEquals(PeriodSelection.year(2026), vm.state.value.period)
    }

    @Test
    fun `switching to all time refreshes total and rows`() = runTest {
        val vm = viewModel()

        vm.selectPeriod(PeriodSelection.All)

        assertEquals(89_260_000L, vm.state.value.summary?.totalMinor)
        assertEquals(71, vm.state.value.rows.size)
    }

    @Test
    fun `jumping to an older year works in one step`() = runTest {
        val vm = viewModel()

        vm.selectPeriod(PeriodSelection.month(2025, 12))

        assertEquals(1_210_000L, vm.state.value.summary?.totalMinor)
        assertEquals(5, vm.state.value.rows.size)
        assertEquals(PeriodSelection.month(2025, 12), vm.state.value.period)
    }

    @Test
    fun `empty period returns zero and no rows`() = runTest {
        val empty = TransactionListViewModel(PeriodSelection.All, FakeTransactionRepository(emptyList()))

        assertEquals(0L, empty.state.value.summary?.totalMinor)
        assertTrue(empty.state.value.rows.isEmpty())
        assertFalse(empty.state.value.loading)
    }

    @Test
    fun `category filter returns only that category and its total`() = runTest {
        val repository = FakeTransactionRepository()
        val vm = TransactionListViewModel(
            initialPeriod = PeriodSelection.All,
            repository = repository,
            categoryId = "cat_health"
        )

        val state = vm.state.value
        assertTrue(state.rows.isNotEmpty())
        assertTrue(state.rows.all { it.category.id == "cat_health" })
        assertEquals(
            state.rows.sumOf { it.contributionMinor },
            state.summary?.totalMinor
        )
    }

    @Test
    fun `selecting the same period keeps the loaded state`() = runTest {
        val vm = viewModel()
        val before = vm.state.value

        vm.selectPeriod(PeriodSelection.month(2026, 6))

        assertEquals(before.rows, vm.state.value.rows)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `refresh picks up an edit made on another screen`() = runTest {
        val repository = FakeTransactionRepository()
        val vm = TransactionListViewModel(PeriodSelection.month(2026, 6), repository)

        repository.patch("j26_swiggy", direction = Direction.NON_EXPENSE)
        vm.refresh()

        // Swiggy's ₹500 stops counting once it is marked Non Expense.
        assertEquals(13_241_800L - 50_000L, vm.state.value.summary?.totalMinor)
        assertEquals(11, vm.state.value.rows.size)
    }

    @Test
    fun `refresh picks up a delete made on another screen`() = runTest {
        val repository = FakeTransactionRepository()
        val vm = TransactionListViewModel(PeriodSelection.month(2026, 6), repository)

        repository.delete("j26_swiggy")
        vm.refresh()

        assertEquals(10, vm.state.value.rows.size)
        assertEquals(13_241_800L - 50_000L, vm.state.value.summary?.totalMinor)
    }

    @Test
    fun `filter narrows rows and recalculates the total`() = runTest {
        val vm = viewModel()
        val before = vm.state.value

        vm.applyFilter(TransactionFilter(direction = Direction.EXPENSE))

        val filtered = vm.state.value
        assertTrue(filtered.rows.all { it.direction == Direction.EXPENSE })
        assertTrue(filtered.rows.size < before.rows.size)
        assertEquals(
            filtered.rows.sumOf { it.contributionMinor },
            filtered.summary?.totalMinor
        )
        assertTrue(filtered.filter.isActive)

        vm.clearFilter()

        assertEquals(before.rows.size, vm.state.value.rows.size)
        assertEquals(before.summary?.totalMinor, vm.state.value.summary?.totalMinor)
        assertFalse(vm.state.value.filter.isActive)
    }

    @Test
    fun `filter survives a period change`() = runTest {
        val vm = viewModel()
        vm.applyFilter(TransactionFilter(direction = Direction.NON_EXPENSE))

        vm.selectPeriod(PeriodSelection.year(2026))

        val state = vm.state.value
        assertTrue(state.rows.all { it.direction == Direction.NON_EXPENSE })
        assertEquals(
            state.rows.sumOf { it.contributionMinor },
            state.summary?.totalMinor
        )
    }

    // --- F19 hidden years (HIDE-04, HIDE-05, HIDE-15, Q8, D129) ---

    @Test
    fun `hidden years leave the all list, its total and the period year options`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = TransactionListViewModel(PeriodSelection.All, repository)

        val state = vm.state.value
        assertEquals(listOf(2026), state.summary?.years?.map { it.year })
        assertEquals(49_177_500L, state.summary?.totalMinor)
        assertEquals(36, state.rows.size)
        assertTrue(state.rows.all { it.occurredAt.atZone(AppZone).year == 2026 })
        assertFalse(state.rows.any { it.id == "d25_kims" })
    }

    @Test
    fun `filtering the all list keeps hidden years excluded`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = TransactionListViewModel(PeriodSelection.All, repository)

        vm.applyFilter(TransactionFilter(direction = Direction.EXPENSE))

        val state = vm.state.value
        assertTrue(state.rows.isNotEmpty())
        assertTrue(state.rows.all { it.direction == Direction.EXPENSE })
        assertTrue(state.rows.all { it.occurredAt.atZone(AppZone).year == 2026 })
        assertEquals(state.rows.sumOf { it.contributionMinor }, state.summary?.totalMinor)
    }

    @Test
    fun `category drill-down under all keeps hidden years excluded`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = TransactionListViewModel(
            initialPeriod = PeriodSelection.All,
            repository = repository,
            categoryId = "cat_health"
        )

        val state = vm.state.value
        assertTrue(state.rows.isNotEmpty())
        assertTrue(state.rows.all { it.category.id == "cat_health" })
        assertTrue(state.rows.all { it.occurredAt.atZone(AppZone).year == 2026 })
        assertFalse(state.rows.any { it.id == "d25_kims" })
        assertEquals(state.rows.sumOf { it.contributionMinor }, state.summary?.totalMinor)
    }

    @Test
    fun `a hidden year cannot be viewed even if selected directly`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = TransactionListViewModel(PeriodSelection.All, repository)

        vm.selectPeriod(PeriodSelection.year(2025))

        val state = vm.state.value
        assertEquals(0L, state.summary?.totalMinor)
        assertTrue(state.rows.isEmpty())
        assertEquals(listOf(2026), state.summary?.years?.map { it.year })
    }

    @Test
    fun `unhiding a year restores its rows, total and year option on refresh`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = TransactionListViewModel(PeriodSelection.All, repository)

        repository.unhideYear(2025)
        vm.refresh()

        val state = vm.state.value
        assertEquals(listOf(2026, 2025), state.summary?.years?.map { it.year })
        assertEquals(89_260_000L, state.summary?.totalMinor)
        assertEquals(71, state.rows.size)
    }
}
