package com.rajpachori.expensemanager.model

/**
 * A period the tree can open: everything, one year, or one month (PRD TREE-06).
 *
 * The nullable fields mirror the repository's `(scope, year, month)` signature, so a
 * selection can be passed straight through without a second translation layer.
 */
data class PeriodSelection(
    val scope: Scope,
    val year: Int? = null,
    val month: Int? = null,
) {
    companion object {
        val All = PeriodSelection(Scope.ALL)

        fun year(year: Int): PeriodSelection =
            PeriodSelection(Scope.YEAR, year = year)

        fun month(year: Int, month: Int): PeriodSelection =
            PeriodSelection(Scope.MONTH, year = year, month = month)
    }
}
