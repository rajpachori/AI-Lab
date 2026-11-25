package com.rajpachori.expensemanager.ui.tree

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.PeriodSelection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class TreeUiState(
    val summary: ExpenseSummary? = null,
    val expandedYears: Set<Int> = emptySet(),
    val selected: PeriodSelection = PeriodSelection.All,
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * The tree reads one payload — `summary()` — and derives every row from it, which is
 * why a month total can never disagree with its year (TREE-02, TREE-08). The interface
 * is suspend so the HTTP/Room implementations slot in unchanged.
 *
 * [today] is injectable so the "current year is expanded" rule is testable without
 * depending on the wall clock.
 */
class TreeViewModel(
    private val repository: TransactionRepository = AppGraph.transactions,
    private val today: () -> YearMonth = { YearMonth.now(AppZone) },
) : ViewModel() {

    private val _state = MutableStateFlow(TreeUiState())
    val state: StateFlow<TreeUiState> = _state.asStateFlow()

    private var loadedOnce = false

    init {
        refresh()
    }

    fun refresh(showLoading: Boolean = true) {
        viewModelScope.launch {
            _state.update { it.copy(loading = showLoading || it.loading, error = null) }
            runCatching { repository.summary() }
                .onSuccess { summary ->
                    val years = summary.years.map { it.year }
                    _state.update { current ->
                        current.copy(
                            summary = summary,
                            loading = false,
                            // A refresh must not undo what the user has opened.
                            expandedYears = if (loadedOnce) {
                                current.expandedYears
                            } else {
                                defaultExpandedYears(years, today().year)
                            },
                        )
                    }
                    loadedOnce = true
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = "Could not load totals. Check back in a moment.",
                        )
                    }
                }
        }
    }

    fun toggleYear(year: Int) {
        _state.update { it.copy(expandedYears = withYearToggled(it.expandedYears, year)) }
    }

    fun toggleAll() {
        val years = _state.value.summary?.years?.map { it.year } ?: return
        _state.update { it.copy(expandedYears = withAllToggled(years, it.expandedYears)) }
    }

    /** Selection is kept so the row stays tinted when the user comes back from the list. */
    fun select(period: PeriodSelection) {
        _state.update { it.copy(selected = period) }
    }
}
