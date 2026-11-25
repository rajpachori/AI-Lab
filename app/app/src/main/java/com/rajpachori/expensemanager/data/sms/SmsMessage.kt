package com.rajpachori.expensemanager.data.sms

import java.time.Instant

/**
 * An SMS as the source layer presents it. [id] is the platform message id (or a
 * corpus id); [receivedAt] is when the phone received it, never when the payment
 * happened.
 */
data class SmsMessage(
    val id: String,
    val sender: String,
    val body: String,
    val receivedAt: Instant,
)

/**
 * Stable result of importing a batch (contract §4.3). `rejected` covers OTPs,
 * promotions, personal messages and anything the parser cannot turn into a row.
 */
data class SmsImportResult(
    val imported: Int,
    val duplicates: Int,
    val rejected: Int,
)
