package com.rajpachori.expensemanager.data.accounts

import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction

enum class AccountState {
    EXACT,
    CASH_WALLET,
    MISSING,
    UNKNOWN,
    AMBIGUOUS,
}

data class AccountClassification(
    val state: AccountState,
    val bank: String?,
    val kind: AccountKind?,
    val last4: String?,
    val account: Account? = null,
    val candidates: List<Account> = emptyList(),
) {
    val groupKey: String
        get() = "${bank ?: "?"}|${kind?.name ?: "?"}|${last4 ?: "?"}"
}

object AccountResolver {

    fun classify(
        transaction: Transaction,
        directory: AccountDirectory,
    ): AccountClassification {
        if (transaction.instrument == Instrument.CASH ||
            transaction.instrument == Instrument.WALLET
        ) {
            return AccountClassification(
                state = AccountState.CASH_WALLET,
                bank = null,
                kind = null,
                last4 = null,
            )
        }

        val bank = BankNames.normalize(transaction.institution?.name)
        val mask = transaction.institution?.accountSuffix
            ?.filter { it.isDigit() }
            ?.takeIf { it.length in 2..AccountNumbers.LENGTH }
        val kind = transaction.accountKind()

        if (bank == null || mask == null) {
            return AccountClassification(
                state = AccountState.MISSING,
                bank = bank,
                kind = kind,
                last4 = mask,
            )
        }

        // An exact match wins, so a truncated account that is still confirmed keeps the
        // rows that were imported under it. Otherwise a short SMS mask is recognised by the
        // account whose four digits end with it (D90) - the same rule matching applies.
        val atBank = directory.all().filter { it.bank == bank }
        val exact = atBank.filter { it.last4 == mask }
        val matches = if (exact.isNotEmpty()) {
            exact
        } else {
            atBank.filter { AccountNumbers.maskMatches(it.last4, mask) }
        }
        if (matches.isEmpty()) {
            return AccountClassification(
                state = AccountState.UNKNOWN,
                bank = bank,
                kind = kind,
                last4 = mask,
            )
        }
        if (matches.size == 1) {
            return AccountClassification(
                state = AccountState.EXACT,
                bank = bank,
                kind = matches.single().kind,
                last4 = mask,
                account = matches.single(),
            )
        }

        if (kind != null) {
            val sameKind = matches.filter { it.kind == kind }
            if (sameKind.size == 1) {
                return AccountClassification(
                    state = AccountState.EXACT,
                    bank = bank,
                    kind = kind,
                    last4 = mask,
                    account = sameKind.single(),
                )
            }
        }

        return AccountClassification(
            state = AccountState.AMBIGUOUS,
            bank = bank,
            kind = kind,
            last4 = mask,
            candidates = matches,
        )
    }
}
