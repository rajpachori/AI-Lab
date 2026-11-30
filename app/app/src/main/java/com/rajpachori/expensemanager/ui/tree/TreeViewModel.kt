package com.rajpachori.expensemanager.ui.tree

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.CategoryTotal
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.YearTotal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

enum class TreeView { PERIODS, CATEGORIES }

/** One bar in the yearly spending trend. */
data class TrendPoint(
    val year: Int,
    val amountMinor: Long,
)

data class TreeUiState(
    val summary: ExpenseSummary? = null,
    val expandedYears: Set<Int> = emptySet(),
    val selected: PeriodSelection = PeriodSelection.All,
    val loading: Boolean = true,
    val error: String? = null,
    val view: TreeView = TreeView.PERIODS,
    val categoryPeriod: PeriodSelection = PeriodSelection.All,
    val categories: List<CategoryTotal> = emptyList(),
    val categoriesLoading: Boolean = false,
    val trend: List<TrendPoint> = emptyList(),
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

    /**
     * Inbox import is a startup action, not a screen-refresh action: the first resume
     * that sees READ_SMS granted consumes this flag; later resumes only refresh totals.
     * Without it the "Importing bank SMS" overlay returns whenever the tree is revisited.
     */
    private var startupImportStarted = false

    fun beginStartupImport(): Boolean {
        if (startupImportStarted) return false
        startupImportStarted = true
        return true
    }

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
                            trend = buildTrend(summary.years),
                            // A refresh must not undo what the user has opened.
                            expandedYears = if (loadedOnce) {
                                current.expandedYears
                            } else {
                                defaultExpandedYears(years, today().year)
                            },
                        )
                    }
                    loadedOnce = true
                    if (_state.value.view == TreeView.CATEGORIES) {
                        loadCategoryTotals(showLoading = false)
                    }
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

    /** Up to the last twelve years, oldest first, including years with zero spending. */
    private fun buildTrend(years: List<YearTotal>): List<TrendPoint> =
        years.sortedBy { it.year }
            .takeLast(12)
            .map { TrendPoint(year = it.year, amountMinor = it.amountMinor) }

    fun toggleAll() {
        val years = _state.value.summary?.years?.map { it.year } ?: return
        _state.update { it.copy(expandedYears = withAllToggled(years, it.expandedYears)) }
    }

    fun setView(view: TreeView) {
        if (_state.value.view == view) return
        _state.update { it.copy(view = view) }
        if (view == TreeView.CATEGORIES) {
            loadCategoryTotals()
        }
    }

    fun loadCategoryTotals(showLoading: Boolean = true) {
        viewModelScope.launch {
            if (showLoading) {
                _state.update { it.copy(categoriesLoading = true) }
            }
            val period = _state.value.categoryPeriod
            runCatching {
                repository.transactions(period.scope, period.year, period.month)
            }
                .onSuccess { rows ->
                    val totals = rows
                        .filter {
                            it.direction == Direction.EXPENSE && it.category.iconKey != "refund"
                        }
                        .groupBy { it.category }
                        .map { (category, categoryRows) ->
                            CategoryTotal(
                                category = category,
                                amountMinor = categoryRows.sumOf { it.contributionMinor },
                                count = categoryRows.size,
                            )
                        }
                        .filter { it.count > 0 }
                        .sortedByDescending { it.amountMinor }
                    _state.update {
                        it.copy(categories = totals, categoriesLoading = false)
                    }
                }
                .onFailure {
                    _state.update { it.copy(categoriesLoading = false) }
                }
        }
    }

    fun setCategoryPeriod(period: PeriodSelection) {
        if (_state.value.categoryPeriod == period) return
        _state.update { it.copy(categoryPeriod = period) }
        loadCategoryTotals()
    }

    /** Selection is kept so the row stays tinted when the user comes back from the list. */
    fun select(period: PeriodSelection) {
        _state.update { it.copy(selected = period) }
    }
}
