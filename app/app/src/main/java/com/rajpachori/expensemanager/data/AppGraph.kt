package com.rajpachori.expensemanager.data

/**
 * The app's tiny composition root. S5–S8 each constructed their own fake repository,
 * which was fine while screens were read-only; editing breaks that, because a patch
 * made in Transaction Info must be visible to the list and the tree.
 *
 * S9 replaces the lazy value with the Room-backed implementation; no screen changes.
 */
object AppGraph {
    val transactions: TransactionRepository by lazy { FakeTransactionRepository() }
}
