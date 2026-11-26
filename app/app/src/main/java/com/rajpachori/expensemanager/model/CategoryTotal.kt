package com.rajpachori.expensemanager.model

/** Spending total for one category, used by the home screen's category view. */
data class CategoryTotal(
    val category: Category,
    val amountMinor: Long,
    val count: Int,
)
