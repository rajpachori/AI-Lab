package com.rajpachori.expensemanager.model

/** Mirrors `Instrument` in docs/api-contract.md §2. Shown on Transaction Info. */
enum class Instrument(val label: String) {
    DEBIT_CARD("Debit card"),
    CREDIT_CARD("Credit card"),
    UPI("UPI"),
    NETBANKING("Net banking"),
    WALLET("Wallet"),
    BANK("Bank"),
    CASH("Cash"),
    UNKNOWN("Unknown"),
}
