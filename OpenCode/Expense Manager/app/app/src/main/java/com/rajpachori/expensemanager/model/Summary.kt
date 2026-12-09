package com.rajpachori.expensemanager.model

/**
 * The tree payload, mirroring docs/api-contract.md §3.2.
 *
 * Invariants the tests enforce: a month total is the sum of its transactions,
 * a year total is the sum of its months, and the root is the sum of the years.
 * Only periods that contain transactions are present; empty data is `0` + empty list.
 */
data class MonthTotal(
    val month: Int,
    val amountMinor: Long,
)

data class YearTotal(
    val year: Int,
    val amountMinor: Long,
    val months: List<MonthTotal>,
)

data class ExpenseSummary(
    val scope: Scope,
    val totalMinor: Long,
    val years: List<YearTotal>,
)
