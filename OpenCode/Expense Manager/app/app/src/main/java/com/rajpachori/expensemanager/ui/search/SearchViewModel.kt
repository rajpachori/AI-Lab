package com.rajpachori.expensemanager.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val rows: List<Transaction> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

/** Loads every live row once and lets the screen filter in memory as the user types. */
class SearchViewModel(
    private val repository: TransactionRepository = AppGraph.transactions,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching { repository.transactions(Scope.ALL) }
                .onSuccess { rows ->
                    _state.update { it.copy(rows = rows, loading = false, error = null) }
                }
                .onFailure {
                    _state.update {
                        it.copy(loading = false, error = "Could not load transactions.")
                    }
                }
        }
    }
}
