package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountGateReport
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.accounts.AccountNumbers
import com.rajpachori.expensemanager.model.Transaction
import java.time.YearMonth

/** How far the last run got, so a restored draft reopens on the right screen state. */
enum class ReconcileStage {
    /** Statements parsed; the completeness verdict is on screen and matching has not run. */
    REVIEW,

    /** Statements parsed; the account gate and matching have not finished. */
    PARSED,

    /** The identity gate found rows without an account and asked the user to resolve them. */
    GATED,

    /** Matching finished; results and mismatches are on screen. */
    MATCHED,
}

/**
 * An account found in a statement that the catalogue does not know yet.
 *
 * [last4] is what the statement actually printed. A statement normally prints all four
 * digits; an SBI card prints `XXXX XXXX XXXX XX55`, so fewer arrive and the app has to ask
 * for the rest rather than invent an account from two digits (D90).
 */
data class PendingAccount(
    val bank: String,
    val kind: AccountKind,
    val last4: String,
) {
    val key: String get() = "$bank|${kind.name}|$last4"

    val display: String
        get() = if (kind == AccountKind.CREDIT_CARD) "$bank Card $last4" else "$bank $last4"

    /** True when the statement printed fewer than four digits and the user must complete it. */
    val needsLastFour: Boolean
        get() = AccountNumbers.digitsOf(last4).orEmpty().length < AccountNumbers.LENGTH
}

/**
 * The last reconciliation run, kept so leaving the screen does not discard it (D76) and so
 * an unfinished batch survives process death (D81).
 *
 * Before this existed, opening **Menu → Accounts** to add a missing account destroyed the
 * parsed batch, the resolve session and the results, so the workaround was "add every
 * account before starting". The draft holds everything needed to come back and continue:
 * the duration, the stage reached, the outcomes, the rows still to resolve, the accounts
 * waiting to be confirmed, and the statements required to re-run matching.
 */
data class ReconcileDraft(
    val from: YearMonth,
    val to: YearMonth,
    val stage: ReconcileStage = ReconcileStage.PARSED,
    val outcomes: List<ReconcileOutcome> = emptyList(),
    val mismatches: List<Transaction> = emptyList(),
    val pendingStatements: List<ParsedStatement> = emptyList(),
    val pendingFailures: List<ReconcileOutcome> = emptyList(),
    val gate: AccountGateReport? = null,
    val newAccounts: List<PendingAccount> = emptyList(),
) {
    val isEmpty: Boolean
        get() = outcomes.isEmpty() &&
            mismatches.isEmpty() &&
            pendingStatements.isEmpty() &&
            pendingFailures.isEmpty() &&
            gate == null &&
            newAccounts.isEmpty()

    /**
     * The statements a re-run would match again (F16-S04). After a finished run they come
     * from the outcomes, because a completed run used to clear `pendingStatements` and left
     * nothing to re-match from.
     */
    val statementsForRerun: List<ParsedStatement>
        get() = when (stage) {
            ReconcileStage.MATCHED -> outcomes.filter { it.error == null }.map { it.file }
            ReconcileStage.REVIEW, ReconcileStage.PARSED, ReconcileStage.GATED -> pendingStatements
        }

    /**
     * Drops rows that no longer exist, so a restored draft never offers a mismatch for a
     * transaction the user deleted in the meantime. An empty group disappears with them.
     */
    fun pruned(existingIds: Set<String>): ReconcileDraft {
        val keptRows = mismatches.filter { it.id in existingIds }
        val prunedGate = gate?.let { report ->
            val groups = report.groups.mapNotNull { group ->
                val kept = group.transactions.filter { it.id in existingIds }
                if (kept.isEmpty()) null else group.copy(transactions = kept)
            }
            if (groups.isEmpty()) null else report.copy(groups = groups)
        }
        return copy(mismatches = keptRows, gate = prunedGate)
    }
}

/**
 * The accounts a dialog still has to ask about, or null when there is nothing to ask (D98).
 *
 * The add-accounts dialog is opened by *having* accounts to confirm, not by a stored flag:
 * a draft saved after a finished run holds an empty list, and treating that as "show the
 * dialog" popped an empty `Add new accounts?` over an untouched screen, whose Cancel threw
 * away the batch. Keeping the decision here makes it one rule instead of a null-check at
 * each call site.
 */
internal fun pendingConfirmations(
    found: List<PendingAccount>,
    isKnown: (PendingAccount) -> Boolean,
): List<PendingAccount>? = found.filterNot(isKnown).takeIf { it.isNotEmpty() }

/** Session-scoped holder for the draft; reset only when the run itself is discarded. */
class ReconcileDraftStore {

    var draft: ReconcileDraft? = null
        private set

    /** A run found on disk at launch, waiting for the user to resume or discard it (D81). */
    var pendingRestore: ReconcileDraft? = null
        private set

    val hasDraft: Boolean
        get() = draft != null

    /** Called after every save so the caller can mirror the draft to disk (D81). */
    var onSave: ((ReconcileDraft?) -> Unit)? = null

    fun save(draft: ReconcileDraft) {
        this.draft = if (draft.isEmpty) null else draft
        onSave?.invoke(this.draft)
    }

    fun clear() {
        draft = null
        onSave?.invoke(null)
    }

    /** Seeds the pending slot from storage without writing anything back. */
    fun restore(restored: ReconcileDraft?) {
        pendingRestore = restored
    }

    /** Claims the restored run, so the banner does not come back this session. */
    fun takePendingRestore(): ReconcileDraft? {
        val restored = pendingRestore
        pendingRestore = null
        return restored
    }
}
