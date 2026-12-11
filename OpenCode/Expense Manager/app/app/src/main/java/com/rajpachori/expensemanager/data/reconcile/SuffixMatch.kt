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

/**
 * Do two printed forms agree, whichever one is the shorter?
 *
 * [suffixMatches] knows which side is the account's four digits and which is the mask, which
 * is right while a statement prints all four. An SBI card statement prints only the tail -
 * `XXXX XXXX XXXX XX55` - so the *statement* carries the mask (`55`) and the SMS carries the
 * fuller digits (`9555`). Asking [suffixMatches] about that pair compares the mask with itself
 * and answers no, for every row on the card, so the digits could not confirm anything (D95).
 * Agreement is therefore symmetric: whichever side is shorter has to be a tail of the other.
 *
 * This is matching evidence only. An identity still needs four digits (D90) - a short mask is
 * never promoted to an account of its own by this.
 */
internal fun suffixAgrees(printed: String?, masked: String?): Boolean =
    suffixMatches(printed.orEmpty(), masked) || suffixMatches(masked.orEmpty(), printed)
