package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountGateReport
import com.rajpachori.expensemanager.model.Transaction
import java.time.YearMonth

/**
 * The last reconciliation run, kept in memory so leaving the screen does not discard it
 * (D76).
 *
 * Before this existed, opening **Menu → Accounts** to add a missing account destroyed the
 * parsed batch, the resolve session and the results, so the workaround was "add every
 * account before starting". The draft holds everything needed to come back and continue:
 * the duration, the outcomes, the rows still to resolve, and the statements required to
 * re-run matching after an assignment.
 */
data class ReconcileDraft(
    val from: YearMonth,
    val to: YearMonth,
    val outcomes: List<ReconcileOutcome>,
    val mismatches: List<Transaction>,
    val pendingStatements: List<ParsedStatement>,
    val pendingFailures: List<ReconcileOutcome>,
    val gate: AccountGateReport?,
) {
    val isEmpty: Boolean
        get() = outcomes.isEmpty() &&
            mismatches.isEmpty() &&
            pendingStatements.isEmpty() &&
            pendingFailures.isEmpty() &&
            gate == null
}

/** Session-scoped holder for the draft; reset only when the run itself is discarded. */
class ReconcileDraftStore {
    var draft: ReconcileDraft? = null
        private set

    val hasDraft: Boolean
        get() = draft != null

    fun save(draft: ReconcileDraft) {
        this.draft = if (draft.isEmpty) null else draft
    }

    fun clear() {
        draft = null
    }
}
