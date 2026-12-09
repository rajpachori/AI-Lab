package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class StatementKind {
    HDFC_SAVINGS,
    HDFC_CARD,
}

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

/** Independent parser check: did we read the whole statement? */
data class StatementControl(
    val ok: Boolean,
    val detail: String,
)

data class ParsedStatement(
    val fileName: String,
    val kind: StatementKind,
    val accountLast4: String,
    val periodStart: LocalDate?,
    val periodEnd: LocalDate?,
    val rows: List<StatementRow>,
    val skipped: Int = 0,
    val bank: String = "HDFC",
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
