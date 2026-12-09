package com.rajpachori.expensemanager.data.imports

import android.content.SharedPreferences
import java.time.LocalDate

/**
 * The first date automatic SMS import may use. A historic import advances this past
 * the month it replaced, so the SMS scan cannot re-create the overlap on the next
 * launch. Stored in preferences (covered by Auto Backup).
 */
class ImportCutoffStore(
    private val preferences: SharedPreferences,
) {
    val smsImportFrom: LocalDate?
        get() = preferences.getLong(KEY, Long.MIN_VALUE)
            .takeIf { it != Long.MIN_VALUE }
            ?.let(LocalDate::ofEpochDay)

    /** Only moves forward, so importing an older file cannot re-open replaced months. */
    fun advanceTo(date: LocalDate) {
        val current = smsImportFrom
        if (current == null || date.isAfter(current)) {
            preferences.edit().putLong(KEY, date.toEpochDay()).apply()
        }
    }

    private companion object {
        const val KEY = "sms_import_from_epoch_day"
    }
}
