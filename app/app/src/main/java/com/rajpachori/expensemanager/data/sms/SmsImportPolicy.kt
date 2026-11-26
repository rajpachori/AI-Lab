package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.model.AppZone
import java.time.Instant
import java.time.LocalDate

/**
 * Product decision D09 (revised 2026-11-26): import from 1 January 2024 onwards.
 *
 * The phone's SMS provider still contains orphaned bank messages from 2017–2023 that
 * Google Messages no longer displays. Those rows are left untouched; the app simply
 * never reads or stores them.
 */
object SmsImportPolicy {
    val StartDate: LocalDate = LocalDate.of(2024, 1, 1)
    val StartInstant: Instant = StartDate.atStartOfDay(AppZone).toInstant()

    fun isWithinHistory(occurredAt: Instant): Boolean =
        !occurredAt.isBefore(StartInstant)
}
