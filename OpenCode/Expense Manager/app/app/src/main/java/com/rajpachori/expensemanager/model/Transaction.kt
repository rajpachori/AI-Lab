package com.rajpachori.expensemanager.model

import java.time.Instant

/**
 * One stored transaction, mirroring the resource in docs/api-contract.md §3.1.
 *
 * Money is integer paise (D16). `occurredAt` is the transaction time, not the SMS
 * arrival time (D17); display converts it to the app timezone.
 */
data class Transaction(
    val id: String,
    val merchant: String,
    val description: String?,
    val amountMinor: Long,
    val currency: String = "INR",
    val direction: Direction,
    val instrument: Instrument,
    val category: Category,
    val institution: Institution?,
    val occurredAt: Instant,
    val notes: String = "",
    val tag: String = "",
    val parseStatus: ParseStatus = ParseStatus.PARSED,
    /**
     * True when the source carried no clock time and `occurredAt` time-of-day is a
     * placeholder rather than a parsed fact (D80). The date is still real.
     */
    val timeMissing: Boolean = false,
    val sourceSms: SourceSms? = null,
    val userEdited: Boolean = false,
    val deleted: Boolean = false,
) {
    /**
     * How this row contributes to an expense total (D55):
     * expenses add; everything else, including refunds, adds nothing.
     */
    val contributionMinor: Long
        get() = when {
            direction != Direction.EXPENSE -> 0L
            category.isRefund -> 0L
            else -> amountMinor
        }

    /** Dedup identity for SMS-imported rows; null for manual rows (SMS-09). */
    val dedupKey: String?
        get() = sourceSms?.dedupKey
}
