package com.rajpachori.expensemanager.model

import java.time.Instant

/**
 * The raw message a transaction came from. Read-only wherever it is displayed
 * (PRD INFO-06); a PATCH attempting to change it is a `SOURCE_IMMUTABLE` conflict.
 */
data class SourceSms(
    val sender: String,
    val receivedAt: Instant,
    val body: String,
)
