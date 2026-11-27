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
        month: Int? = null,
    ): ExpenseSummary

    /** Rows for a period, newest first (TXN-08). Includes income and transfers. */
    suspend fun transactions(
        scope: Scope = Scope.ALL,
        year: Int? = null,
        month: Int? = null,
    ): List<Transaction>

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
        source: PaymentSource? = null,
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
     */
    suspend fun restoreAll(incoming: List<Transaction>)
}
