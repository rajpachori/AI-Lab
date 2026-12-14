package com.rajpachori.expensemanager.ui.tree

import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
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
}
