package com.rajpachori.expensemanager.data.reconcile

/** A word with its PDF position, already converted to top-left coordinates. */
data class StatementWord(
    val text: String,
    val x0: Float,
    val x1: Float,
    val top: Float,
)

data class StatementPage(
    val width: Float,
    val height: Float,
    val lines: List<String>,
    val words: List<StatementWord>,
)
