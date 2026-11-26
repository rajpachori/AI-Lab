package com.rajpachori.expensemanager.ui.transactions

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.Transaction
import java.time.LocalDate
import java.time.ZoneId

/**
 * Optional narrowing applied on top of the period and category the screen was opened
 * with. Filtering happens in memory over the period rows, so the circular total and
 * every export always describe exactly what the list shows (TXN-11).
 */
data class TransactionFilter(
    val direction: Direction? = null,
    val categoryId: String? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val minMinor: Long? = null,
    val maxMinor: Long? = null,
    val needsReviewOnly: Boolean = false,
) {
    val isActive: Boolean
        get() = direction != null ||
            categoryId != null ||
            from != null ||
            to != null ||
            minMinor != null ||
            maxMinor != null ||
            needsReviewOnly

    fun matches(transaction: Transaction, zone: ZoneId = AppZone): Boolean {
        if (direction != null && transaction.direction != direction) return false
        if (categoryId != null && transaction.category.id != categoryId) return false
        if (needsReviewOnly && transaction.parseStatus != ParseStatus.NEEDS_REVIEW) return false
        if (minMinor != null && transaction.amountMinor < minMinor) return false
        if (maxMinor != null && transaction.amountMinor > maxMinor) return false
        if (from != null || to != null) {
            val date = transaction.occurredAt.atZone(zone).toLocalDate()
            if (from != null && date.isBefore(from)) return false
            if (to != null && date.isAfter(to)) return false
        }
        return true
    }
}
