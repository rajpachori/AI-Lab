package com.rajpachori.expensemanager.ui.format

import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope

/**
 * Human label for a selected period. Kept beside the date formatters so the tree and
 * the list subtitle never disagree about how a period is written.
 */
fun periodLabel(period: PeriodSelection): String = when (period.scope) {
    Scope.ALL -> "All Time"

    Scope.YEAR -> period.year?.toString().orEmpty()

    Scope.MONTH -> {
        val month = period.month
        val year = period.year
        if (month != null && year != null) "${monthShortName(month)} $year" else ""
    }
}
