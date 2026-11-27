package com.rajpachori.expensemanager.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

/** A source the user can attach to a manual transaction: cash or a known account. */
data class SourceOption(
    val label: String,
    val instrument: Instrument,
    val institution: Institution?,
)

val CashSource = SourceOption("Cash", Instrument.CASH, null)
val BankSource = SourceOption("Bank account", Instrument.BANK, null)

data class AddTransactionState(
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val sources: List<SourceOption> = listOf(CashSource, BankSource),
)

/**
 * Creates a manual transaction through the same repository as SMS imports. Manual
 * rows have no source SMS and a `manual_` id, so dedup never touches them. Known
 * accounts are derived from rows already imported from SMS.
 */
class AddTransactionViewModel(
    private val repository: TransactionRepository = AppGraph.transactions,
    private val prepareForRealData: suspend () -> Unit = { AppGraph.clearDemoIfNeeded() },
    private val now: () -> Instant = { Instant.now() },
) : ViewModel() {

    private val _state = MutableStateFlow(AddTransactionState())
    val state: StateFlow<AddTransactionState> = _state.asStateFlow()

    init {
        loadSources()
    }

    private fun loadSources() {
        viewModelScope.launch {
            val rows = runCatching { repository.snapshot() }.getOrDefault(emptyList())
            val accounts = rows
                .mapNotNull { it.institution }
                .distinctBy { it.id to it.accountSuffix }
                .map { institution ->
                    val instrument = rows
                        .filter { it.institution == institution }
                        .map { it.instrument }
                        .firstOrNull { it != Instrument.UNKNOWN && it != Instrument.CASH }
                        ?: Instrument.BANK
                    SourceOption(
                        label = institution.name +
                            (institution.accountSuffix?.let { " $it" } ?: ""),
                        instrument = instrument,
                        institution = institution,
                    )
                }
                .filter { it.label.isNotBlank() }
            _state.update { it.copy(sources = listOf(CashSource, BankSource) + accounts) }
        }
    }

    fun save(
        amountMinor: Long,
        merchant: String,
        category: Category,
        direction: Direction,
        notes: String,
        tag: String = "",
        occurredAt: Instant = now(),
        source: SourceOption = CashSource,
    ) {
        if (_state.value.saving || amountMinor <= 0 || merchant.isBlank()) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val result = runCatching {
                prepareForRealData()
                repository.addAll(
                    listOf(
                        Transaction(
                            id = "manual_" + UUID.randomUUID().toString().take(12),
                            merchant = merchant.trim(),
                            description = null,
                            amountMinor = amountMinor,
                            direction = direction,
                            instrument = source.instrument,
                            category = category,
                            institution = source.institution,
                            occurredAt = occurredAt,
                            notes = notes.trim(),
                            tag = tag.trim(),
                            parseStatus = ParseStatus.PARSED,
                        ),
                    ),
                )
            }
            _state.update { current ->
                result.fold(
                    onSuccess = { current.copy(saving = false, saved = true) },
                    onFailure = {
                        current.copy(
                            saving = false,
                            error = "Could not save the transaction.",
                        )
                    },
                )
            }
        }
    }
}
