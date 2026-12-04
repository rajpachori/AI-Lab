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
        val last4 = transaction.institution?.accountSuffix
            ?.filter { it.isDigit() }
            ?.takeIf { it.length in 3..4 }
        val kind = transaction.accountKind()

        if (bank == null || last4 == null) {
            return AccountClassification(
                state = AccountState.MISSING,
                bank = bank,
                kind = kind,
                last4 = last4,
            )
        }

        val matches = directory.all().filter { it.bank == bank && it.last4 == last4 }
        if (matches.isEmpty()) {
            return AccountClassification(
                state = AccountState.UNKNOWN,
                bank = bank,
                kind = kind,
                last4 = last4,
            )
        }
        if (matches.size == 1) {
            return AccountClassification(
                state = AccountState.EXACT,
                bank = bank,
                kind = matches.single().kind,
                last4 = last4,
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
                    last4 = last4,
                    account = sameKind.single(),
                )
            }
        }

        return AccountClassification(
            state = AccountState.AMBIGUOUS,
            bank = bank,
            kind = kind,
            last4 = last4,
            candidates = matches,
        )
    }
}
