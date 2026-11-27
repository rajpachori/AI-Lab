package com.rajpachori.expensemanager.model

/**
 * The instrument and optional institution that money moved through. Used when a user
 * corrects the source of an existing transaction, where clearing the institution
 * (for Cash) must be distinguishable from "leave unchanged".
 */
data class PaymentSource(
    val instrument: Instrument,
    val institution: Institution?,
)
