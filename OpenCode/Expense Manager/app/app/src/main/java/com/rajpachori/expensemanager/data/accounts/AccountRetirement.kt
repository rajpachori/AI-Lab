package com.rajpachori.expensemanager.data.accounts

import com.rajpachori.expensemanager.model.Transaction

/**
 * Cleans up an account whose identity was never completed (D90).
 *
 * `ICICI 870` exists only because an SMS mask was once accepted as an account. It is dropped
 * as soon as nothing depends on it.
 *
 * "Nothing depends on it" is decided by the same rule the identity gate and matching use: if
 * every live row that points at the short account resolves to a confirmed four-digit account,
 * the short account has no work left to do. If even one row would be stranded - because no
 * four-digit account ends with those digits, or two do - the account stays, since removing it
 * would leave that row unconfirmed and block every reconciliation at the gate.
 *
 * No stored row is rewritten: the rows keep their suffix and simply resolve to the real
 * account from now on.
 */
object AccountRetirement {

    /** The accounts to keep: complete identities, plus any a live row still depends on. */
    fun keep(accounts: List<Account>, rows: List<Transaction>): List<Account> {
        val live = rows.filterNot { it.deleted }
        val complete = accounts.filter { it.last4.length >= AccountNumbers.LENGTH }
        val completeOnly = SimpleAccountDirectory(complete)

        return accounts.filter { account ->
            if (account.last4.length >= AccountNumbers.LENGTH) return@filter true
            val holders = live.filter { pointsAt(it, account) }
            // Empty, or every holder can move to a four-digit account: nothing left to do.
            holders.any { AccountResolver.classify(it, completeOnly).account == null }
        }
    }

    /** The accounts [keep] would drop, so the caller can log or remove them. */
    fun retired(accounts: List<Account>, rows: List<Transaction>): List<Account> {
        val kept = keep(accounts, rows).toSet()
        return accounts.filterNot { it in kept }
    }

    /**
     * Whether the row carries exactly this account's identity. Exact on purpose: a short mask
     * that merely *ends* like this account is a different row, and one that would resolve
     * through the tail rule belongs to the real account.
     */
    private fun pointsAt(transaction: Transaction, account: Account): Boolean {
        val bank = BankNames.normalize(transaction.institution?.name) ?: return false
        val suffix = AccountNumbers.digitsOf(transaction.institution?.accountSuffix) ?: return false
        return bank == account.bank && suffix == account.last4
    }
}
