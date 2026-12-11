package com.rajpachori.expensemanager.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransactionInfoUiState(
    val transaction: Transaction? = null,
    val loading: Boolean = true,
    val missing: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
    val sources: List<SourceAccount> = listOf(SourceAccount.Cash, SourceAccount.Bank),
)

/**
 * Transaction Info owns the four editable fields from D06 (category, merchant,
 * direction, notes) and the soft delete. Amount, currency and the source SMS are not
 * exposed: they come from the message and must not drift (INFO-06).
 */
class TransactionInfoViewModel(
    private val transactionId: String,
    private val repository: TransactionRepository = AppGraph.transactions,
) : ViewModel() {

    private val _state = MutableStateFlow(TransactionInfoUiState())
    val state: StateFlow<TransactionInfoUiState> = _state.asStateFlow()

    init {
        load()
        loadSources()
    }

    private fun loadSources() {
        viewModelScope.launch {
            val sources = SourceAccount.all(repository) { AppGraph.accountLabel(it) }
            _state.update { it.copy(sources = sources) }
        }
    }

    fun load() {
        viewModelScope.launch {
            runCatching { repository.transaction(transactionId) }
                .onSuccess { transaction ->
                    _state.update {
                        it.copy(
                            transaction = transaction,
                            loading = false,
                            missing = transaction == null,
                            error = null,
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = "Could not load this transaction.",
                        )
                    }
                }
        }
    }

    fun update(
        category: Category? = null,
        direction: Direction? = null,
        merchant: String? = null,
        notes: String? = null,
        tag: String? = null,
        source: SourceAccount? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.patch(
                    id = transactionId,
                    category = category,
                    direction = direction,
                    merchant = merchant,
                    notes = notes,
                    tag = tag,
                    source = source?.toPaymentSource(),
                )
            }.onSuccess { updated ->
                if (updated != null) {
                    _state.update { it.copy(transaction = updated, error = null) }
                }
            }.onFailure {
                _state.update { it.copy(error = "Could not save the change. Try again.") }
            }
        }
    }

    fun setDirection(direction: Direction) = update(direction = direction)

    /** Soft delete, no confirmation dialog by product decision (D22). */
    fun delete() {
        viewModelScope.launch {
            runCatching { repository.delete(transactionId) }
                .onSuccess { _state.update { it.copy(deleted = true) } }
                .onFailure {
                    _state.update { it.copy(error = "Could not delete the transaction.") }
                }
        }
    }
}
