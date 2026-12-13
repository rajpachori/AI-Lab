package com.rajpachori.expensemanager.data.reconcile

/**
 * One selected file's completeness, shown before matching starts (F17-S01, D85).
 *
 * The parsers already produce this: [ParsedStatement.control] reports the independent
 * balance-chain or transaction-line check, and a file that never parsed arrives as a
 * [ReconcileOutcome] carrying an error. Nothing is recomputed here — the point is to
 * surface it *before* matching, so a weak file is explained rather than only blocking the
 * mismatch Excel at the end.
 */
data class StatementVerdict(
    val fileName: String,
    val rows: Int,
    val ok: Boolean,
    val detail: String,
    val offending: String? = null,
)

object StatementVerdicts {

    /**
     * Statements that parsed plus files that did not, in that order. A statement without a
     * control is treated as complete: the check is an extra signal, not a requirement, and
     * inventing a failure for it would reject files the parsers accepted.
     */
    fun of(
        statements: List<ParsedStatement>,
        failures: List<ReconcileOutcome> = emptyList(),
    ): List<StatementVerdict> {
        val read = statements.map { statement ->
            val control = statement.control
            StatementVerdict(
                fileName = statement.fileName,
                rows = statement.rows.size,
                ok = control?.ok != false,
                detail = control?.detail ?: "${statement.rows.size} rows read.",
                offending = control?.offending,
            )
        }
        val skipped = failures.map { failure ->
            StatementVerdict(
                fileName = failure.file.fileName,
                rows = 0,
                ok = false,
                detail = failure.error ?: "This file could not be read.",
            )
        }
        return read + skipped
    }

    /** "3 of 4 statements read completely · 1 needs attention" */
    fun summary(verdicts: List<StatementVerdict>): String {
        if (verdicts.isEmpty()) return "No statements selected."
        val complete = verdicts.count { it.ok }
        val incomplete = verdicts.size - complete
        val noun = if (verdicts.size == 1) "statement" else "statements"
        val head = "$complete of ${verdicts.size} $noun read completely"
        return if (incomplete == 0) {
            head
        } else {
            head + " · " + if (incomplete == 1) "1 needs attention" else "$incomplete need attention"
        }
    }
}
