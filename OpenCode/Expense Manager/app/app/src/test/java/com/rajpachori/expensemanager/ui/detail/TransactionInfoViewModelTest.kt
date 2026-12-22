package com.rajpachori.expensemanager.ui.detail

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.Direction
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

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionInfoViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        id: String = "j26_kims",
        repository: FakeTransactionRepository = FakeTransactionRepository()
    ) = TransactionInfoViewModel(id, repository)

    @Test
    fun `loads the requested transaction`() = runTest {
        val state = viewModel().state.value

        assertFalse(state.loading)
        assertEquals("Kims Hospital B", state.transaction?.merchant)
        assertEquals(49_900L, state.transaction?.amountMinor)
        assertEquals("Medicine", state.transaction?.notes)
    }

    @Test
    fun `missing id is reported rather than invented`() = runTest {
        val state = viewModel(id = "nope").state.value

        assertTrue(state.missing)
        assertEquals(null, state.transaction)
    }

    @Test
    fun `edit saves the four permitted fields and leaves the amount alone`() = runTest {
        val vm = viewModel()

        vm.update(
            category = Categories.Dining,
            direction = Direction.NON_EXPENSE,
            merchant = "Kims Hospital",
            notes = "  Lunch after discharge  "
        )

        val updated = vm.state.value.transaction!!
        assertEquals(Categories.Dining, updated.category)
        assertEquals(Direction.NON_EXPENSE, updated.direction)
        assertEquals("Kims Hospital", updated.merchant)
        assertEquals("Lunch after discharge", updated.notes)
        assertTrue(updated.userEdited)
        assertEquals(49_900L, updated.amountMinor)
    }

    @Test
    fun `direction toggle changes the totals other screens will read`() = runTest {
        val repository = FakeTransactionRepository()
        val vm = viewModel(repository = repository)

        vm.setDirection(Direction.NON_EXPENSE)

        assertEquals(Direction.NON_EXPENSE, vm.state.value.transaction?.direction)
        // Kims was ₹499 of June spending; as Non Expense it no longer contributes.
        assertEquals(
            13_241_800L - 49_900L,
            repository.summary(Scope.MONTH, year = 2026, month = 6).totalMinor
        )
    }

    @Test
    fun `delete soft deletes and raises the navigation signal`() = runTest {
        val repository = FakeTransactionRepository()
        val vm = viewModel(repository = repository)

        vm.delete()

        assertTrue(vm.state.value.deleted)
        assertEquals(null, repository.transaction("j26_kims"))
        // Still counted nowhere, but the row is hidden rather than vanished from storage.
        assertFalse(repository.transactions(Scope.MONTH, year = 2026, month = 6).any { it.id == "j26_kims" })
    }

    // --- F19 hidden years (HIDE-11, HIDE-12, HIDE-14, AC-19, AC-20, D129) ---

    @Test
    fun `a transaction in a hidden year still opens`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val state = viewModel(id = "d25_kims", repository = repository).state.value

        assertEquals(false, state.missing)
        assertEquals("Kims Hospital B", state.transaction?.merchant)
        assertEquals(110_000L, state.transaction?.amountMinor)
        assertEquals(setOf(2025), repository.hiddenYears())
    }

    @Test
    fun `editing a hidden-year transaction keeps the year hidden and shows after unhide`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))
        val vm = viewModel(id = "d25_kims", repository = repository)

        vm.setDirection(Direction.NON_EXPENSE)

        assertEquals(setOf(2025), repository.hiddenYears())
        assertEquals(49_177_500L, repository.summary().totalMinor)
        assertEquals(0L, repository.summary(Scope.YEAR, year = 2025).totalMinor)

        repository.unhideYear(2025)

        assertEquals(39_972_500L, repository.summary(Scope.YEAR, year = 2025).totalMinor)
        assertEquals(89_150_000L, repository.summary().totalMinor)
    }
}
