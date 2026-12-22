package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.PaymentSource
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.Transaction

/**
 * The seam between screens and storage (D10). Today the only implementation is
 * [FakeTransactionRepository]; Room lands in S9 and the HTTP one in S12, both
 * behind this interface so no screen changes.
 *
 * Every method is `suspend` on purpose: the HTTP implementation will be, and a
 * different signature would force a screen rewrite later.
 *
 * Shapes are fixed by docs/api-contract.md; do not add fields locally.
 */
interface TransactionRepository {

    /**
     * The tree payload for [scope]. The full year/month list is always returned so
     * the tree can stay expanded; [ExpenseSummary.totalMinor] reflects the scope.
     */
    suspend fun summary(
        scope: Scope = Scope.ALL,
        year: Int? = null,
        month: Int? = null
    ): ExpenseSummary

    /**
     * Rows for a period, newest first (TXN-08). Includes income and transfers.
     * Hidden Home years are excluded from every period (HIDE-02..HIDE-05, D129); use
     * [searchableTransactions] to read every live row for Search (HIDE-14).
     */
    suspend fun transactions(
        scope: Scope = Scope.ALL,
        year: Int? = null,
        month: Int? = null
    ): List<Transaction>

    /** Live rows for global Search, including hidden years (HIDE-14), newest first. */
    suspend fun searchableTransactions(): List<Transaction>

    suspend fun transaction(id: String): Transaction?

    /**
     * Partial update of the user-editable fields (D03, D04, D06). Amount, currency
     * and the source SMS are absent by design — they are immutable.
     */
    suspend fun patch(
        id: String,
        category: Category? = null,
        direction: Direction? = null,
        notes: String? = null,
        tag: String? = null,
        merchant: String? = null,
        source: PaymentSource? = null
    ): Transaction?

    /**
     * Soft delete (D06): the row stays in storage with `deleted = true` and disappears
     * from every list and total. Returns false when the id is unknown or already gone.
     */
    suspend fun delete(id: String): Boolean

    /**
     * Inserts SMS-imported rows, skipping any whose [Transaction.dedupKey] is already
     * stored (SMS-09, AC-10). Idempotent: re-importing the same batch returns 0.
     * Existing rows are never overwritten, so a re-import cannot undo a user edit (D03).
     */
    suspend fun addAll(incoming: List<Transaction>): Int

    /**
     * Removes every row and every dedup identity. Used exactly once, when the first
     * real SMS import replaces the seeded demo data (product decision, S10). Not a
     * user-facing action.
     */
    suspend fun clearAll()

    /** All rows including soft-deleted tombstones, for backup/export. */
    suspend fun snapshot(): List<Transaction>

    /**
     * Replaces the whole local set with an imported backup. Tombstones are restored
     * too, so SMS re-import cannot recreate a transaction deleted before the backup.
     * Replacing rows never changes the hidden-year set (HIDE-11).
     */
    suspend fun restoreAll(incoming: List<Transaction>)

    /** The calendar years hidden from Home (D129, HIDE-01..HIDE-15). */
    suspend fun hiddenYears(): Set<Int>

    /**
     * Hides [year] when at least one visible year remains (HIDE-08). Returns false when
     * the guard refuses it, leaving the hidden set unchanged.
     */
    suspend fun hideYear(year: Int): Boolean

    /** Adds [year] back to Home (HIDE-07). */
    suspend fun unhideYear(year: Int)

    /** Hidden years that currently have live transactions, newest first (Q7). */
    suspend fun hiddenYearsWithTransactions(): List<Int>

    /**
     * Restores rows and the snapshot's hidden-year set from a JSON backup (HIDE-10,
     * D62). Unlike [restoreAll], the backup's visibility replaces the stored one.
     */
    suspend fun restoreBackup(incoming: List<Transaction>, hiddenYears: Set<Int>)
}
