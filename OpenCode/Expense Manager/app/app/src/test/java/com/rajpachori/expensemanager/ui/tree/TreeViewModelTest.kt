package com.rajpachori.expensemanager.ui.tree

import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
import java.time.LocalDateTime
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TreeViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        // viewModelScope dispatches on Main; a test needs a Main to launch onto.
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(nowYear: Int = 2026) = TreeViewModel(
        repository = FakeTransactionRepository(),
        today = { YearMonth.of(nowYear, 11) }
    )

    @Test
    fun `loads the contract summary and expands the current year`() = runTest {
        val state = viewModel().state.value

        assertFalse(state.loading)
        assertEquals(89_260_000L, state.summary?.totalMinor)
        assertEquals(listOf(2026, 2025), state.summary?.years?.map { it.year })
        assertEquals(setOf(2026), state.expandedYears)
        assertEquals(PeriodSelection.All, state.selected)
    }

    @Test
    fun `falls back to the newest year when the current year is empty`() = runTest {
        val state = viewModel(nowYear = 2030).state.value

        assertEquals(setOf(2026), state.expandedYears)
    }

    @Test
    fun `toggling a year opens and closes only that year`() = runTest {
        val vm = viewModel()

        vm.toggleYear(2025)
        assertEquals(setOf(2026, 2025), vm.state.value.expandedYears)

        vm.toggleYear(2026)
        assertEquals(setOf(2025), vm.state.value.expandedYears)
    }

    @Test
    fun `root chevron collapses everything then expands everything`() = runTest {
        val vm = viewModel()

        vm.toggleAll()
        assertTrue(vm.state.value.expandedYears.isEmpty())

        vm.toggleAll()
        assertEquals(setOf(2026, 2025), vm.state.value.expandedYears)
    }

    @Test
    fun `selection is remembered so the row stays tinted on return`() = runTest {
        val vm = viewModel()
        val june = PeriodSelection.month(2026, 6)

        vm.select(june)

        assertEquals(june, vm.state.value.selected)
        assertEquals(Scope.MONTH, vm.state.value.selected.scope)
        assertEquals(
            13_241_800L,
            vm.state.value.summary
                ?.years?.first { it.year == 2026 }
                ?.months?.first { it.month == 6 }
                ?.amountMinor
        )
    }

    @Test
    fun `category view totals reconcile with the all total`() = runTest {
        val vm = viewModel()

        vm.setView(TreeView.CATEGORIES)

        val state = vm.state.value
        assertFalse(state.categoriesLoading)
        assertTrue(state.categories.isNotEmpty())
        assertEquals(
            state.summary?.totalMinor,
            state.categories.sumOf { it.amountMinor }
        )
        assertTrue(state.categories == state.categories.sortedByDescending { it.amountMinor })
    }

    @Test
    fun `startup SMS import is offered only once per screen lifetime`() {
        val vm = viewModel()

        assertTrue(vm.beginStartupImport())
        assertFalse(vm.beginStartupImport())
    }

    @Test
    fun `trend holds one point per recorded year oldest first`() = runTest {
        val state = viewModel().state.value

        assertEquals(listOf(2025, 2026), state.trend.map { it.year })
        assertEquals(40_082_500L, state.trend.first().amountMinor)
        assertEquals(49_177_500L, state.trend.last().amountMinor)
    }

    // --- F19 hidden years (HIDE-01..HIDE-15, D129) ---

    @Test
    fun `hiding a year drops its row, trend bar and total and lists it as hidden`() = runTest {
        val vm = viewModel()

        vm.hideYear(2025)

        val state = vm.state.value
        assertEquals(listOf(2026), state.summary?.years?.map { it.year })
        assertEquals(49_177_500L, state.summary?.totalMinor)
        assertEquals(listOf(2026), state.trend.map { it.year })
        assertEquals(setOf(2025), state.hiddenYears)
        assertEquals(listOf(2025), state.hiddenYearRows)
        assertEquals(setOf(2026), state.expandedYears)
    }

    @Test
    fun `unhiding restores row, trend, total and hidden section`() = runTest {
        val vm = viewModel()
        vm.hideYear(2025)

        vm.unhideYear(2025)

        val state = vm.state.value
        assertEquals(listOf(2026, 2025), state.summary?.years?.map { it.year })
        assertEquals(89_260_000L, state.summary?.totalMinor)
        assertEquals(listOf(2025, 2026), state.trend.map { it.year })
        assertTrue(state.hiddenYears.isEmpty())
        assertTrue(state.hiddenYearRows.isEmpty())
    }

    @Test
    fun `hiding the only visible year is refused with a clear message`() = runTest {
        val vm = TreeViewModel(
            repository = FakeTransactionRepository(initialHiddenYears = setOf(2025)),
            today = { YearMonth.of(2026, 11) }
        )

        vm.hideYear(2026)

        val state = vm.state.value
        assertEquals(
            "At least one year must stay visible. Show another year first.",
            state.notice
        )
        assertEquals(setOf(2025), state.hiddenYears)
        assertEquals(listOf(2026), state.summary?.years?.map { it.year })
        assertEquals(setOf(2026), state.expandedYears)

        vm.clearNotice()
        assertEquals(null, vm.state.value.notice)
    }

    @Test
    fun `opening home with current year hidden expands only the newest visible year`() = runTest {
        fun row(year: Int) = Fixtures.transactions.first { it.id == "d25_swiggy" }.copy(
            id = "row$year",
            occurredAt = LocalDateTime.of(year, 6, 15, 12, 0).atZone(AppZone).toInstant(),
            sourceSms = null
        )
        val repository = FakeTransactionRepository(
            Fixtures.transactions + listOf(row(2024), row(2023)),
            initialHiddenYears = setOf(2026)
        )
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })

        val state = vm.state.value
        assertEquals(listOf(2025, 2024, 2023), state.summary?.years?.map { it.year })
        assertEquals(setOf(2025), state.expandedYears)
        assertEquals(listOf(2026), state.hiddenYearRows)
    }

    @Test
    fun `current year hidden when a newer visible year exists still expands the newest visible`() = runTest {
        fun row(year: Int) = Fixtures.transactions.first { it.id == "d25_swiggy" }.copy(
            id = "row$year",
            occurredAt = LocalDateTime.of(year, 6, 15, 12, 0).atZone(AppZone).toInstant(),
            sourceSms = null
        )
        val repository = FakeTransactionRepository(
            Fixtures.transactions + listOf(row(2024), row(2027)),
            initialHiddenYears = setOf(2026)
        )
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })

        assertEquals(listOf(2027, 2025, 2024), vm.state.value.summary?.years?.map { it.year })
        assertEquals(setOf(2027), vm.state.value.expandedYears)
    }

    @Test
    fun `hiding the expanded year collapses it without auto-opening another`() = runTest {
        val vm = viewModel()
        vm.toggleYear(2026)
        vm.toggleYear(2025)
        assertEquals(setOf(2025), vm.state.value.expandedYears)

        vm.hideYear(2025)

        assertTrue(vm.state.value.expandedYears.isEmpty())
        assertEquals(listOf(2026), vm.state.value.summary?.years?.map { it.year })
    }

    @Test
    fun `categories totals exclude hidden years and match the visible total`() = runTest {
        val vm = viewModel()
        vm.hideYear(2025)

        vm.setView(TreeView.CATEGORIES)

        val state = vm.state.value
        assertEquals(49_177_500L, state.summary?.totalMinor)
        assertEquals(49_177_500L, state.categories.sumOf { it.amountMinor })
        assertEquals(listOf(2026), state.summary?.years?.map { it.year })
        assertTrue(state.categories.isNotEmpty())
    }

    @Test
    fun `hiding the selected categories year falls back to all time`() = runTest {
        val vm = viewModel()
        vm.setView(TreeView.CATEGORIES)
        vm.setCategoryPeriod(PeriodSelection.year(2025))
        assertEquals(40_082_500L, vm.state.value.categories.sumOf { it.amountMinor })

        vm.hideYear(2025)

        assertEquals(PeriodSelection.All, vm.state.value.categoryPeriod)
        assertEquals(49_177_500L, vm.state.value.categories.sumOf { it.amountMinor })
    }

    @Test
    fun `hiding a selected trends year falls back to all time`() = runTest {
        val vm = viewModel()
        vm.select(PeriodSelection.year(2025))

        vm.hideYear(2025)

        assertEquals(PeriodSelection.All, vm.state.value.selected)
    }

    @Test
    fun `trend shows the twelve newest visible years when a recent year is hidden`() = runTest {
        val rows = (2010..2024).map { year ->
            Fixtures.transactions.first { it.id == "d25_swiggy" }.copy(
                id = "y$year",
                occurredAt = LocalDateTime.of(year, 6, 15, 12, 0).atZone(AppZone).toInstant(),
                sourceSms = null
            )
        }
        val vm = TreeViewModel(
            repository = FakeTransactionRepository(rows),
            today = { YearMonth.of(2026, 11) }
        )

        vm.hideYear(2024)

        assertEquals((2012..2023).toList(), vm.state.value.trend.map { it.year })
        assertEquals(12, vm.state.value.trend.size)
    }

    @Test
    fun `edits and imports in a hidden year stay excluded until unhide then show in totals and trend`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })
        val newRow = Fixtures.transactions.first { it.id == "d25_swiggy" }.copy(
            id = "d25_imported",
            amountMinor = 100_000L,
            occurredAt = LocalDateTime.of(2025, 6, 15, 12, 0).atZone(AppZone).toInstant(),
            sourceSms = null
        )

        repository.addAll(listOf(newRow))
        repository.patch("d25_kims", direction = Direction.NON_EXPENSE)
        vm.refresh(showLoading = false)

        assertEquals(setOf(2025), vm.state.value.hiddenYears)
        assertEquals(listOf(2025), vm.state.value.hiddenYearRows)
        assertEquals(listOf(2026), vm.state.value.summary?.years?.map { it.year })
        assertEquals(49_177_500L, vm.state.value.summary?.totalMinor)
        assertEquals(listOf(2026), vm.state.value.trend.map { it.year })

        vm.unhideYear(2025)

        val state = vm.state.value
        assertEquals(listOf(2026, 2025), state.summary?.years?.map { it.year })
        val year2025 = state.summary?.years?.first { it.year == 2025 }
        assertEquals(40_072_500L, year2025?.amountMinor)
        assertEquals(89_250_000L, state.summary?.totalMinor)
        assertEquals(listOf(2025, 2026), state.trend.map { it.year })
        assertEquals(40_072_500L, state.trend.first().amountMinor)
    }

    @Test
    fun `hidden section omits hidden years without rows until an import arrives`() = runTest {
        val repository = FakeTransactionRepository()
        repository.hideYear(2025)
        val only2026 = repository.snapshot().filter { it.occurredAt.atZone(AppZone).year == 2026 }
        repository.restoreAll(only2026)
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })

        assertTrue(vm.state.value.hiddenYearRows.isEmpty())
        assertEquals(listOf(2026), vm.state.value.summary?.years?.map { it.year })

        val later = Fixtures.transactions.first { it.id == "d25_swiggy" }.copy(
            id = "later_2025",
            occurredAt = LocalDateTime.of(2025, 8, 15, 12, 0).atZone(AppZone).toInstant(),
            sourceSms = null
        )
        repository.addAll(listOf(later))
        vm.refresh(showLoading = false)

        assertEquals(listOf(2025), vm.state.value.hiddenYearRows)
        assertEquals(listOf(2026), vm.state.value.summary?.years?.map { it.year })
    }

    @Test
    fun `zero visible years leave home empty and keep the hidden set`() = runTest {
        val repository = FakeTransactionRepository(
            Fixtures.transactions,
            initialHiddenYears = setOf(2025)
        )
        val only2025 = repository.snapshot().filter { it.occurredAt.atZone(AppZone).year == 2025 }
        repository.restoreAll(only2025)
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })

        assertTrue(vm.state.value.summary?.years.orEmpty().isEmpty())
        assertEquals(0L, vm.state.value.summary?.totalMinor)
        assertTrue(vm.state.value.trend.isEmpty())
        assertEquals(setOf(2025), vm.state.value.hiddenYears)
        assertEquals(listOf(2025), vm.state.value.hiddenYearRows)
        assertTrue(vm.state.value.expandedYears.isEmpty())
    }

    @Test
    fun `refresh falls back to all time when the selected years become hidden outside the screen`() = runTest {
        // A backup restore or another entry point can change the hidden set between refreshes;
        // Q1 / HIDE-15: a hidden year must never remain a selectable period.
        val repository = FakeTransactionRepository()
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })
        vm.setView(TreeView.CATEGORIES)
        vm.select(PeriodSelection.year(2025))
        vm.setCategoryPeriod(PeriodSelection.year(2025))
        assertEquals(40_082_500L, vm.state.value.categories.sumOf { it.amountMinor })

        repository.hideYear(2025)
        vm.refresh(showLoading = false)

        val state = vm.state.value
        assertEquals(PeriodSelection.All, state.selected)
        assertEquals(PeriodSelection.All, state.categoryPeriod)
        assertEquals(setOf(2025), state.hiddenYears)
        assertEquals(listOf(2026), state.summary?.years?.map { it.year })
        // HIDE-03: the categories total drops the now-hidden year after the fallback to All.
        assertEquals(49_177_500L, state.categories.sumOf { it.amountMinor })
    }

    @Test
    fun `hiding a different year keeps the selected year and category period`() = runTest {
        val vm = viewModel()
        vm.select(PeriodSelection.year(2025))
        vm.setView(TreeView.CATEGORIES)
        vm.setCategoryPeriod(PeriodSelection.year(2025))

        vm.hideYear(2026)

        val state = vm.state.value
        assertEquals(PeriodSelection.year(2025), state.selected)
        assertEquals(PeriodSelection.year(2025), state.categoryPeriod)
        assertEquals(listOf(2025), state.summary?.years?.map { it.year })
        assertEquals(40_082_500L, state.summary?.totalMinor)
        assertEquals(40_082_500L, state.categories.sumOf { it.amountMinor })
    }

    @Test
    fun `refresh reports an error when the repository cannot be read`() = runTest {
        val repository = FailingRepository(FakeTransactionRepository(), failSummary = true)

        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })

        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals("Could not load totals. Check back in a moment.", state.error)
        assertNull(state.summary)
        assertTrue(state.trend.isEmpty())
    }

    @Test
    fun `a repository failure while hiding leaves the tree unchanged and shows the guard notice`() = runTest {
        val repository = FailingRepository(FakeTransactionRepository(), failHide = true)
        val vm = TreeViewModel(repository, today = { YearMonth.of(2026, 11) })

        vm.hideYear(2025)

        val state = vm.state.value
        assertEquals(
            "At least one year must stay visible. Show another year first.",
            state.notice
        )
        assertEquals(listOf(2026, 2025), state.summary?.years?.map { it.year })
        assertEquals(89_260_000L, state.summary?.totalMinor)
        assertTrue(state.hiddenYears.isEmpty())
        assertTrue(state.hiddenYearRows.isEmpty())
        vm.clearNotice()
        assertNull(vm.state.value.notice)
    }
}

/** Delegates to a real repository but can fail selected calls, like an I/O or storage error. */
private class FailingRepository(
    private val delegate: TransactionRepository,
    private val failSummary: Boolean = false,
    private val failHide: Boolean = false
) : TransactionRepository by delegate {
    override suspend fun summary(scope: Scope, year: Int?, month: Int?): ExpenseSummary {
        if (failSummary) error("summary unavailable")
        return delegate.summary(scope, year, month)
    }

    override suspend fun hideYear(year: Int): Boolean {
        if (failHide) error("visibility write failed")
        return delegate.hideYear(year)
    }
}
