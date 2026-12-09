package com.rajpachori.expensemanager.data.sms

import android.content.SharedPreferences
import java.time.Duration
import java.time.Instant

/**
 * Remembers how far the inbox has been scanned (D57). The next scan starts a few
 * minutes before this instant, so messages that arrived at the boundary are seen
 * again; the importer's dedup makes that re-read harmless.
 */
interface SmsScanState {
    val lastScannedAt: Instant?
    fun markScanned(at: Instant)
}

class SmsScanStore(
    private val preferences: SharedPreferences,
) : SmsScanState {
    override val lastScannedAt: Instant?
        get() = preferences.getLong(KEY, Long.MIN_VALUE)
            .takeIf { it != Long.MIN_VALUE }
            ?.let(Instant::ofEpochMilli)

    /** Only moves forward; a clock skew must not rewind the window. */
    override fun markScanned(at: Instant) {
        val current = lastScannedAt
        if (current == null || at.isAfter(current)) {
            preferences.edit().putLong(KEY, at.toEpochMilli()).apply()
        }
    }

    companion object {
        val Overlap: Duration = Duration.ofMinutes(5)
        private const val KEY = "sms_last_scanned_at"
    }
}

/** Pure window arithmetic so the incremental scan can be tested without Android. */
object SmsScanWindow {
    fun start(
        policyStart: Instant,
        cutoff: Instant?,
        lastScanned: Instant?,
        overlap: Duration,
    ): Instant = maxOf(
        policyStart,
        cutoff ?: policyStart,
        lastScanned?.minus(overlap) ?: policyStart,
    )

    fun end(now: Instant, start: Instant): Instant = if (now.isAfter(start)) now else start
}
