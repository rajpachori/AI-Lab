package com.rajpachori.expensemanager.model

/**
 * Mirrors the Direction enum in docs/api-contract.md.
 * Totals rules live in decisions.md D01/D02: EXPENSE and REFUND count,
 * INCOME and TRANSFER do not.
 */
enum class Direction(
    val marker: String,
    val accessibleLabel: String,
) {
    EXPENSE("\u2197", "Expense"),
    INCOME("\u2199", "Income"),
    REFUND("\u21BA", "Refund"),
    TRANSFER("\u21C4", "Transfer"),
}
