package com.rajpachori.expensemanager.data

/**
 * Pure visibility rules for calendar years on Home (HIDE-01..HIDE-15, D129).
 *
 * A year is visible unless it is in the hidden-year set. Only stored years that are
 * not hidden appear as rows (TREE-02); the last visible year cannot be hidden
 * (HIDE-08); hidden entries with no live transactions stay stored so a later import
 * into them remains hidden, but only hidden years that currently have transactions
 * are listed in the Hidden years section (Q7).
 */
object HiddenYearRules {

    /** Stored years that are not hidden, newest first. */
    fun visibleYears(storedYears: Collection<Int>, hiddenYears: Set<Int>): List<Int> = storedYears.filterNot { it in hiddenYears }.distinct().sortedDescending()

    /**
     * True when [year] may be hidden: it must currently be a visible stored year and at
     * least one other visible stored year must remain (HIDE-08).
     */
    fun canHide(year: Int, storedYears: Collection<Int>, hiddenYears: Set<Int>): Boolean {
        val visible = visibleYears(storedYears, hiddenYears)
        return year in visible && visible.size > 1
    }

    /** The new hidden set, or null when hiding [year] is refused by the guard. */
    fun hide(year: Int, storedYears: Collection<Int>, hiddenYears: Set<Int>): Set<Int>? = if (canHide(year, storedYears, hiddenYears)) hiddenYears + year else null

    fun unhide(year: Int, hiddenYears: Set<Int>): Set<Int> = hiddenYears - year

    /** Hidden years that currently have live transactions, newest first (Q7). */
    fun hiddenWithTransactions(hiddenYears: Set<Int>, storedYears: Collection<Int>): List<Int> = visibleYears(storedYears, emptySet()).filter { it in hiddenYears }
}
