package com.rajpachori.expensemanager.model

import java.time.Instant

/**
 * The raw message a transaction came from. Read-only wherever it is displayed
 * (PRD INFO-06); a PATCH attempting to change it is a `SOURCE_IMMUTABLE` conflict.
 *
 * [reference] is the bank/UPI reference number when the message carries one.
 * [fingerprint] is the deterministic fallback used when it does not (SMS-09).
 * At least one of them is present for rows created by the SMS importer.
 */
data class SourceSms(
    val sender: String,
    val receivedAt: Instant,
    val body: String,
    val messageId: String? = null,
    val reference: String? = null,
    val fingerprint: String? = null,
    /**
     * False when the arrival time was not stored and [receivedAt] was filled from the
     * row's own timestamp while loading (D83). Such a value is a lower bound, not a
     * fact, so it is never presented as "Received …" on Transaction Info.
     */
    val receivedAtKnown: Boolean = true,
) {
    /**
     * The single identity used for duplicate prevention (SMS-09, AC-10):
     * a normalised bank reference wins; otherwise the content fingerprint.
     * Manually-created rows have neither and are never deduplicated.
     */
    val dedupKey: String?
        get() {
            reference?.let { return "ref:${it.normalizedReference()}" }
            fingerprint?.let { return "fp:$it" }
            return null
        }
}

/** References arrive with spaces, hyphens and mixed case across bank templates. */
internal fun String.normalizedReference(): String =
    filter { it.isLetterOrDigit() }.uppercase()
