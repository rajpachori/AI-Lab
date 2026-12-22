package com.rajpachori.expensemanager.ui.search

import com.rajpachori.expensemanager.data.FakeTransactionRepository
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
class SearchViewModelTest {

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
    fun `hidden year rows are still returned for search`() = runTest {
        val repository = FakeTransactionRepository(initialHiddenYears = setOf(2025))

        val state = SearchViewModel(repository).state.value

        assertFalse(state.loading)
        assertEquals(71, state.rows.size)
        assertTrue(state.rows.any { it.id == "d25_kims" })
        assertTrue(state.rows.any { it.id == "d25_swiggy" })
    }

    @Test
    fun `soft-deleted rows stay out of search`() = runTest {
        val repository = FakeTransactionRepository()
        repository.delete("d25_kims")

        val state = SearchViewModel(repository).state.value

        assertEquals(70, state.rows.size)
        assertFalse(state.rows.any { it.id == "d25_kims" })
    }
}
