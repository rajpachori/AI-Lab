package com.rajpachori.expensemanager.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransactionListUiState(
    val period: PeriodSelection,
    val summary: ExpenseSummary? = null,
    val rows: List<Transaction> = emptyList(),
    val filter: TransactionFilter = TransactionFilter(),
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * One ViewModel per navigation entry, seeded with the period the tree passed through
 * (TXN-01). Changing the period from the dropdown reloads both the total and the rows
 * from the same repository call pair, so a header can never describe a different
 * period than the list (TXN-02).
 *
 * The optional [TransactionFilter] is applied over the period rows, and the total is
 * recalculated from those same rows so the ring, the list and the export agree.
 */
class TransactionListViewModel(
    initialPeriod: PeriodSelection,
    private val repository: TransactionRepository = AppGraph.transactions,
    private val categoryId: String? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(TransactionListUiState(period = initialPeriod))
    val state: StateFlow<TransactionListUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(initialPeriod)
    }

    fun selectPeriod(period: PeriodSelection) {
        if (categoryId != null) return
        if (period == _state.value.period) return
        _state.update { it.copy(period = period, loading = true, error = null) }
        load(period)
    }

    fun applyFilter(filter: TransactionFilter) {
        if (filter == _state.value.filter) return
        _state.update { it.copy(filter = filter) }
        load(_state.value.period, showLoading = false)
    }

    fun clearFilter() {
        if (!_state.value.filter.isActive) return
        _state.update { it.copy(filter = TransactionFilter()) }
        load(_state.value.period, showLoading = false)
    }

    fun retry() {
        load(_state.value.period)
    }

    /**
     * Reloads the current period. Called when the screen resumes, so an edit or delete
     * made in Transaction Info is reflected here (INFO-04, TREE-08).
     */
    fun refresh(showLoading: Boolean = false) {
        load(_state.value.period, showLoading = showLoading)
    }

    private fun load(period: PeriodSelection, showLoading: Boolean = true) {
        // Switching periods quickly must not let an older response overwrite a newer one.
        loadJob?.cancel()
        val filter = _state.value.filter
        loadJob = viewModelScope.launch {
            if (showLoading) {
                _state.update { it.copy(loading = true, error = null) }
            }
            runCatching {
                val summary = repository.summary(period.scope, period.year, period.month)
                val rows = repository.transactions(period.scope, period.year, period.month)
                    .filter { categoryId == null || it.category.id == categoryId }
                    .filter { filter.matches(it) }
                val scoped = summary.copy(
                    totalMinor = rows.sumOf { it.contributionMinor },
                )
                scoped to rows
            }.onSuccess { (summary, rows) ->
                if (_state.value.period != period) return@onSuccess
                _state.update {
                    it.copy(summary = summary, rows = rows, loading = false, error = null)
                }
            }.onFailure {
                if (_state.value.period != period) return@onFailure
                _state.update {
                    it.copy(
                        loading = false,
                        error = "Could not load transactions. Try again.",
                    )
                }
            }
        }
    }
}
