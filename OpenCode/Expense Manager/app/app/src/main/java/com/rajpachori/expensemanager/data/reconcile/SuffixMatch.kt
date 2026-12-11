package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountNumbers

/**
 * Does a masked suffix read from an SMS belong to the four digits a statement prints?
 *
 * An SMS mask is not always four digits: `ICICI Bank Acct XX870 debited` yields `870`, while
 * the statement prints `...4870`. Comparing the two keys as strings made them different
 * accounts, so matching found no candidate at all and every row was reported missing (D87).
 *
 * The comparison is scoped to one account - the statement already says which account it is -
 * so a short suffix does not need the catalogue-wide uniqueness check that a global lookup
 * would. The rule itself lives in [AccountNumbers] because the identity gate needs the same
 * one (D90).
 */
internal fun suffixMatches(fullLast4: String, maskedSuffix: String?): Boolean =
    AccountNumbers.maskMatches(fullLast4, maskedSuffix)
