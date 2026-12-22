package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.MonthTotal
import com.rajpachori.expensemanager.model.PaymentSource
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.model.YearTotal
import java.time.ZonedDateTime

/**
 * In-memory implementation of [TransactionRepository]. AppGraph composes it with a
 * [com.rajpachori.expensemanager.data.storage.TransactionFileStorage] write-through
 * callback, so the same class serves tests and the installed app.
 * All totals are computed from the rows — never hardcoded — so the inclusion rules
 * (D01/D02) are what the tests actually prove.
 *
 * Hidden Home years (D129) live here as a view filter only: rows are never deleted or
 * rewritten by hiding, and every mutation keeps the hidden-year set unchanged
 * (HIDE-11, HIDE-13). `hiddenYears` is a separate concern from the stored rows,
 * persisted with the snapshot by AppGraph.
 *
 * Not thread-safe: imports are serialized by [com.rajpachori.expensemanager.data.sms.SmsImportCoordinator],
 * and edits happen on the main thread.
 */
class FakeTransactionRepository(
    initial: List<Transaction> = Fixtures.transactions,
    initialHiddenYears: Set<Int> = emptySet(),
    private val onVisibilityChanged: ((Set<Int>) -> Unit)? = null,
    private val onChanged: ((List<Transaction>) -> Unit)? = null
) : TransactionRepository {

    private val rows: MutableMap<String, Transaction> = initial.associateBy { it.id }.toMutableMap()

    /** Every identity already in storage, so an import is O(1) per message. */
    private val dedupIndex: MutableSet<String> =
        initial.mapNotNull { it.dedupKey }.toMutableSet()

    private val hidden: MutableSet<Int> = initialHiddenYears.toMutableSet()

    override suspend fun summary(scope: Scope, year: Int?, month: Int?): ExpenseSummary {
        val tree = buildTree().filterNot { it.year in hidden }
        val total = when (scope) {
            Scope.ALL -> tree.sumOf { it.amountMinor }

            Scope.YEAR -> tree.firstOrNull { it.year == year }?.amountMinor ?: 0L

            Scope.MONTH -> tree.firstOrNull { it.year == year }
                ?.months?.firstOrNull { it.month == month }?.amountMinor ?: 0L
        }
        return ExpenseSummary(scope = scope, totalMinor = total, years = tree)
    }

    override suspend fun transactions(scope: Scope, year: Int?, month: Int?): List<Transaction> = rows.values
        .asSequence()
        .filterNot { it.deleted }
        .filterNot { it.local().year in hidden }
        .filter { inScope(it, scope, year, month) }
        .sortedWith(compareByDescending<Transaction> { it.occurredAt }.thenByDescending { it.id })
        .toList()

    override suspend fun searchableTransactions(): List<Transaction> = rows.values
        .asSequence()
        .filterNot { it.deleted }
        .sortedWith(compareByDescending<Transaction> { it.occurredAt }.thenByDescending { it.id })
        .toList()

    override suspend fun transaction(id: String): Transaction? = rows[id]?.takeUnless { it.deleted }

    override suspend fun patch(
        id: String,
        category: Category?,
        direction: Direction?,
        notes: String?,
        tag: String?,
        merchant: String?,
        source: PaymentSource?
    ): Transaction? {
        val current = rows[id]?.takeUnless { it.deleted } ?: return null
        val updated = current.copy(
            category = category ?: current.category,
            direction = direction ?: current.direction,
            notes = notes?.trim() ?: current.notes,
            tag = tag?.trim() ?: current.tag,
            merchant = merchant?.trim()?.ifEmpty { current.merchant } ?: current.merchant,
            instrument = source?.instrument ?: current.instrument,
            institution = if (source != null) source.institution else current.institution,
            userEdited = true
        )
        rows[id] = updated
        commit()
        return updated
    }

    override suspend fun delete(id: String): Boolean {
        val current = rows[id]?.takeUnless { it.deleted } ?: return false
        rows[id] = current.copy(deleted = true, userEdited = true)
        commit()
        return true
    }

    override suspend fun addAll(incoming: List<Transaction>): Int {
        var inserted = 0
        incoming.forEach { transaction ->
            val key = transaction.dedupKey
            val duplicate = if (key != null) {
                !dedupIndex.add(key)
            } else {
                rows.containsKey(transaction.id)
            }
            if (!duplicate) {
                rows[transaction.id] = transaction
                inserted++
            }
        }
        if (inserted > 0) commit()
        return inserted
    }

    override suspend fun clearAll() {
        if (rows.isNotEmpty() || dedupIndex.isNotEmpty()) {
            rows.clear()
            dedupIndex.clear()
            commit()
        }
    }

    private fun commit() {
        onChanged?.invoke(rows.values.toList())
    }

    override suspend fun snapshot(): List<Transaction> = rows.values.toList()

    override suspend fun restoreAll(incoming: List<Transaction>) {
        replaceRows(incoming)
        commit()
    }

    override suspend fun hiddenYears(): Set<Int> = hidden.toSet()

    override suspend fun hideYear(year: Int): Boolean {
        val next = HiddenYearRules.hide(year, liveStoredYears(), hidden) ?: return false
        hidden.clear()
        hidden.addAll(next)
        onVisibilityChanged?.invoke(hidden.toSet())
        return true
    }

    override suspend fun unhideYear(year: Int) {
        if (hidden.remove(year)) {
            onVisibilityChanged?.invoke(hidden.toSet())
        }
    }

    override suspend fun hiddenYearsWithTransactions(): List<Int> = HiddenYearRules.hiddenWithTransactions(hidden, liveStoredYears())

    override suspend fun restoreBackup(incoming: List<Transaction>, hiddenYears: Set<Int>) {
        replaceRows(incoming)
        hidden.clear()
        hidden.addAll(hiddenYears)
        commit()
        onVisibilityChanged?.invoke(hidden.toSet())
    }

    private fun replaceRows(incoming: List<Transaction>) {
        rows.clear()
        dedupIndex.clear()
        incoming.forEach { transaction ->
            rows[transaction.id] = transaction
            transaction.dedupKey?.let(dedupIndex::add)
        }
    }

    private fun liveStoredYears(): List<Int> = rows.values
        .asSequence()
        .filterNot { it.deleted }
        .map { it.local().year }
        .toList()

    private fun buildTree(): List<YearTotal> {
        val live = rows.values.filterNot { it.deleted }

        return live
            .groupBy { it.local().year }
            .map { (year, yearRows) ->
                val months = yearRows
                    .groupBy { it.local().monthValue }
                    .map { (month, monthRows) ->
                        MonthTotal(month = month, amountMinor = monthRows.sumOf { it.contributionMinor })
                    }
                    .sortedByDescending { it.month }
                YearTotal(year = year, amountMinor = months.sumOf { it.amountMinor }, months = months)
            }
            .sortedByDescending { it.year }
    }

    private fun inScope(transaction: Transaction, scope: Scope, year: Int?, month: Int?): Boolean {
        val local = transaction.local()
        return when (scope) {
            Scope.ALL -> true
            Scope.YEAR -> local.year == year
            Scope.MONTH -> local.year == year && local.monthValue == month
        }
    }

    private fun Transaction.local(): ZonedDateTime = occurredAt.atZone(AppZone)
}
