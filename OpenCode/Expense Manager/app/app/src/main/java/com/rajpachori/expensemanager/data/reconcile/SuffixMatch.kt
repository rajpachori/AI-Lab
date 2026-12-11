package com.rajpachori.expensemanager.data.reconcile

/**
 * Does a masked suffix read from an SMS belong to the four digits a statement prints?
 *
 * An SMS mask is not always four digits: `ICICI Bank Acct XX870 debited` yields `870`, while
 * the statement prints `...4870`. Comparing the two keys as strings made them different
 * accounts, so matching found no candidate at all and every row was reported missing (D87).
 *
 * The comparison is scoped to one account - the statement already says which account it is -
 * so a short suffix does not need the catalogue-wide uniqueness check that a global lookup
 * would. A suffix longer than the account's own digits is never a tail of it, and requires at
 * least two digits so a single trailing digit cannot match on its own.
 */
internal fun suffixMatches(fullLast4: String, maskedSuffix: String?): Boolean {
    val full = fullLast4.filter { it.isDigit() }
    val masked = maskedSuffix?.filter { it.isDigit() }.orEmpty()
    if (full.isEmpty() || masked.isEmpty()) return false
    if (masked == full) return true
    if (masked.length > full.length) return false
    if (masked.length < MIN_TAIL) return false
    return full.endsWith(masked)
}

/** One trailing digit is too weak to identify an account on its own. */
private const val MIN_TAIL = 2
