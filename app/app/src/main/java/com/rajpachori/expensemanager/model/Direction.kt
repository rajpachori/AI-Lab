package com.rajpachori.expensemanager.model

/**
 * Mirrors the simplified Direction enum: a row is either an expense or it is not.
 * Income, transfers and refunds are expressed through their category instead
 * (D55). Only [EXPENSE] contributes to spending totals; refunds contribute
 * nothing even if they were marked as an expense.
 */
enum class Direction(
    val marker: String,
    val accessibleLabel: String,
) {
    EXPENSE("\u2197", "Expense"),
    NON_EXPENSE("\u2198", "Non Expense"),
}
