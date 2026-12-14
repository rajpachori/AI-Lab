package com.rajpachori.expensemanager.ui.tree

// Expansion rules, kept as pure functions so the collapse/expand matrix is unit
// tested without a ViewModel or a Compose runtime.
//
// A stripped-line comment rather than a KDoc block: ktlint rejects a dangling
// top-level KDoc (standard:kdoc), since a doc comment documenting nothing is dead text.

/**
 * The tree opens with the current year expanded and every other year collapsed
 * (product decision for S6). If the current year has no transactions — a fresh
 * install mid-January, or fixtures that stop earlier — the newest year that exists
 * is expanded instead, so the screen is never just a list of closed years.
 */
internal fun defaultExpandedYears(years: List<Int>, currentYear: Int): Set<Int> = when {
    years.isEmpty() -> emptySet()
    currentYear in years -> setOf(currentYear)
    else -> setOf(years.first())
}

internal fun withYearToggled(expanded: Set<Int>, year: Int): Set<Int> = if (year in expanded) expanded - year else expanded + year

/**
 * The root row has one chevron, so "all" is two-state: if anything is open, collapse
 * everything; if everything is closed, open everything. A partially open tree counts
 * as open because the chevron is already pointing down.
 */
internal fun withAllToggled(years: List<Int>, expanded: Set<Int>): Set<Int> = if (expanded.isEmpty()) years.toSet() else emptySet()
