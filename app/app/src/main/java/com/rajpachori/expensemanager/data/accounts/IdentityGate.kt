package com.rajpachori.expensemanager.data.accounts

import com.rajpachori.expensemanager.model.Transaction

data class UnresolvedAccountGroup(
    val bank: String?,
    val kind: AccountKind?,
    val last4: String?,
    val state: AccountState,
    val transactions: List<Transaction>,
)

data class AccountGateReport(
    val exact: Int,
    val cashOrWallet: Int,
    val groups: List<UnresolvedAccountGroup>,
) {
    val isClear: Boolean get() = groups.isEmpty()
    val unresolved: Int get() = groups.sumOf { it.transactions.size }
}

/**
 * Runs before reconciliation. Any bank/card row without a confirmed account blocks
 * matching; cash and wallet rows are left outside reconciliation entirely.
 */
object IdentityGate {
    fun review(
        transactions: List<Transaction>,
        directory: AccountDirectory,
    ): AccountGateReport {
        var exact = 0
        var cashOrWallet = 0
        val groups = linkedMapOf<String, Pair<AccountClassification, MutableList<Transaction>>>()

        transactions.filterNot { it.deleted }.forEach { transaction ->
            val classification = AccountResolver.classify(transaction, directory)
            when (classification.state) {
                AccountState.EXACT -> exact++
                AccountState.CASH_WALLET -> cashOrWallet++
                else -> {
                    val entry = groups.getOrPut(classification.groupKey) {
                        classification to mutableListOf()
                    }
                    entry.second += transaction
                }
            }
        }

        return AccountGateReport(
            exact = exact,
            cashOrWallet = cashOrWallet,
            groups = groups.values
                .map { (classification, rows) ->
                    UnresolvedAccountGroup(
                        bank = classification.bank,
                        kind = classification.kind,
                        last4 = classification.last4,
                        state = classification.state,
                        transactions = rows,
                    )
                }
                .sortedWith(
                    compareBy(
                        { it.bank ?: "" },
                        { it.kind?.name ?: "" },
                        { it.last4 ?: "" },
                    ),
                ),
        )
    }
}
