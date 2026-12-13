package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * A statement layout. The bank and the product live here rather than in `ParsedStatement`,
 * because matching, the identity gate and the reconciler all need to know which account a
 * row belongs to before the account is confirmed (D86).
 */
enum class StatementKind(
    val bank: String,
    val isCard: Boolean,
) {
    HDFC_SAVINGS("HDFC", false),
    HDFC_CARD("HDFC", true),
    ICICI_SAVINGS("ICICI", false),
    ICICI_CARD("ICICI", true),
    SBI_SAVINGS("SBI", false),
    SBI_CARD("SBI", true),
}

/** The catalogue keys on savings versus credit card, not on the bank's statement name. */
val StatementKind.accountKind: AccountKind
    get() = if (isCard) AccountKind.CREDIT_CARD else AccountKind.SAVINGS

/**
 * How the layout is named to a person. The "unsupported statement" message is built from
 * this rather than from a hand-written sentence, which went stale the moment SBI savings
 * shipped and still told the user only HDFC and ICICI were supported (D92).
 */
val StatementKind.label: String
    get() = "$bank " + if (isCard) "credit card" else "savings"

/** One row read from a bank or card statement. */
data class StatementRow(
    val date: LocalDate,
    val time: LocalTime?,
    val description: String,
    val amountMinor: Long,
    val direction: Direction,
    val reference: String?,
    val kind: StatementKind,
    val accountLast4: String,
    val balanceMinor: Long? = null,
)

/**
 * Independent parser check: did we read the whole statement?
 *
 * [detail] says which check failed; [offending] names the first line it stopped on
 * (F17-S02, D96). Both are written by the parser that failed, because only it still has the
 * printed words — the row is gone by the time the results screen sees the statement.
 */
data class StatementControl(
    val ok: Boolean,
    val detail: String,
    val offending: String? = null,
)

data class ParsedStatement(
    val fileName: String,
    val kind: StatementKind,
    val accountLast4: String,
    val periodStart: LocalDate?,
    val periodEnd: LocalDate?,
    val rows: List<StatementRow>,
    val skipped: Int = 0,
    val bank: String = kind.bank,
    val control: StatementControl? = null,
)

data class ReconcileOutcome(
    val file: ParsedStatement,
    val parsedRows: Int,
    val matched: Int,
    val probable: Int,
    val missing: Int,
    val error: String? = null,
)

data class ReconcileReport(
    val from: YearMonth,
    val to: YearMonth,
    val outcomes: List<ReconcileOutcome>,
    val mismatches: List<Transaction>,
)
